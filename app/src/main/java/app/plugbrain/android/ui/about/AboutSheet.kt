package app.plugbrain.android.ui.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.ui.designsystem.components.listitem.PlugNavigationListItem
import app.plugbrain.android.ui.designsystem.components.listitem.PlugPermissionListItem
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import app.plugbrain.android.ui.today.healthColor

/**
 * Whether the app runs as it should, one row for each thing it needs, then its version and the app
 * it's built on.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
  versionName: String,
  permissions: PermissionsState,
  onCheckClick: (AboutCheck) -> Unit,
  onOriginalClick: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  val checks = aboutChecks(permissions)
  val toFix = checks.count { !it.second }
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = null,
    secondaryCtaText = null,
    onDismiss = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Text(
      text = stringResource(R.string.about_version, versionName),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Text(
      text = if (toFix == 0) stringResource(R.string.about_health_ok) else pluralStringResource(R.plurals.about_health_fix, toFix, toFix),
      style = MaterialTheme.typography.titleMedium,
      // The theme's error red is too dark to read on the dark surface.
      color = if (toFix == 0) MaterialTheme.colorScheme.onSurface else healthColor(HabitHealth.BEHIND) ?: MaterialTheme.colorScheme.error,
    )
    // Scrolls when the rows don't fit: a small phone, a large font.
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f, fill = false)
        .verticalScroll(rememberScrollState()),
    ) {
      checks.forEach { (check, isFine) ->
        PlugPermissionListItem(
          title = stringResource(check.title),
          description = stringResource(check.description(permissions, isFine)),
          icon = check.icon,
          isGranted = isFine,
          onClick = { onCheckClick(check) },
        )
      }
      PlugNavigationListItem(
        title = stringResource(R.string.about_original_title),
        description = stringResource(R.string.about_original_description),
        icon = Icons.Rounded.Language,
        onClick = onOriginalClick,
      )
    }
  }
}

private val AboutCheck.title: Int get() = when (this) {
  AboutCheck.Blocking -> R.string.about_blocking_title
  AboutCheck.UsageAccess -> R.string.about_usage_title
  AboutCheck.Overlay -> R.string.about_overlay_title
  AboutCheck.Notifications -> R.string.about_notifications_title
  AboutCheck.Battery -> R.string.about_battery_title
  AboutCheck.BackgroundPopups -> R.string.about_popups_title
}

private val AboutCheck.icon: ImageVector get() = when (this) {
  AboutCheck.Blocking -> Icons.Rounded.Shield
  AboutCheck.UsageAccess -> Icons.Rounded.QueryStats
  AboutCheck.Overlay -> Icons.Rounded.Layers
  AboutCheck.Notifications -> Icons.Rounded.Notifications
  AboutCheck.Battery -> Icons.Rounded.BatteryChargingFull
  AboutCheck.BackgroundPopups -> Icons.Rounded.OpenInNew
}

private fun AboutCheck.description(permissions: PermissionsState, isFine: Boolean): Int = when (this) {
  AboutCheck.Blocking -> when {
    isFine -> R.string.about_blocking_running
    permissions.accessibilityPermission -> R.string.about_blocking_stopped
    else -> R.string.about_blocking_off
  }
  AboutCheck.UsageAccess -> if (isFine) R.string.about_usage_on else R.string.about_usage_off
  AboutCheck.Overlay -> if (isFine) R.string.about_overlay_on else R.string.about_overlay_off
  AboutCheck.Notifications -> if (isFine) R.string.about_notifications_on else R.string.about_notifications_off
  AboutCheck.Battery -> if (isFine) R.string.about_battery_on else R.string.about_battery_off
  AboutCheck.BackgroundPopups -> R.string.about_popups_off
}
