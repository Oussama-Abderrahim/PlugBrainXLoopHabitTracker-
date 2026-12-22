package app.plugbrain.android.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Roster
import app.plugbrain.android.habits.stats.Fix
import app.plugbrain.android.habits.stats.Rescue
import app.plugbrain.android.habits.stats.WeeklyReview
import app.plugbrain.android.habits.stats.Win
import app.plugbrain.android.ui.boss.difficultyName
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.main.compose.shortDuration
import app.plugbrain.android.ui.report.ReportHighlights
import app.plugbrain.android.ui.report.ReportTiles
import app.plugbrain.android.ui.report.Verdict
import app.plugbrain.android.ui.today.SectionCard
import app.plugbrain.android.ui.today.StatRow
import app.plugbrain.android.ui.today.missedColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * The weekly review: the seven days to Thursday against the week before, what went well, the
 * fights, one must to rescue with a change to make (only on a tap), and the week's numbers. Null
 * [review] while it loads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(
  review: WeeklyReview?,
  onFix: (habitId: String, name: String, fix: Fix) -> Unit,
  onOpenHabit: (habitId: String) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  made: FixMade? = null,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(text = stringResource(R.string.review_title), style = MaterialTheme.typography.headlineMedium)
            review?.let {
              Text(text = weekDates(it.days), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.habit_page_back))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (review != null) {
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        review.before?.let { before -> item(key = "verdict") { Verdict(review.week, before) } }
        item(key = "tiles") { ReportTiles(review.week) }
        item(key = "wins") { WinsCard(review.wins) }
        if (review.fights.isNotEmpty()) item(key = "fights") { FightsCard(review.fights) }
        item(key = "rescue") { RescueCard(review.rescue, made, onFix, onOpenHabit) }
        item(key = "highlights") { ReportHighlights(review.week) }
      }
    }
  }
}

@Composable
private fun WinsCard(wins: List<Win>) {
  SectionCard(title = stringResource(R.string.review_wins)) {
    if (wins.isEmpty()) {
      Text(text = stringResource(R.string.review_no_wins), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    wins.forEach { win ->
      Text(text = winText(win), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}

@Composable
private fun winText(win: Win): String = when (win) {
  is Win.BossBeaten -> stringResource(if (win.isRaid) R.string.review_win_raid else R.string.review_win_boss, bossName(win.bossId))
  is Win.KeptMore -> stringResource(R.string.review_win_kept, win.now, win.before)
  is Win.PerfectDays -> pluralStringResource(R.plurals.review_win_perfect, win.days, win.days)
  is Win.LongStreak -> pluralStringResource(R.plurals.review_win_streak, win.days, win.name, win.days)
  is Win.Stronger -> pluralStringResource(R.plurals.review_win_stronger, win.points, win.name, win.points)
  is Win.LessScreenTime -> stringResource(R.string.review_win_less_screen, shortDuration(win.minutes))
}

// "Beat Walter · Champion   +210 coins", one row a fight.
@Composable
private fun FightsCard(fights: List<FightResult>) {
  SectionCard(title = stringResource(R.string.review_fights)) {
    fights.forEach { fight ->
      val name = bossName(fight.bossId)
      StatRow(
        label = if (fight.won) {
          stringResource(R.string.review_fight_won, name, difficultyName(fight.difficulty))
        } else {
          stringResource(R.string.review_fight_lost, name, difficultyName(fight.difficulty))
        },
        value = pluralStringResource(R.plurals.review_fight_coins, abs(fight.coins), fight.coins),
        valueColor = if (fight.coins < 0) missedColor() else MaterialTheme.colorScheme.primary,
      )
    }
  }
}

@Composable
private fun RescueCard(
  rescue: Rescue?,
  made: FixMade?,
  onFix: (String, String, Fix) -> Unit,
  onOpenHabit: (String) -> Unit,
) {
  SectionCard(
    title = stringResource(R.string.review_rescue),
    subtitle = rescue?.let { stringResource(R.string.review_rescue_missed, it.name, it.missed, it.due) },
  ) {
    if (rescue == null) {
      Text(text = stringResource(R.string.review_no_rescue), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      return@SectionCard
    }
    val fix = rescue.fix
    val isMade = made?.habitId == rescue.habitId
    Text(
      text = when {
        isMade -> stringResource(R.string.review_fix_made, rescue.name)
        fix != null -> fixText(fix)
        else -> stringResource(R.string.review_no_fix)
      },
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      if (fix != null && !isMade) PlugButtonPrimary(text = fixLabel(fix), onClick = { onFix(rescue.habitId, rescue.name, fix) })
      PlugButtonSecondary(text = stringResource(R.string.review_open_habit), onClick = { onOpenHabit(rescue.habitId) })
    }
  }
}

@Composable
private fun fixText(fix: Fix): String = when (fix) {
  is Fix.LowerCount -> stringResource(R.string.review_fix_lower, fix.to, fix.from)
  is Fix.LongerTime -> stringResource(R.string.review_fix_longer, fix.to.end.toString())
  is Fix.FewerDays -> pluralStringResource(R.plurals.review_fix_fewer_days, fix.times, fix.times)
  is Fix.FewerTimes -> pluralStringResource(R.plurals.review_fix_fewer_times, fix.to, fix.to, fix.from)
}

@Composable
private fun fixLabel(fix: Fix): String = when (fix) {
  is Fix.LowerCount -> stringResource(R.string.review_fix_lower_button, fix.to)
  is Fix.LongerTime -> stringResource(R.string.review_fix_longer_button, fix.to.end.toString())
  is Fix.FewerDays -> pluralStringResource(R.plurals.review_fix_fewer_days_button, fix.times, fix.times)
  is Fix.FewerTimes -> pluralStringResource(R.plurals.review_fix_fewer_times_button, fix.to, fix.to)
}

private fun bossName(id: String): String = Roster.boss(id)?.name ?: id

// "Fri, Dec 4 – Thu, Dec 10".
@Composable
private fun weekDates(days: LongRange): String {
  val format = DateTimeFormatter.ofPattern("EEE, MMM d", LocalConfiguration.current.locales[0] ?: Locale.ROOT)
  return LocalDate.ofEpochDay(days.first).format(format) + " – " + LocalDate.ofEpochDay(days.last).format(format)
}
