package app.plugbrain.android.ui.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Record
import app.plugbrain.android.habits.stats.BrainReport
import app.plugbrain.android.habits.stats.HabitPeriod
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.habits.stats.reportPeriod
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.habitpage.PERCENT
import app.plugbrain.android.ui.habits.loopColor
import app.plugbrain.android.ui.main.compose.shortDuration
import app.plugbrain.android.ui.today.SectionCard
import app.plugbrain.android.ui.today.StatRow
import app.plugbrain.android.ui.today.StatTile
import app.plugbrain.android.ui.today.flameColor
import app.plugbrain.android.ui.today.missedColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SECONDS_PER_MINUTE = 60
private const val SELECTED_ALPHA = 0.14f

/**
 * The records: the achievements earned, with the way to the trophy wall, then a week or a month,
 * whether it's ahead of the one before, in two tiles (the musts kept, the strength) and four rows
 * (perfect days, time earned, time in the blocked apps, gates walked away from), and the habits
 * that grew stronger and weaker. Null [state] while it loads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrainReportScreen(
  state: ReportState?,
  onSpan: (ReportSpan) -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  records: List<Record> = emptyList(),
  onTrophies: () -> Unit = {},
  onReview: (() -> Unit)? = null,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.report_title), style = MaterialTheme.typography.headlineMedium) },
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
    if (state != null) {
      val report = state.report
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        if (records.isNotEmpty()) {
          item(key = "achievements") { AchievementsTitle(onTrophies) }
          items(records.chunked(2), key = { row -> row.first().badge.name }) { row -> BadgeRow(row) }
        }
        onReview?.let { open -> item(key = "review") { PlugButtonSecondary(text = stringResource(R.string.report_review), onClick = open, modifier = Modifier.fillMaxWidth()) } }
        item(key = "span") { SpanPicker(selected = report.span, onSpan = onSpan) }
        item(key = "period") { PeriodNavigator(state, onPrevious, onNext) }
        state.previous?.let { previous -> item(key = "verdict") { Verdict(report, previous) } }
        item(key = "tiles") { ReportTiles(report) }
        item(key = "highlights") { ReportHighlights(report) }
        if (report.stronger.isNotEmpty()) {
          item(key = "stronger") { ChangesCard(stringResource(R.string.report_stronger), report.stronger, isUp = true) }
        }
        if (report.weaker.isNotEmpty()) {
          item(key = "weaker") { ChangesCard(stringResource(R.string.report_weaker), report.weaker, isUp = false) }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpanPicker(selected: ReportSpan, onSpan: (ReportSpan) -> Unit) {
  SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
    ReportSpan.entries.forEachIndexed { index, span ->
      SegmentedButton(
        selected = span == selected,
        onClick = { onSpan(span) },
        shape = SegmentedButtonDefaults.itemShape(index = index, count = ReportSpan.entries.size),
        colors = SegmentedButtonDefaults.colors(
          activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = SELECTED_ALPHA),
          activeContentColor = MaterialTheme.colorScheme.primary,
          inactiveContainerColor = MaterialTheme.colorScheme.background,
        ),
      ) {
        Text(text = stringResource(if (span == ReportSpan.WEEK) R.string.report_week else R.string.report_month))
      }
    }
  }
}

// "‹  This week  ›" over "Dec 7 – Dec 13".
@Composable
private fun PeriodNavigator(state: ReportState, onPrevious: () -> Unit, onNext: () -> Unit) {
  val report = state.report
  val isWeek = report.span == ReportSpan.WEEK
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    IconButton(onClick = onPrevious, enabled = state.hasPrevious) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        contentDescription = stringResource(if (isWeek) R.string.report_previous_week else R.string.report_previous_month),
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
      Text(
        text = periodTitle(report),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = periodDates(report, LocalConfiguration.current.locales[0]),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
    IconButton(onClick = onNext, enabled = state.hasNext) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = stringResource(if (isWeek) R.string.report_next_week else R.string.report_next_month),
      )
    }
  }
}

// "This week", "Last week", "Week of Nov 2"; "This month", "Last month", "October 2026".
@Composable
private fun periodTitle(report: BrainReport): String {
  val locale = LocalConfiguration.current.locales[0]
  val isWeek = report.span == ReportSpan.WEEK
  // A week report starts on the first day of the week.
  val todays = reportPeriod(report.span, report.today, LocalDate.ofEpochDay(report.days.first).dayOfWeek)
  return when {
    report.isCurrent -> stringResource(if (isWeek) R.string.report_this_week else R.string.report_this_month)
    report.days.last + 1 == todays.first -> stringResource(if (isWeek) R.string.report_last_week else R.string.report_last_month)
    isWeek -> stringResource(R.string.report_week_of, LocalDate.ofEpochDay(report.days.first).format(dayFormat(locale)))
    else -> LocalDate.ofEpochDay(report.days.first).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
  }
}

private fun dayFormat(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", locale)

private fun periodDates(report: BrainReport, locale: Locale): String {
  val format = dayFormat(locale)
  return LocalDate.ofEpochDay(report.days.first).format(format) + " – " + LocalDate.ofEpochDay(report.days.last).format(format)
}

/** The musts kept and the strength, in two tiles. */
@Composable
internal fun ReportTiles(report: BrainReport) {
  val strength = (report.strength * PERCENT).roundToInt()
  val change = strength - (report.strengthBefore * PERCENT).roundToInt()
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
    StatTile(
      value = if (report.mustsDue > 0) stringResource(R.string.today_done_value, report.mustsKept, report.mustsDue) else "–",
      label = report.mustRate?.let { stringResource(R.string.report_musts_kept_rate, (it * PERCENT).roundToInt()) }
        ?: stringResource(R.string.report_musts_kept),
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
    StatTile(
      value = stringResource(R.string.today_strength_value, strength),
      label = when {
        change > 0 -> stringResource(R.string.report_strength_up, change)
        change < 0 -> stringResource(R.string.report_strength_down, -change)
        else -> stringResource(R.string.today_strength)
      },
      modifier = Modifier.weight(1f).fillMaxHeight(),
    )
  }
}

/** Perfect days, time earned and lost, time in the blocked apps, gates walked away from. */
@Composable
internal fun ReportHighlights(report: BrainReport) {
  val earned = stringResource(R.string.habits_row_reward, report.minutesEarned.toInt())
  SectionCard(title = stringResource(R.string.report_highlights), subtitle = journalNote(report)) {
    StatRow(label = stringResource(R.string.report_perfect_days), value = report.perfectDays.toString(), valueColor = flameColor())
    StatRow(
      label = stringResource(R.string.report_earned),
      value = if (report.minutesLost > 0) {
        stringResource(R.string.minutes_earned_lost, earned, stringResource(R.string.report_lost_value, report.minutesLost.toInt()))
      } else {
        earned
      },
    )
    StatRow(label = stringResource(R.string.report_blocked_time), value = shortDuration(report.blockedSeconds / SECONDS_PER_MINUTE))
    StatRow(
      label = stringResource(R.string.report_gates_left),
      value = stringResource(R.string.report_gates_left_value, report.gatesLeft, report.gatesShown),
    )
  }
}

// "From Dec 3, when the journal began.", for a period the journal only covers part of.
@Composable
private fun journalNote(report: BrainReport): String? = report.journalSince?.let {
  stringResource(R.string.report_journal_since, LocalDate.ofEpochDay(it).format(dayFormat(LocalConfiguration.current.locales[0])))
}

// "● Fajr   +14", the points of strength it gained or lost.
@Composable
private fun ChangesCard(title: String, habits: List<HabitPeriod>, isUp: Boolean) {
  SectionCard(title = title) {
    habits.forEach { habit ->
      val points = ((habit.strength - habit.strengthBefore) * PERCENT).roundToInt()
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).background(loopColor(habit.color) ?: Color.Gray, CircleShape))
        Text(
          text = habit.name,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Text(
          text = stringResource(if (isUp) R.string.report_points_up else R.string.report_points_down, abs(points)),
          style = MaterialTheme.typography.labelLarge,
          color = if (isUp) MaterialTheme.colorScheme.primary else missedColor(),
        )
      }
    }
  }
}
