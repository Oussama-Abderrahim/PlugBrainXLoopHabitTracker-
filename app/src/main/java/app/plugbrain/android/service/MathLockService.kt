package app.plugbrain.android.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.R
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.BlockingEngine
import app.plugbrain.android.blocking.BlockingState
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.blocking.Decision
import app.plugbrain.android.blocking.Unlocks
import app.plugbrain.android.blocking.UsageLimit
import app.plugbrain.android.blocking.Warning
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getAppUnlocks
import app.plugbrain.android.datastore.setLastUsageTime
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.stats.DailyStats
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.ui.calculator.CalculatorDialogActivity
import app.plugbrain.android.ui.challenges.ChallengeActivity
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.dayOf
import app.plugbrain.android.util.startOfDay
import app.plugbrain.android.watch.BlockingWatch
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import timber.log.Timber

const val TAG = "MathLockService"

private const val ONE_MINUTE = 60_000L
private const val USAGE_CHECK_STEP = 10_000L
private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
private const val CHALLENGE_RECHECK_DELAY = 700L

// Time for the split screen to close after going Home, before the challenge opens again.
private const val SPLIT_SCREEN_EXIT_DELAY = 500L

/**
 * The Android side of blocking: turns window events into [BlockingEngine] calls and carries out its
 * decisions (show the habit gate for an app over its limit, ask a calculator user to go back to it,
 * save the last use, schedule the next check). The rules themselves live in the :blocking module.
 */
// Keeps its old name: Android remembers an enabled accessibility service by its class name, so a
// rename would turn the service off for everyone who updates.
class MathLockService : AccessibilityService() {
  private val dataStore: DataStore<Preferences> by inject()
  private val usageLimit: UsageLimit by inject()
  private val clock: Clock by inject()
  private val journal: Journal by inject()
  private val watch: BlockingWatch by inject()
  private val dailyStats: DailyStats by inject()

  // An error in background work is logged rather than left to crash the app, which stops the service.
  private val serviceScope = CoroutineScope(
    SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> Timber.tag(TAG).e(e, "Blocking service error") },
  )

  private val warningToasts by lazy { WarningToasts(this) }

  private var limits: Map<String, DayLocked<AppLimit>> = emptyMap()
  private var unlocks: Map<String, Unlocks> = emptyMap()

  private val engine by lazy {
    BlockingEngine(
      usageLimit = usageLimit,
      calculatorPackages = resources.getStringArray(R.array.calculator_packages).toSet(),
      ignoredPackages = ::ignoredPackages,
    )
  }

  // Only one pending usage check at a time, otherwise every window event of a
  // distractive app would start a new polling loop.
  private var usageCheckJob: Job? = null

  private var challengeRecheckJob: Job? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    Timber.tag(TAG).i("onStart")
    return super.onStartCommand(intent, flags, startId)
  }

  override fun onServiceConnected() {
    Timber.tag(TAG).i("onServiceConnected")
    // Blocking is back: the notice that it stopped goes.
    watch.back()
    serviceScope.launch { journal.log(JournalEvent.SERVICE_STARTED) }
    getData()
    watchSplitScreen()
    super.onServiceConnected()
  }

  // Logged so a gate that stopped coming can be traced to the system stopping the service.
  override fun onUnbind(intent: Intent?): Boolean {
    Timber.tag(TAG).w("onUnbind: Android stopped the blocking service")
    // If Android doesn't bring it back by itself, the watch says so.
    watch.lookSoon()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    Timber.tag(TAG).w("onDestroy")
    serviceScope.cancel()
    super.onDestroy()
  }

  /**
   * The challenge closes itself when it's put in split screen. Going Home closes the split, so the
   * blocked app isn't left on screen, then the challenge opens again full screen if still due.
   */
  private fun watchSplitScreen() {
    serviceScope.launch(Dispatchers.Main) {
      ChallengeActivity.leftFullScreen.collect {
        Timber.tag(TAG).i("Challenge put in split screen")
        performGlobalAction(GLOBAL_ACTION_HOME)
        delay(SPLIT_SCREEN_EXIT_DELAY)
        safely("split screen") {
          val app = engine.challengedApp
          if (app != null && engine.isChallengeDue(blockingState(), clock.now())) launchChallenge(app)
        }
      }
    }
  }

  private fun getData() {
    serviceScope.launch {
      combine(dataStore.getAppLimits(), dataStore.getAppUnlocks()) { limits, unlocks ->
        limits to unlocks
      }.collect { (savedLimits, savedUnlocks) ->
        limits = savedLimits
        unlocks = savedUnlocks
      }
    }
  }

  private fun blockingState(): BlockingState {
    val now = clock.now()
    val today = clock.dayOf(now)
    return BlockingState(
      limits = limits.mapValues { it.value.on(today) },
      unlocks = unlocks,
      today = today,
      dayStart = clock.startOfDay(now),
      challengeOnScreenAt = if (ChallengeActivity.isCoveringScreen) now else ChallengeActivity.leftScreenAt,
    )
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
    val eventPackageName = event.packageName?.toString() ?: return
    Timber.tag(TAG).i("Event: $eventPackageName state changed")
    // The first window change of a new day writes the day that ended into the journal.
    dailyStats.runIfNewDay()
    safely("window change of $eventPackageName") {
      val state = blockingState()
      apply(engine.onWindowChanged(eventPackageName, state, clock.now()))
      // Left the limited apps: the check waiting for one would only wake the phone every few seconds.
      if (!engine.isLimitedInFront(state)) usageCheckJob?.cancel()
    }
  }

  private fun apply(decision: Decision) {
    when (decision) {
      Decision.Ignore -> Unit
      is Decision.ShowChallenge -> launchChallenge(decision.packageName)
      Decision.CalculatorUsed -> showCalculatorDialog()
      is Decision.InUse -> {
        serviceScope.launch { dataStore.setLastUsageTime(decision.at) }
        decision.warning?.let { warning ->
          warningToasts.show(warning)
          serviceScope.launch { journal.logWarning(warning) }
        }
        scheduleAppUsageCheck(decision.checkAgainInMinutes)
      }
    }
  }

  /** Asks whether to go back to the challenge; the calculator itself stays usable (#236). */
  private fun showCalculatorDialog() {
    val intent = Intent(this, CalculatorDialogActivity::class.java)
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    startActivity(intent)
  }

  private fun ignoredPackages(): Set<String> {
    val keyboardPackage = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
      ?.substringBefore('/')
    return setOfNotNull(packageName, SYSTEM_UI_PACKAGE, keyboardPackage)
  }

  private fun launchChallenge(packageName: String) {
    Timber.tag(TAG).i("Launch Challenge for $packageName")
    if (ChallengeActivity.isCoveringScreen) {
      // An app that is still starting up can bring itself back over a challenge that just opened,
      // before the challenge screen is paused. Look again once that settles.
      scheduleChallengeRecheck()
      return
    }

    val intent = Intent(this@MathLockService, ChallengeActivity::class.java)
    intent.putExtra(ChallengeActivity.EXTRA_PACKAGE, packageName)
    intent.addFlags(
      Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_CLEAR_TOP or
        Intent.FLAG_ACTIVITY_CLEAR_TASK or
        Intent.FLAG_ACTIVITY_SINGLE_TOP,
    )
    startActivity(intent)
  }

  private fun scheduleChallengeRecheck() {
    challengeRecheckJob?.cancel()
    challengeRecheckJob = serviceScope.launch(Dispatchers.Main) {
      delay(CHALLENGE_RECHECK_DELAY)
      // Still showing means the challenge won; only a blocked app back on top needs it again.
      if (ChallengeActivity.isCoveringScreen) return@launch
      safely("challenge recheck") {
        val app = engine.challengedApp
        if (app != null && engine.shouldShowChallengeAgain(blockingState(), clock.now())) {
          launchChallenge(app)
        }
      }
    }
  }

  override fun onInterrupt() {
    // Nothing to interrupt: the service gives no spoken or haptic feedback.
  }

  private fun scheduleAppUsageCheck(delayCheckBy: Long) {
    usageCheckJob?.cancel()
    // Runs on Main so usageCheckJob is only ever touched from the main thread.
    usageCheckJob = serviceScope.launch(Dispatchers.Main) {
      val targetTime = System.currentTimeMillis() + delayCheckBy * ONE_MINUTE
      // Sleep in bounded steps against the wall clock: a single long delay() was not
      // reliable on recent Android versions, and 1 s steps woke the CPU needlessly.
      while (isActive) {
        val remaining = targetTime - System.currentTimeMillis()
        if (remaining <= 0) break
        delay(minOf(remaining, USAGE_CHECK_STEP))
      }
      safely("usage check") { apply(engine.checkUsage(blockingState(), clock.now())) }
    }
  }
}

/**
 * Runs [block], logging an error instead of letting it crash the app. Android stops an accessibility
 * service whose app dies, and often doesn't start it again until it's turned off and on or the app
 * is updated: one crash would mean no more gates.
 */
@Suppress("TooGenericExceptionCaught") // Whatever went wrong, the service has to keep running.
private inline fun safely(what: String, block: () -> Unit) {
  try {
    block()
  } catch (e: Exception) {
    Timber.tag(TAG).e(e, "Blocking service error in %s", what)
  }
}

private suspend fun Journal.logWarning(warning: Warning) {
  val (minutes, kind) = when (warning) {
    is Warning.MinutesLeft -> warning.minutes to "left"
    is Warning.MinutesUsed -> warning.minutes to "used"
  }
  log(JournalEvent.USAGE_WARNING, app = warning.packageName, value = minutes, detail = kind)
}
