package app.plugbrain.android.ui.main.compose

import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.plugbrain.android.R
import app.plugbrain.android.ui.applimits.AppLimitItem
import app.plugbrain.android.ui.designsystem.components.card.PlugStatusCard
import app.plugbrain.android.ui.designsystem.components.card.PlugStatusCardNotice
import app.plugbrain.android.ui.designsystem.components.card.PlugStatusCardVariant
import app.plugbrain.android.ui.designsystem.components.listitem.PlugAppIconStack
import app.plugbrain.android.ui.designsystem.components.listitem.PlugNavigationListItem
import app.plugbrain.android.ui.main.presentation.AppToday
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.mindifficulty.difficultyLevelText

/**
 * The dashboard: what PlugBrain is doing right now, then the user's setup. When PlugBrain is
 * paused, [onTurnBackOn] gets the missing permission so the caller can explain and request it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
  state: MainScreenState?,
  onAppsClick: () -> Unit,
  onAppLimitClick: (AppToday) -> Unit,
  onMinDifficultyClick: () -> Unit,
  onBatteryOptimizationClick: () -> Unit,
  onTurnBackOn: (RequiredPermission) -> Unit,
  onAboutClick: () -> Unit,
  modifier: Modifier = Modifier,
  onBackgroundPopupsClick: () -> Unit = {},
  onEarnTimeClick: () -> Unit = {},
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
          )
        },
        actions = {
          IconButton(onClick = onAboutClick) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = stringResource(R.string.about_open),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (state != null) {
      Column(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
      ) {
        StatusCard(
          status = state.status,
          notice = backgroundPopupsNotice(state.needsBackgroundPopups, onBackgroundPopupsClick)
            ?: batteryNotice(state.isBatteryOptimized, onBatteryOptimizationClick),
          onAppsClick = onAppsClick,
          onTurnBackOn = onTurnBackOn,
        )
        if (state.appsToday.isNotEmpty()) {
          PlugStatusCard(
            label = stringResource(R.string.dashboard_time_bank),
            icon = Icons.Rounded.Savings,
            headline = stringResource(R.string.dashboard_minutes_short, state.bankedMinutes),
            // Below zero when a habit ticked by mistake was unticked after its minutes were spent.
            headlineSupportingText = stringResource(
              if (state.bankedMinutes < 0) R.string.dashboard_time_bank_owed else R.string.dashboard_time_bank_supporting,
            ),
            body = stringResource(R.string.dashboard_time_bank_body),
            actionText = stringResource(R.string.dashboard_earn_time),
            onAction = onEarnTimeClick,
            modifier = Modifier.fillMaxWidth(),
          )
          DailyLimitsSection(appsToday = state.appsToday, onAppLimitClick = onAppLimitClick)
        }
        SetupSection(
          state = state,
          onAppsClick = onAppsClick,
          onMinDifficultyClick = onMinDifficultyClick,
        )
      }
    }
  }
}

@Composable
private fun StatusCard(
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
      body = stringResource(R.string.dashboard_next_challenge_level, status.nextChallengeLevel, status.maxChallengeLevel),
      modifier = modifier,
      notice = notice,
    )
    is DashboardStatus.AppsLocked -> PlugStatusCard(
      label = stringResource(R.string.dashboard_apps_locked),
      icon = Icons.Rounded.Lock,
      headline = status.awayMinutes?.let { stringResource(R.string.dashboard_away, shortDuration(it)) },
      body = stringResource(R.string.dashboard_unlock_level, status.challengeLevel),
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
        status.blockInterval,
        status.blockInterval,
      ),
      actionText = stringResource(R.string.dashboard_choose_apps),
      onAction = onAppsClick,
      modifier = modifier,
      notice = notice,
    )
  }
}

/**
 * A Xiaomi phone blocks the gate from opening until this is allowed, so it comes before the battery
 * notice.
 */
private fun backgroundPopupsNotice(needed: Boolean, onClick: () -> Unit): (@Composable () -> Unit)? =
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
private fun batteryNotice(isBatteryOptimized: Boolean, onClick: () -> Unit): (@Composable () -> Unit)? =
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

/** Today's use of each blocked app against its limit; a tap edits that app's limits. */
@Composable
private fun DailyLimitsSection(
  appsToday: List<AppToday>,
  onAppLimitClick: (AppToday) -> Unit,
) {
  Column {
    SectionTitle(stringResource(R.string.dashboard_daily_limits))
    appsToday.forEach { day ->
      AppLimitItem(day = day, icon = appIconPainter(day.app.icon), onClick = { onAppLimitClick(day) })
    }
  }
}

@Composable
private fun SectionTitle(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier
      .padding(bottom = 4.dp)
      .semantics { heading() },
  )
}

@Composable
private fun SetupSection(
  state: MainScreenState,
  onAppsClick: () -> Unit,
  onMinDifficultyClick: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.dashboard_your_setup))
    if (state.blockedApps.isEmpty()) {
      PlugNavigationListItem(
        title = stringResource(R.string.dashboard_blocked_apps_title),
        description = stringResource(R.string.dashboard_blocked_apps_none),
        icon = Icons.Rounded.Apps,
        onClick = onAppsClick,
      )
    } else {
      PlugNavigationListItem(
        title = pluralStringResource(
          R.plurals.dashboard_blocked_apps_count,
          state.blockedApps.size,
          state.blockedApps.size,
        ),
        icon = Icons.Rounded.Apps,
        onClick = onAppsClick,
        supportingContent = {
          PlugAppIconStack(
            icons = state.blockedApps.take(MAX_VISIBLE_ICONS).map { appIconPainter(it.icon) },
            totalCount = state.blockedApps.size,
            maxVisible = MAX_VISIBLE_ICONS,
          )
        },
      )
    }
    PlugNavigationListItem(
      title = stringResource(R.string.dashboard_min_difficulty),
      description = difficultyLevelText(state.minDifficulty),
      icon = Icons.Rounded.SignalCellularAlt,
      onClick = onMinDifficultyClick,
    )
  }
}

// The stack shows five icons and "+N" for the rest, so only those five are drawn.
private const val MAX_VISIBLE_ICONS = 5
private const val ICON_SIZE_PX = 96

/** App icons are already loaded drawables, so they are drawn right away instead of loading async. */
@Composable
private fun appIconPainter(icon: Drawable?): Painter {
  val fallback = rememberVectorPainter(Icons.Rounded.Android)
  return remember(icon) {
    icon?.let { BitmapPainter(it.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX).asImageBitmap()) }
  } ?: fallback
}

@Composable
private fun shortDuration(minutes: Long): String {
  val hours = minutes / 60
  return if (hours == 0L) {
    stringResource(R.string.dashboard_minutes_short, minutes)
  } else {
    stringResource(R.string.dashboard_hours_minutes_short, hours, minutes % 60)
  }
}
