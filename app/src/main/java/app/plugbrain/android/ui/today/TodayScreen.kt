package app.plugbrain.android.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.boss.BossCard
import app.plugbrain.android.ui.boss.GameCard
import app.plugbrain.android.ui.boss.RaidCard
import app.plugbrain.android.ui.main.compose.StatusCard
import app.plugbrain.android.ui.main.compose.TimeBankCard
import app.plugbrain.android.ui.main.compose.backgroundPopupsNotice
import app.plugbrain.android.ui.main.compose.batteryNotice
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.today.presentation.TodayHabits
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt

private const val PERCENT = 100

/**
 * The first screen, the day in the game: the boss fought, the month's raid, the player's level,
 * coins and stakes with the way to the shop, trophies and records, then the day's stats and the
 * habits that need you (a tap goes to the Habits tab), then the blocking status and time bank cards.
 * When blocking needs the user (stopped, a permission, no app chosen), its card comes first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
  state: MainScreenState?,
  habits: TodayHabits?,
  onReportClick: () -> Unit,
  onEarnTimeClick: () -> Unit,
  onAppsClick: () -> Unit,
  onTurnBackOn: (RequiredPermission) -> Unit,
  onBatteryOptimizationClick: () -> Unit,
  onBackgroundPopupsClick: () -> Unit,
  modifier: Modifier = Modifier,
  boss: BossStatus? = null,
  bossPicture: ImageBitmap? = null,
  onBossClick: () -> Unit = {},
  onPickBoss: () -> Unit = {},
  onShopClick: () -> Unit = {},
  onTrophiesClick: () -> Unit = {},
  onHabitsClick: () -> Unit = {},
  isReviewReady: Boolean = false,
  onReviewClick: () -> Unit = {},
  onAddRamadanPack: () -> Unit = {},
  onShiftRamadan: (Int) -> Unit = {},
  onAway: () -> Unit = {},
  onBack: () -> Unit = {},
  date: LocalDate = LocalDate.now(),
) {
  val notice = state?.let {
    backgroundPopupsNotice(it.needsBackgroundPopups, onBackgroundPopupsClick) ?: batteryNotice(it.isBatteryOptimized, onBatteryOptimizationClick)
  }
  val statusFirst = state != null && (state.status !is DashboardStatus.Active || notice != null)
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      DatedTopBar(title = stringResource(R.string.today_title), date = date) {
        IconButton(onClick = onAway) {
          Icon(imageVector = Icons.Rounded.Flight, contentDescription = stringResource(R.string.away_action), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.padding(innerPadding),
    ) {
      if (state != null && statusFirst) {
        item(key = "status") { StatusCard(state.status, notice, onAppsClick, onTurnBackOn) }
      }
      habits?.away?.let { away -> item(key = "away") { AwayCard(away, onBack = onBack, onChange = onAway) } }
      habits?.comeback?.let { comeback -> item(key = "comeback") { ComebackCard(comeback, doneToday = habits.doneCount, dueToday = habits.totalCount) } }
      // Ramadan first while it's on; before it, after the day's numbers.
      val ramadan = habits?.ramadan
      if (ramadan?.day != null) {
        item(key = "ramadan") { RamadanCard(ramadan, onAddPack = onAddRamadanPack, onShift = onShiftRamadan) }
      }
      if (isReviewReady) {
        item(key = "review") { LineCard(stringResource(R.string.review_card_title), stringResource(R.string.review_card_text), onReviewClick) }
      }
      boss?.let { status ->
        item(key = "boss") { BossCard(status, bossPicture, onOpen = onBossClick, onPickBoss = onPickBoss) }
        status.raid?.let { raid -> item(key = "raid") { RaidCard(raid) } }
        item(key = "game") {
          GameCard(status, onShop = onShopClick, onTrophies = onTrophiesClick, onRecords = onReportClick, perfectDays = habits?.brain?.perfectDays ?: 0)
        }
      }
      habits?.let { today ->
        item(key = "stats") { TodayStats(today, onReportClick) }
        today.ramadan?.takeIf { it.day == null }?.let { ahead ->
          item(key = "ramadan") { RamadanCard(ahead, onAddPack = onAddRamadanPack, onShift = onShiftRamadan) }
        }
        if (today.needsYou.isNotEmpty()) item(key = "needs") { NeedsYouLine(today, onHabitsClick) }
      }
      if (state != null) {
        if (!statusFirst) {
          item(key = "status") { StatusCard(state.status, notice, onAppsClick, onTurnBackOn) }
        }
        item(key = "bank") { TimeBankCard(bankedMinutes = state.bankedMinutes, onEarnTimeClick = onEarnTimeClick, debtCutMinutes = state.debtCutMinutes) }
      }
    }
  }
}

/** A tab's title over today's date. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatedTopBar(
  title: String,
  date: LocalDate,
  actions: @Composable RowScope.() -> Unit = {},
) {
  TopAppBar(
    title = {
      Column {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Text(
          text = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(LocalConfiguration.current.locales[0])),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    actions = actions,
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
  )
}

// "9/21 done today · +95 min earned today · 62% habit strength". Only the musts due today count in
// the 21; bonus habits done show as "+2 bonus", minutes lost to misses as "-10 missed". A tap opens
// the records.
@Composable
private fun TodayStats(habits: TodayHabits, onReportClick: () -> Unit) {
  // As tall as the tallest, when a large font wraps one of them.
  Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .height(IntrinsicSize.Min)
      .clickable(onClickLabel = stringResource(R.string.brain_report_open), onClick = onReportClick),
  ) {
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
      label = when {
        habits.lostMinutes > 0 -> stringResource(R.string.today_earned_lost, habits.lostMinutes)
        habits.isDoubleBank -> stringResource(R.string.today_earned_double)
        else -> stringResource(R.string.today_earned)
      },
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
    StatTile(
      value = stringResource(R.string.today_strength_value, (habits.strength * PERCENT).roundToInt()),
      label = stringResource(R.string.today_strength),
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
  }
}

// "Needs you: Fajr, Squats and 1 more ›", to the Habits tab.
@Composable
private fun NeedsYouLine(habits: TodayHabits, onClick: () -> Unit) {
  val names = habits.needsYou.take(NEEDS_YOU_NAMES).joinToString(", ") { it.name }
  val more = habits.needsYou.size - NEEDS_YOU_NAMES
  LineCard(
    title = stringResource(R.string.today_needs_you),
    text = if (more > 0) pluralStringResource(R.plurals.today_needs_you_more, more, names, more) else names,
    onClick = onClick,
  )
}

// A title and a line, as one card to tap, with an arrow to say it opens something.
@Composable
private fun LineCard(title: String, text: String, onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .clickable(onClick = onClick),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Icon(imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

private const val NEEDS_YOU_NAMES = 3
