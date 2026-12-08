package app.plugbrain.android.repository

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.content.Context
import android.content.Context.POWER_SERVICE
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.provider.Settings.Secure
import android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
import android.view.accessibility.AccessibilityManager
import app.plugbrain.android.reminders.notificationsAllowed
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.service.MathLockService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class PermissionsRepository(private val context: Context) {

  fun getPermissions(): Flow<PermissionsState> = flow {
    val accessibilityEnabled = checkAccessibilityServiceEnabled()
    val state = PermissionsState(
      accessibilityEnabled,
      // Only meaningful while it's turned on.
      !accessibilityEnabled || isAccessibilityServiceRunning(),
      isUsageStatsPermissionGranted(),
      isBatteryOptimizationExempted(),
      isSystemAlertWindow(),
      isBackgroundPopupAllowed(),
      notificationsAllowed(context),
    )
    emit(state)
  }.flowOn(Dispatchers.IO)

  private fun checkAccessibilityServiceEnabled(): Boolean = Secure
    .getString(context.contentResolver, ENABLED_ACCESSIBILITY_SERVICES)
    ?.contains("${context.packageName}/${MathLockService::class.qualifiedName}") == true

  // Android lists only the services it has bound: one that was turned on but stopped is missing.
  private fun isAccessibilityServiceRunning(): Boolean {
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return true
    return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
      val service = it.resolveInfo?.serviceInfo
      service?.packageName == context.packageName && service.name == MathLockService::class.java.name
    }
  }

  /** Whether the app may read usage stats, which the limits and the journal's screen time need. */
  fun hasUsageAccess(): Boolean = isUsageStatsPermissionGranted()

  private fun isUsageStatsPermissionGranted(): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = appOps.checkOpNoThrow(
      AppOpsManager.OPSTR_GET_USAGE_STATS,
      Process.myUid(),
      context.packageName,
    )
    return mode == AppOpsManager.MODE_ALLOWED
  }

  private fun isBatteryOptimizationExempted(): Boolean {
    val pm = context.getSystemService(POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
  }

  private fun isSystemAlertWindow(): Boolean = Settings.canDrawOverlays(context)

  /**
   * Xiaomi adds its own permission, "Display pop-up windows while running in the background", that
   * blocks activities started from the background even with the overlay permission. Android has no
   * public API for it, so its app op is read by number; anywhere it can't be read counts as allowed.
   */
  private fun isBackgroundPopupAllowed(): Boolean {
    if (!Build.MANUFACTURER.equals(XIAOMI, ignoreCase = true)) return true
    return runCatching {
      val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
      val checkOp = AppOpsManager::class.java.getMethod(
        "checkOpNoThrow",
        Int::class.javaPrimitiveType,
        Int::class.javaPrimitiveType,
        String::class.java,
      )
      checkOp.invoke(appOps, MIUI_OP_BACKGROUND_START_ACTIVITY, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(true)
  }

  private companion object {
    const val XIAOMI = "Xiaomi"

    // MIUI's app op for "Display pop-up windows while running in the background".
    const val MIUI_OP_BACKGROUND_START_ACTIVITY = 10021
  }
}
