package app.plugbrain.android.ui.main.presentation

import app.plugbrain.android.appsusage.model.InstalledApp
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.repository.model.PermissionsState
import java.time.LocalTime

data class MainScreenState(
  val status: DashboardStatus,
  val blockedApps: List<InstalledApp> = emptyList(),
  /** Today's use and limit of each blocked app, in the order of [blockedApps]. */
  val appsToday: List<AppToday> = emptyList(),
  /** True while Android may stop PlugBrain in the background to save battery; granting it is optional. */
  val isBatteryOptimized: Boolean = false,
  /** True on a Xiaomi phone that won't let the gate open from the background. */
  val needsBackgroundPopups: Boolean = false,
  /** Minutes in today's time bank, earned by habits, to spend at a gate. */
  val bankedMinutes: Int = 0,
  /** What today started owing to the time bank: every limit is that much shorter today. */
  val debtCutMinutes: Int = 0,
  /** When each day starts: limits, the time bank and today's habits start over then. */
  val dayStart: LocalTime = LocalTime.MIDNIGHT,
  /** The day start chosen today, which applies from tomorrow; null when it wasn't changed. */
  val nextDayStart: LocalTime? = null,
  /** Everything the app was allowed, for the About sheet's checks. */
  val permissions: PermissionsState = PermissionsState(),
  /** No boss fight on: the blocked apps are closed until the next boss is picked. */
  val needsBoss: Boolean = false,
)

/**
 * One blocked app's day: [usedMinutes] of the [allowedMinutes] that its [limit] and the [unlocks]
 * done today allow.
 */
data class AppToday(
  val app: InstalledApp,
  val limit: AppLimit,
  val usedMinutes: Long,
  val allowedMinutes: Long,
  val unlocks: Int = 0,
  /** The limit chosen today, which applies from tomorrow; null when it wasn't changed. */
  val nextLimit: AppLimit? = null,
) {
  /** Over its allowance: the next open asks for a habit. */
  val isLocked: Boolean get() = usedMinutes >= allowedMinutes

  val usedFraction: Float get() = if (allowedMinutes > 0) (usedMinutes.toFloat() / allowedMinutes).coerceIn(0f, 1f) else 1f
}

/** A permission PlugBrain can't block apps without. */
enum class RequiredPermission {
  Accessibility,

  /** Turned on, but Android stopped running it: it has to be turned off and on again. */
  AccessibilityStopped,
  UsageAccess,
  Overlay,
}

/** What the status card at the top of the main screen says. */
sealed interface DashboardStatus {
  data class Paused(val missingPermission: RequiredPermission) : DashboardStatus

  /** [dailyLimit] is the minutes a day an app gets before the gate, by default. */
  data class NothingToBlock(val dailyLimit: Int) : DashboardStatus

  /** [awayMinutes] is null when no blocked app was ever opened. */
  data class AppsLocked(val awayMinutes: Long?) : DashboardStatus

  /** Today, across the blocked apps: [usedMinutes] of the [allowedMinutes] their limits allow. */
  data class Active(
    val usedMinutes: Long,
    val allowedMinutes: Long,
  ) : DashboardStatus {
    val minutesLeft: Long get() = (allowedMinutes - usedMinutes).coerceAtLeast(0)

    val usedFraction: Float get() = if (allowedMinutes > 0) (usedMinutes.toFloat() / allowedMinutes).coerceIn(0f, 1f) else 0f
  }
}

/**
 * The first match wins: a missing permission, then no apps to block, then every app locked, then on.
 * The minutes add up today's use of every blocked app, each counted up to its allowance.
 */
internal fun dashboardStatus(
  permissions: PermissionsState,
  appsToday: List<AppToday>,
  awayMinutes: Long?,
  dailyLimit: Int,
): DashboardStatus {
  val missingPermission = when {
    !permissions.accessibilityPermission -> RequiredPermission.Accessibility
    !permissions.accessibilityRunning -> RequiredPermission.AccessibilityStopped
    !permissions.usageStatsPermission -> RequiredPermission.UsageAccess
    !permissions.systemAlertWindow -> RequiredPermission.Overlay
    else -> null
  }
  return when {
    missingPermission != null -> DashboardStatus.Paused(missingPermission)
    appsToday.isEmpty() -> DashboardStatus.NothingToBlock(dailyLimit)
    appsToday.all { it.isLocked } -> DashboardStatus.AppsLocked(awayMinutes)
    else -> DashboardStatus.Active(
      usedMinutes = appsToday.sumOf { minOf(it.usedMinutes, it.allowedMinutes) },
      allowedMinutes = appsToday.sumOf { it.allowedMinutes },
    )
  }
}
