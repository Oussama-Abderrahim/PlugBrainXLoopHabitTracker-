package app.plugbrain.android.ui.main.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.appsusage.InstalledAppsRepository
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.BlockingState
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.blocking.TimeBank
import app.plugbrain.android.datastore.DEFAULT_DAILY_LIMIT_MINUTES
import app.plugbrain.android.datastore.getDayStart
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.datastore.hasSavedSetup
import app.plugbrain.android.datastore.setAppLimit
import app.plugbrain.android.datastore.setDayStart
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.repository.BlockingInputs
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.blockingInputs
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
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

// What the dashboard reads about the day: what blocking is worked out from, the time bank and the day start as saved.
private data class DaySettings(
  val inputs: BlockingInputs,
  val bank: TimeBank?,
  val dayStart: DayLocked<LocalTime>,
)

class MainScreenViewModel(
  private val installedAppsRepository: InstalledAppsRepository,
  private val permissionsRepository: PermissionsRepository,
  private val dataStore: DataStore<Preferences>,
  private val appsUsageStats: AppsUsageStats,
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
        combine(dataStore.blockingInputs(), dataStore.getTimeBank(), dataStore.getDayStart(), ::DaySettings),
        installedAppsRepository.getInstalledApps(),
      ) { permissions, settings, timestamps, day, installedApps ->
        val (inputs, bank) = day
        val now = clock.now()
        val state = inputs.stateAt(now, clock)
        val today = state.today
        val usedMillis = appsUsageStats.getUsagePerPackage(
          startTime = state.dayStart,
          endTime = now,
          filterPackages = settings.distractiveApps,
        )
        val blockedApps = installedApps.filter { it.packageName in settings.distractiveApps }
        val appsToday = blockedApps.mapNotNull { app ->
          val saved = inputs.limits[app.packageName] ?: return@mapNotNull null
          val limit = saved.on(today)
          val appUnlocks = state.unlocks[app.packageName]?.takeIf { it.day == today }
          AppToday(
            app = app,
            limit = limit,
            nextLimit = saved.pending(today),
            usedMinutes = (usedMillis[app.packageName] ?: 0L) / ONE_MINUTE - freeMinutes(app.packageName, state, now),
            allowedMinutes = LimitRules.allowedMinutes(state.limits[app.packageName] ?: limit, appUnlocks, today),
            unlocks = appUnlocks?.count ?: 0,
          )
        }
        MainScreenState(
          status = dashboardStatus(
            permissions = permissions,
            appsToday = appsToday,
            awayMinutes = timestamps.lastUsage?.takeIf { it > 0 }?.let { (now - it) / ONE_MINUTE },
            dailyLimit = DEFAULT_DAILY_LIMIT_MINUTES,
          ),
          blockedApps = blockedApps,
          appsToday = appsToday,
          isBatteryOptimized = !permissions.batteryOptimizationExemption,
          needsBackgroundPopups = !permissions.backgroundPopups,
          bankedMinutes = bank?.balance(today) ?: 0,
          debtCutMinutes = state.debtCutMinutes.takeIf { state.isFightOn } ?: 0,
          dayStart = day.dayStart.on(today),
          nextDayStart = day.dayStart.pending(today),
          permissions = permissions,
          needsBoss = blockedApps.isNotEmpty() && !state.isFightOn,
        )
      }.collect {
        _mainScreenState.value = it
      }
    }
  }

  // The minutes of a free night, which don't count against the limit.
  private fun freeMinutes(packageName: String, state: BlockingState, now: Long): Long {
    val window = state.freeWindows[packageName]?.takeIf { it.first < now } ?: return 0L
    return (appsUsageStats.getUsagePerPackage(window.first, minOf(window.last + 1, now), setOf(packageName))[packageName] ?: 0L) / ONE_MINUTE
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
}

/**
 * Onboarding shows while a required permission is missing and nothing of the setup was saved yet,
 * so users who already picked apps go straight to the main screen.
 */
internal fun shouldShowOnboarding(permissions: PermissionsState, hasSavedSetup: Boolean): Boolean =
  !permissions.areAllImportantPermissionsGranted() && !hasSavedSetup
