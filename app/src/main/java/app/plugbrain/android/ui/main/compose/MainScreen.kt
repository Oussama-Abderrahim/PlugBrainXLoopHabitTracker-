package app.plugbrain.android.ui.main.compose

import android.graphics.drawable.Drawable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.WbTwilight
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.plugbrain.android.R
import app.plugbrain.android.ui.applimits.AppLimitItem
import app.plugbrain.android.ui.designsystem.components.listitem.PlugAppIconStack
import app.plugbrain.android.ui.designsystem.components.listitem.PlugNavigationListItem
import app.plugbrain.android.ui.main.presentation.AppToday
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.mindifficulty.difficultyLevelText
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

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
  onDayStartClick: () -> Unit = {},
  dataSummary: String? = null,
  onDataClick: () -> Unit = {},
  remindersSummary: String? = null,
  onRemindersClick: () -> Unit = {},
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
          TimeBankCard(bankedMinutes = state.bankedMinutes, onEarnTimeClick = onEarnTimeClick)
          DailyLimitsSection(appsToday = state.appsToday, onAppLimitClick = onAppLimitClick)
        }
        SetupSection(
          state = state,
          onAppsClick = onAppsClick,
          onMinDifficultyClick = onMinDifficultyClick,
          onDayStartClick = onDayStartClick,
          dataSummary = dataSummary,
          onDataClick = onDataClick,
          remindersSummary = remindersSummary,
          onRemindersClick = onRemindersClick,
        )
      }
    }
  }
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
  onDayStartClick: () -> Unit,
  dataSummary: String?,
  onDataClick: () -> Unit,
  remindersSummary: String?,
  onRemindersClick: () -> Unit,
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
    PlugNavigationListItem(
      title = stringResource(R.string.day_start_title),
      description = dayStartText(state.dayStart, state.nextDayStart),
      icon = Icons.Rounded.WbTwilight,
      onClick = onDayStartClick,
    )
    PlugNavigationListItem(
      title = stringResource(R.string.reminders_title),
      description = remindersSummary ?: stringResource(R.string.reminders_off),
      icon = Icons.Rounded.NotificationsActive,
      onClick = onRemindersClick,
    )
    PlugNavigationListItem(
      title = stringResource(R.string.data_title),
      description = dataSummary ?: stringResource(R.string.data_none_yet),
      icon = Icons.Rounded.Insights,
      onClick = onDataClick,
    )
  }
}

/** "00:00", or "00:00, 04:00 from tomorrow" once it was changed today. */
@Composable
private fun dayStartText(dayStart: LocalTime, nextDayStart: LocalTime?): String {
  val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])
  return nextDayStart?.let { stringResource(R.string.day_start_from_tomorrow, dayStart.format(format), it.format(format)) }
    ?: dayStart.format(format)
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
