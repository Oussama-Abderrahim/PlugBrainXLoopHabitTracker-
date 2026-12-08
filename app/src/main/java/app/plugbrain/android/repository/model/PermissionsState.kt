package app.plugbrain.android.repository.model

data class PermissionsState(
  val accessibilityPermission: Boolean = false,
  /**
   * False when the accessibility service is turned on but Android isn't running it, which happens
   * after its app was killed or crashed: no gate can open until it's turned off and on again.
   */
  val accessibilityRunning: Boolean = true,
  val usageStatsPermission: Boolean = false,
  val batteryOptimizationExemption: Boolean = false,
  val systemAlertWindow: Boolean = false,
  /**
   * False on a Xiaomi phone (MIUI, HyperOS) that doesn't let PlugBrain open its gate from the
   * background, which shows as a gate that comes late or never. True everywhere else.
   */
  val backgroundPopups: Boolean = true,
  /** Reminders, missed habits and the blocking-stopped notice; nothing else stops working without them. */
  val notifications: Boolean = true,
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
