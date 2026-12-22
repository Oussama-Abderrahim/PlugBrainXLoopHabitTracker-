package app.plugbrain.android.ui.main.compose

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.card.PlugStatusCard
import app.plugbrain.android.ui.designsystem.components.card.PlugStatusCardNotice
import app.plugbrain.android.ui.designsystem.components.card.PlugStatusCardVariant
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.RequiredPermission

// The dashboard's two cards, on the Today screen and the Limits screen alike.

/** What PlugBrain is doing right now, with a [notice] when something stops the gate from opening. */
@Composable
internal fun StatusCard(
  status: DashboardStatus,
  notice: (@Composable () -> Unit)?,
  onAppsClick: () -> Unit,
  onTurnBackOn: (RequiredPermission) -> Unit,
) {
  val modifier = Modifier.fillMaxWidth()
  when (status) {
    is DashboardStatus.Active -> PlugStatusCard(
      label = stringResource(R.string.dashboard_active),
      icon = Icons.Rounded.Psychology,
      headline = stringResource(R.string.dashboard_minutes_short, status.minutesLeft),
      headlineSupportingText = stringResource(R.string.dashboard_minutes_left_today),
      progress = status.usedFraction,
      body = stringResource(R.string.dashboard_active_body),
      modifier = modifier,
      notice = notice,
    )
    is DashboardStatus.AppsLocked -> PlugStatusCard(
      label = stringResource(R.string.dashboard_apps_locked),
      icon = Icons.Rounded.Lock,
      headline = status.awayMinutes?.let { stringResource(R.string.dashboard_away, shortDuration(it)) },
      body = stringResource(R.string.dashboard_locked_body),
      modifier = modifier,
      notice = notice,
    )
    is DashboardStatus.Paused -> PlugStatusCard(
      label = stringResource(R.string.dashboard_paused),
      icon = Icons.Rounded.WarningAmber,
      variant = PlugStatusCardVariant.Warning,
      body = stringResource(
        when (status.missingPermission) {
          RequiredPermission.Accessibility -> R.string.dashboard_paused_accessibility
          RequiredPermission.AccessibilityStopped -> R.string.dashboard_paused_accessibility_stopped
          RequiredPermission.UsageAccess -> R.string.dashboard_paused_usage_access
          RequiredPermission.Overlay -> R.string.dashboard_paused_overlay
        },
      ),
      actionText = stringResource(R.string.dashboard_turn_back_on),
      onAction = { onTurnBackOn(status.missingPermission) },
      modifier = modifier,
    )
    is DashboardStatus.NothingToBlock -> PlugStatusCard(
      label = stringResource(R.string.dashboard_nothing_to_block),
      icon = Icons.Rounded.Apps,
      body = pluralStringResource(
        R.plurals.dashboard_nothing_to_block_description,
        status.dailyLimit,
        status.dailyLimit,
      ),
      actionText = stringResource(R.string.dashboard_choose_apps),
      onAction = onAppsClick,
      modifier = modifier,
      notice = notice,
    )
  }
}

/** Between boss fights the blocked apps are closed: picking the next boss comes before anything else. */
internal fun bossNotice(needed: Boolean, onClick: () -> Unit): (@Composable () -> Unit)? =
  if (needed) {
    {
      PlugStatusCardNotice(
        title = stringResource(R.string.dashboard_boss_title),
        description = stringResource(R.string.dashboard_boss_description),
        icon = Icons.Rounded.Shield,
        onClick = onClick,
      )
    }
  } else {
    null
  }

/**
 * A Xiaomi phone blocks the gate from opening until this is allowed, so it comes before the battery
 * notice.
 */
internal fun backgroundPopupsNotice(needed: Boolean, onClick: () -> Unit): (@Composable () -> Unit)? =
  if (needed) {
    {
      PlugStatusCardNotice(
        title = stringResource(R.string.dashboard_popups_title),
        description = stringResource(R.string.dashboard_popups_description),
        icon = Icons.Rounded.Security,
        onClick = onClick,
      )
    }
  } else {
    null
  }

/**
 * Optional, so it only shows until the user lets PlugBrain run in the background. A paused card
 * already asks for a required permission, so it waits until that one is back.
 */
internal fun batteryNotice(isBatteryOptimized: Boolean, onClick: () -> Unit): (@Composable () -> Unit)? =
  if (isBatteryOptimized) {
    {
      PlugStatusCardNotice(
        title = stringResource(R.string.dashboard_battery_title),
        description = stringResource(R.string.dashboard_battery_description),
        icon = Icons.Rounded.BatteryChargingFull,
        onClick = onClick,
      )
    }
  } else {
    null
  }

/**
 * Today's time bank: minutes earned by habits, to spend at a gate, and a way to earn more. A day that
 * started owing [debtCutMinutes] says every limit is that much shorter today.
 */
@Composable
internal fun TimeBankCard(
  bankedMinutes: Int,
  onEarnTimeClick: () -> Unit,
  modifier: Modifier = Modifier,
  debtCutMinutes: Int = 0,
) {
  PlugStatusCard(
    label = stringResource(R.string.dashboard_time_bank),
    icon = Icons.Rounded.Savings,
    headline = stringResource(R.string.dashboard_minutes_short, bankedMinutes),
    // Below zero when a habit ticked by mistake was unticked after its minutes were spent.
    headlineSupportingText = stringResource(
      if (bankedMinutes < 0) R.string.dashboard_time_bank_owed else R.string.dashboard_time_bank_supporting,
    ),
    body = if (debtCutMinutes > 0) {
      pluralStringResource(R.plurals.dashboard_time_bank_debt_cut, debtCutMinutes, debtCutMinutes)
    } else {
      stringResource(R.string.dashboard_time_bank_body)
    },
    actionText = stringResource(R.string.dashboard_earn_time),
    onAction = onEarnTimeClick,
    modifier = modifier.fillMaxWidth(),
  )
}

/** "45m" or "1h 20m". */
@Composable
internal fun shortDuration(minutes: Long): String {
  val hours = minutes / 60
  return if (hours == 0L) {
    stringResource(R.string.dashboard_minutes_short, minutes)
  } else {
    stringResource(R.string.dashboard_hours_minutes_short, hours, minutes % 60)
  }
}
