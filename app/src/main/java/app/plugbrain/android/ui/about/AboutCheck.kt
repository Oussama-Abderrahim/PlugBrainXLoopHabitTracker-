package app.plugbrain.android.ui.about

import android.content.Context
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.ui.permissions.openAccessibilitySettings
import app.plugbrain.android.ui.permissions.openBatteryOptimizationSettings
import app.plugbrain.android.ui.permissions.openNotificationSettings
import app.plugbrain.android.ui.permissions.openOverlaySettings
import app.plugbrain.android.ui.permissions.openUsageAccessSettings
import app.plugbrain.android.ui.permissions.openXiaomiPermissionSettings

/** What the app needs to work, each a row of the About sheet that opens its setting. */
enum class AboutCheck {
  Blocking,
  UsageAccess,
  Overlay,
  Notifications,
  Battery,

  /** Only on a Xiaomi phone that keeps the gate from opening in the background. */
  BackgroundPopups,
}

/** The checks to show, each with whether it's fine: the Xiaomi one only where it's missing. */
internal fun aboutChecks(permissions: PermissionsState): List<Pair<AboutCheck, Boolean>> = listOfNotNull(
  AboutCheck.Blocking to (permissions.accessibilityPermission && permissions.accessibilityRunning),
  AboutCheck.UsageAccess to permissions.usageStatsPermission,
  AboutCheck.Overlay to permissions.systemAlertWindow,
  AboutCheck.Notifications to permissions.notifications,
  AboutCheck.Battery to permissions.batteryOptimizationExemption,
  (AboutCheck.BackgroundPopups to false).takeIf { !permissions.backgroundPopups },
)

/** Opens the system setting that turns [check] on. */
fun Context.openSettingsFor(check: AboutCheck) = when (check) {
  AboutCheck.Blocking -> openAccessibilitySettings()
  AboutCheck.UsageAccess -> openUsageAccessSettings()
  AboutCheck.Overlay -> openOverlaySettings()
  AboutCheck.Notifications -> openNotificationSettings()
  AboutCheck.Battery -> openBatteryOptimizationSettings()
  AboutCheck.BackgroundPopups -> openXiaomiPermissionSettings()
}
