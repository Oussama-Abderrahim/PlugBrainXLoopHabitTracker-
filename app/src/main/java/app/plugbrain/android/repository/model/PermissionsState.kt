package app.plugbrain.android.repository.model

data class PermissionsState(
  val accessibilityPermission: Boolean = false,
  val usageStatsPermission: Boolean = false,
  val batteryOptimizationExemption: Boolean = false,
  val systemAlertWindow: Boolean = false,
  /**
   * False on a Xiaomi phone (MIUI, HyperOS) that doesn't let PlugBrain open its gate from the
   * background, which shows as a gate that comes late or never. True everywhere else.
   */
  val backgroundPopups: Boolean = true,
) {
  fun areAllPermissionsGranted(): Boolean =
    accessibilityPermission &&
      usageStatsPermission &&
      batteryOptimizationExemption &&
      systemAlertWindow

  fun areAllImportantPermissionsGranted(): Boolean =
    accessibilityPermission &&
      usageStatsPermission &&
      systemAlertWindow
}
