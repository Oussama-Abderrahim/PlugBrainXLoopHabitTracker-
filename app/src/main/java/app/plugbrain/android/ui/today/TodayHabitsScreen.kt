package app.plugbrain.android.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.ui.boss.bossColor
import app.plugbrain.android.ui.boss.numberFormat
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.today.presentation.HabitGroup
import app.plugbrain.android.ui.today.presentation.HabitTile
import app.plugbrain.android.ui.today.presentation.TodayHabits
import java.time.LocalDate
import kotlin.math.floor

// Like a home screen of habit widgets: five to a row, or three with a large system font, so names
// stay readable.
private const val TILES_PER_ROW = 5
private const val LARGE_FONT_TILES_PER_ROW = 3
private const val LARGE_FONT_SCALE = 1.5f
private val TileGap = 8.dp
private const val RESCUE_ALPHA = 0.12f

/** What the quick shop has to pay with: the [coins] held and the time bank's [bankMinutes]. */
data class QuickShop(val coins: Int, val bankMinutes: Int) {
  /**
   * Whether [pass] can save [tile]'s miss: the coins for it, and no debt but the one this miss left,
   * which a skip pays back.
   */
  fun canSave(tile: HabitTile, pass: Pass): Boolean =
    Shop.canPay(pass.price, coins, bankMinutes + tile.lostMinutes) && (pass != Pass.SHIELD || tile.shields < Streak.MAX_SHIELDS)
}

/**
 * The Habits tab: today's habits in rows by tag, to tick with a tap or open with a hold, the ones
 * that need you first. A must missed today can be saved there and then, from the quick shop: a skip
 * pass gives its minutes back and keeps its streak, a shield keeps the streak. Earlier days, a new
 * habit and Loop's import are a button away.
 */
@Composable
fun TodayHabitsScreen(
  habits: TodayHabits?,
  onToggle: (habitId: String) -> Unit,
  onOpen: (habitId: String) -> Unit,
  onPastDays: () -> Unit,
  onNewHabit: () -> Unit,
  modifier: Modifier = Modifier,
  quickShop: QuickShop? = null,
  onSave: (habitId: String, pass: Pass, isYesterday: Boolean) -> Unit = { _, _, _ -> },
  onAway: () -> Unit = {},
  onBack: () -> Unit = {},
  date: LocalDate = LocalDate.now(),
) {
  val onTile: (HabitTile) -> Unit = { tile -> onToggle(tile.id) }
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      DatedTopBar(title = stringResource(R.string.habits_title), date = date) {
        IconButton(onClick = onAway) {
          Icon(imageVector = Icons.Rounded.Flight, contentDescription = stringResource(R.string.away_action), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onPastDays) {
          Icon(imageVector = Icons.Rounded.History, contentDescription = stringResource(R.string.habits_past_days), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onNewHabit) {
          Icon(imageVector = Icons.Rounded.Add, contentDescription = stringResource(R.string.habits_new), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (habits != null) {
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        habits.away?.let { away -> item(key = "away") { AwayCard(away, onBack = onBack, onChange = onAway) } }
        if (quickShop != null) {
          items(habits.missedMusts, key = { "missed:" + it.id }) { tile -> SaveMissCard(tile, quickShop, isYesterday = false, onSave) }
          items(habits.missedYesterday, key = { "yesterday:" + it.id }) { tile -> SaveMissCard(tile, quickShop, isYesterday = true, onSave) }
        }
        if (habits.needsYou.isNotEmpty()) {
          // The same tiles as in their rows, first: a tick in either ticks both.
          item(key = "needs") {
            HabitGroupRow(group = HabitGroup(stringResource(R.string.today_needs_you), habits.needsYou), onTile = onTile, onOpen = onOpen)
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
          HabitGroupRow(group = group, onTile = onTile, onOpen = onOpen)
        }
        if (habits.groups.isNotEmpty()) {
          item(key = "hint") {
            Text(text = stringResource(R.string.habits_tab_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

// "Fajr missed: −10 min", and the passes that save it, at their price. Yesterday's takes only a
// skip: a shield bought today guards the streak from today on.
@Composable
private fun SaveMissCard(tile: HabitTile, shop: QuickShop, isYesterday: Boolean, onSave: (String, Pass, Boolean) -> Unit) {
  val numbers = numberFormat()
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = bossColor().copy(alpha = RESCUE_ALPHA),
    border = BorderStroke(1.dp, bossColor()),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
      Text(
        text = stringResource(if (isYesterday) R.string.quick_shop_title_yesterday else R.string.quick_shop_title, tile.name, tile.lostMinutes),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(text = stringResource(if (isYesterday) R.string.quick_shop_text_yesterday else R.string.quick_shop_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlugButtonSecondary(
          text = stringResource(R.string.quick_shop_skip, numbers.format(Pass.SKIP.price)),
          onClick = { onSave(tile.id, Pass.SKIP, isYesterday) },
          enabled = shop.canSave(tile, Pass.SKIP),
        )
        if (!isYesterday) {
          PlugButtonSecondary(
            text = stringResource(R.string.quick_shop_shield, numbers.format(Pass.SHIELD.price)),
            onClick = { onSave(tile.id, Pass.SHIELD, false) },
            enabled = shop.canSave(tile, Pass.SHIELD),
          )
        }
      }
    }
  }
}

// A tag's habits, or a color's when they have no tag, five tiles to a row.
@Composable
private fun HabitGroupRow(
  group: HabitGroup,
  onTile: (HabitTile) -> Unit,
  onOpen: (habitId: String) -> Unit,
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
          HabitTileItem(tile = tile, onToggle = { onTile(tile) }, onOpen = { onOpen(tile.id) }, modifier = Modifier.width(tileWidth))
        }
      }
    }
  }
}
