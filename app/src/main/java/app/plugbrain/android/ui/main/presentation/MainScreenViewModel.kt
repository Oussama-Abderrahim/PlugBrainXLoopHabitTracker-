package app.plugbrain.android.ui.main.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.appsusage.InstalledAppsRepository
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.challenges.factory.ChallengeFactory
import app.plugbrain.android.datastore.DEFAULT_DAILY_LIMIT_MINUTES
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getAppUnlocks
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.datastore.hasSavedSetup
import app.plugbrain.android.datastore.setAppLimit
import app.plugbrain.android.datastore.setSelectedMinimalDifficulty
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.util.startOfDay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

// TODO Create a separate constants file
private const val ONE_MINUTE = 60_000L

class MainScreenViewModel(
  private val installedAppsRepository: InstalledAppsRepository,
  private val permissionsRepository: PermissionsRepository,
  private val dataStore: DataStore<Preferences>,
  private val appsUsageStats: AppsUsageStats,
  private val challengeFactory: ChallengeFactory,
  /** Where the gate's challenges come from, for the highest level; math's when null. */
  private val challengeSource: ChallengeSource? = null,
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
        combine(dataStore.getAppLimits(), dataStore.getAppUnlocks(), dataStore.getTimeBank(), ::Triple),
        installedAppsRepository.getInstalledApps(),
      ) { permissions, settings, timestamps, (limits, unlocks, bank), installedApps ->
        val now = System.currentTimeMillis()
        val today = epochDay(now)
        val usedMillis = appsUsageStats.getUsagePerPackage(
          startTime = startOfDay(now),
          endTime = now,
          filterPackages = settings.distractiveApps,
        )
        val blockedApps = installedApps.filter { it.packageName in settings.distractiveApps }
        val appsToday = blockedApps.mapNotNull { app ->
          val limit = limits[app.packageName] ?: return@mapNotNull null
          val appUnlocks = unlocks[app.packageName]?.takeIf { it.day == today }
          AppToday(
            app = app,
            limit = limit,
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
        )
      }.collect {
        _mainScreenState.value = it
      }
    }
  }

  /** Saves an app's daily limit and minutes per unlock; the dashboard picks it up from the settings flow. */
  fun updateAppLimit(packageName: String, limit: AppLimit) {
    viewModelScope.launch {
      dataStore.setAppLimit(packageName, limit)
    }
  }

  /** A random challenge of [level], to show what that level looks like; null if there is none. */
  fun sampleChallenge(level: Int): String? = challengeFactory.getChallengesByDifficulty(level).randomOrNull()?.string()

  /** Saves the level challenges start at; the dashboard picks it up from the settings flow. */
  fun updateMinDifficulty(level: Int) {
    viewModelScope.launch {
      dataStore.setSelectedMinimalDifficulty(level)
    }
  }
}

/**
 * Onboarding shows while a required permission is missing and nothing of the setup was saved yet,
 * so users who already picked apps, an interval or a difficulty go straight to the main screen.
 */
internal fun shouldShowOnboarding(permissions: PermissionsState, hasSavedSetup: Boolean): Boolean =
  !permissions.areAllImportantPermissionsGranted() && !hasSavedSetup
