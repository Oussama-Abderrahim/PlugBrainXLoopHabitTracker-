package app.plugbrain.android.ui.main.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.appsusage.InstalledAppsRepository
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.blocking.TimeBank
import app.plugbrain.android.blocking.Unlocks
import app.plugbrain.android.challenges.factory.ChallengeFactory
import app.plugbrain.android.datastore.DEFAULT_DAILY_LIMIT_MINUTES
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getAppUnlocks
import app.plugbrain.android.datastore.getDayStart
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.datastore.hasSavedSetup
import app.plugbrain.android.datastore.setAppLimit
import app.plugbrain.android.datastore.setDayStart
import app.plugbrain.android.datastore.setSelectedMinimalDifficulty
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.dayOf
import app.plugbrain.android.util.startOfDay
import app.plugbrain.android.util.today
import java.time.LocalTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

// TODO Create a separate constants file
private const val ONE_MINUTE = 60_000L

// What the dashboard reads about the day: the limits, unlocks, time bank and day start as saved.
private data class DaySettings(
  val limits: Map<String, DayLocked<AppLimit>>,
  val unlocks: Map<String, Unlocks>,
  val bank: TimeBank?,
  val dayStart: DayLocked<LocalTime>,
)

class MainScreenViewModel(
  private val installedAppsRepository: InstalledAppsRepository,
  private val permissionsRepository: PermissionsRepository,
  private val dataStore: DataStore<Preferences>,
  private val appsUsageStats: AppsUsageStats,
  private val challengeFactory: ChallengeFactory,
  /** Where the gate's challenges come from, for the highest level; math's when null. */
  private val challengeSource: ChallengeSource? = null,
  private val clock: Clock = Clock.System,
  private val journal: Journal = Journal.None,
) : ViewModel() {
  private val _mainScreenState: MutableStateFlow<MainScreenState?> = MutableStateFlow(null)
  val mainScreenState: StateFlow<MainScreenState?> = _mainScreenState

  private var refreshJob: Job? = null

  /**
   * True until the user finishes onboarding. Users of a version without onboarding, recognised by
   * their blocked apps or granted permissions, are marked as done so they don't go through it again.
   */
  suspend fun needsOnboarding(): Boolean = shouldShowOnboarding(
    permissions = permissionsRepository.getPermissions().first(),
    hasSavedSetup = dataStore.hasSavedSetup().first(),
  )

  /** Reads permissions, settings and usage again, for example when the user comes back to the app. */
  fun refresh() {
    Timber.d("refresh called")
    refreshJob?.cancel()
    refreshJob = viewModelScope.launch {
      combine(
        permissionsRepository.getPermissions(),
        dataStore.getUserSettings(),
        dataStore.getTimestamps(),
        combine(dataStore.getAppLimits(), dataStore.getAppUnlocks(), dataStore.getTimeBank(), dataStore.getDayStart(), ::DaySettings),
        installedAppsRepository.getInstalledApps(),
      ) { permissions, settings, timestamps, day, installedApps ->
        val (limits, unlocks, bank) = day
        val now = clock.now()
        val today = clock.dayOf(now)
        val usedMillis = appsUsageStats.getUsagePerPackage(
          startTime = clock.startOfDay(now),
          endTime = now,
          filterPackages = settings.distractiveApps,
        )
        val blockedApps = installedApps.filter { it.packageName in settings.distractiveApps }
        val appsToday = blockedApps.mapNotNull { app ->
          val saved = limits[app.packageName] ?: return@mapNotNull null
          val limit = saved.on(today)
          val appUnlocks = unlocks[app.packageName]?.takeIf { it.day == today }
          AppToday(
            app = app,
            limit = limit,
            nextLimit = saved.pending(today),
            usedMinutes = (usedMillis[app.packageName] ?: 0L) / ONE_MINUTE,
            allowedMinutes = LimitRules.allowedMinutes(limit, appUnlocks, today),
            unlocks = appUnlocks?.count ?: 0,
          )
        }
        MainScreenState(
          status = dashboardStatus(
            permissions = permissions,
            appsToday = appsToday,
            awayMinutes = timestamps.lastUsage?.takeIf { it > 0 }?.let { (now - it) / ONE_MINUTE },
            dailyLimit = DEFAULT_DAILY_LIMIT_MINUTES,
            challengeLevel = settings.currentDifficultyLevel,
            maxChallengeLevel = challengeSource?.maxDifficulty() ?: challengeFactory.maxDifficulty(),
          ),
          blockedApps = blockedApps,
          appsToday = appsToday,
          blockInterval = settings.blockInterval,
          minDifficulty = settings.selectedMinimalDifficulty,
          isBatteryOptimized = !permissions.batteryOptimizationExemption,
          needsBackgroundPopups = !permissions.backgroundPopups,
          bankedMinutes = bank?.balance(today) ?: 0,
          dayStart = day.dayStart.on(today),
          nextDayStart = day.dayStart.pending(today),
        )
      }.collect {
        _mainScreenState.value = it
      }
    }
  }

  /** Changes an app's daily limit from tomorrow on; the dashboard picks it up from the settings flow. */
  fun updateAppLimit(packageName: String, limit: AppLimit) {
    viewModelScope.launch {
      dataStore.setAppLimit(packageName, limit, clock.today())
      journal.log(JournalEvent.LIMIT_SET, app = packageName, value = limit.dailyLimitMinutes.toLong())
    }
  }

  /** Moves the time each day starts at, from tomorrow on. */
  fun updateDayStart(time: LocalTime) {
    viewModelScope.launch {
      dataStore.setDayStart(time, clock.today())
      journal.log(JournalEvent.DAY_START_SET, detail = time.toString())
    }
  }

  /** A random challenge of [level], to show what that level looks like; null if there is none. */
  fun sampleChallenge(level: Int): String? = challengeFactory.getChallengesByDifficulty(level).randomOrNull()?.string()

  /** Saves the level challenges start at; the dashboard picks it up from the settings flow. */
  fun updateMinDifficulty(level: Int) {
    viewModelScope.launch {
      dataStore.setSelectedMinimalDifficulty(level)
      journal.log(JournalEvent.MIN_DIFFICULTY_SET, value = level.toLong())
    }
  }
}

/**
 * Onboarding shows while a required permission is missing and nothing of the setup was saved yet,
 * so users who already picked apps, an interval or a difficulty go straight to the main screen.
 */
internal fun shouldShowOnboarding(permissions: PermissionsState, hasSavedSetup: Boolean): Boolean =
  !permissions.areAllImportantPermissionsGranted() && !hasSavedSetup
