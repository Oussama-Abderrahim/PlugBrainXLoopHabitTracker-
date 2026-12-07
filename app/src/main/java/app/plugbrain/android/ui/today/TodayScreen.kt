package app.plugbrain.android.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.main.compose.StatusCard
import app.plugbrain.android.ui.main.compose.TimeBankCard
import app.plugbrain.android.ui.main.compose.backgroundPopupsNotice
import app.plugbrain.android.ui.main.compose.batteryNotice
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.today.presentation.HabitGroup
import app.plugbrain.android.ui.today.presentation.TodayHabits
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.floor
import kotlin.math.roundToInt

// Like a home screen of habit widgets: five to a row, or three with a large system font, so names
// stay readable.
private const val TILES_PER_ROW = 5
private const val LARGE_FONT_TILES_PER_ROW = 3
private const val LARGE_FONT_SCALE = 1.5f
private const val PERCENT = 100
private val TileGap = 8.dp

/**
 * The first screen: the Brain's level, the day's stats, the habits that need you, then today's
 * habits in rows by tag, to tick with a tap, then the blocking status and time bank cards of the
 * Limits screen. When blocking needs the user (stopped, a permission, no app chosen), its card comes
 * first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
  state: MainScreenState?,
  habits: TodayHabits?,
  onToggle: (habitId: String) -> Unit,
  onEdit: (habitId: String) -> Unit,
  onEarnTimeClick: () -> Unit,
  onAppsClick: () -> Unit,
  onTurnBackOn: (RequiredPermission) -> Unit,
  onBatteryOptimizationClick: () -> Unit,
  onBackgroundPopupsClick: () -> Unit,
  modifier: Modifier = Modifier,
  date: LocalDate = LocalDate.now(),
) {
  val notice = state?.let {
    backgroundPopupsNotice(it.needsBackgroundPopups, onBackgroundPopupsClick) ?: batteryNotice(it.isBatteryOptimized, onBatteryOptimizationClick)
  }
  val statusFirst = state != null && (state.status !is DashboardStatus.Active || notice != null)
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(text = stringResource(R.string.today_title), style = MaterialTheme.typography.headlineMedium)
            Text(
              text = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(LocalConfiguration.current.locales[0])),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.padding(innerPadding),
    ) {
      if (state != null && statusFirst) {
        item(key = "status") { StatusCard(state.status, notice, onAppsClick, onTurnBackOn) }
      }
      if (habits != null) {
        habits.brain?.takeIf { habits.groups.isNotEmpty() }?.let { brain ->
          item(key = "brain") { BrainCard(level = brain.level, perfectDays = brain.perfectDays) }
        }
        item(key = "stats") { TodayStats(habits) }
        if (habits.needsYou.isNotEmpty()) {
          // The same tiles as in their rows, first: a tick in either ticks both.
          item(key = "needs") {
            HabitGroupRow(group = HabitGroup(stringResource(R.string.today_needs_you), habits.needsYou), onToggle = onToggle, onEdit = onEdit)
          }
        }
        if (habits.groups.isEmpty()) {
          item(key = "empty") {
            Text(
              text = stringResource(R.string.today_empty),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
          }
        }
        items(habits.groups, key = { group -> "group:" + group.tiles.first().id }) { group ->
          HabitGroupRow(group = group, onToggle = onToggle, onEdit = onEdit)
        }
      }
      if (state != null) {
        if (!statusFirst) {
          item(key = "status") { StatusCard(state.status, notice, onAppsClick, onTurnBackOn) }
        }
        item(key = "bank") { TimeBankCard(bankedMinutes = state.bankedMinutes, onEarnTimeClick = onEarnTimeClick) }
      }
    }
  }
}

// "9/21 done today · +95 min earned today · 62% habit strength", and how to use the tiles. Only the
// musts due today count in the 21; bonus habits done show as "+2 bonus".
@Composable
private fun TodayStats(habits: TodayHabits) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    // As tall as the tallest, when a large font wraps one of them.
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
      StatTile(
        value = stringResource(R.string.today_done_value, habits.doneCount, habits.totalCount),
        label = if (habits.bonusDone > 0) {
          pluralStringResource(R.plurals.today_done_bonus, habits.bonusDone, habits.bonusDone)
        } else {
          stringResource(R.string.today_done)
        },
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      StatTile(
        value = stringResource(R.string.habits_row_reward, habits.earnedMinutes),
        label = stringResource(R.string.today_earned),
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      StatTile(
        value = stringResource(R.string.today_strength_value, (habits.strength * PERCENT).roundToInt()),
        label = stringResource(R.string.today_strength),
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
    }
    if (habits.groups.isNotEmpty()) {
      Text(
        text = stringResource(R.string.today_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun StatTile(
  value: String,
  label: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
      Text(text = value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

// A tag's habits, or a color's when they have no tag, five tiles to a row.
@Composable
private fun HabitGroupRow(
  group: HabitGroup,
  onToggle: (habitId: String) -> Unit,
  onEdit: (habitId: String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    group.tag?.let { tag ->
      Text(
        text = tag,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { heading() },
      )
    }
    val columns = if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) LARGE_FONT_TILES_PER_ROW else TILES_PER_ROW
    BoxWithConstraints {
      // Rounded down: a fraction of a pixel too wide would push the last tile to the next line.
      val tileWidth = floor(((maxWidth - TileGap * (columns - 1)) / columns).value).dp
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalArrangement = Arrangement.spacedBy(TileGap),
        maxItemsInEachRow = columns,
      ) {
        group.tiles.forEach { tile ->
          HabitTileItem(tile = tile, onToggle = { onToggle(tile.id) }, onEdit = { onEdit(tile.id) }, modifier = Modifier.width(tileWidth))
        }
      }
    }
  }
}
