package app.plugbrain.android.ui.habitpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.stats.HabitReport
import app.plugbrain.android.ui.habits.loopColor
import app.plugbrain.android.ui.habits.scheduleText
import app.plugbrain.android.ui.today.SectionCard
import app.plugbrain.android.ui.today.StatRow
import app.plugbrain.android.ui.today.StatTile
import app.plugbrain.android.ui.today.flameColor
import app.plugbrain.android.ui.today.healthColor
import app.plugbrain.android.ui.today.healthText
import app.plugbrain.android.ui.today.missedColor
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import kotlin.math.roundToInt

internal const val PERCENT = 100
private const val TRACK_ALPHA = 0.2f

/**
 * One habit: how it's doing and its streak, its strength over the last 13 weeks, those weeks day by
 * day, the weekday it slips on, and its numbers. Null [report] while it loads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitPageScreen(
  report: HabitReport?,
  onEdit: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = report?.name.orEmpty(),
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.habit_page_back))
          }
        },
        actions = {
          if (report != null) {
            IconButton(onClick = onEdit) {
              Icon(imageVector = Icons.Rounded.Edit, contentDescription = stringResource(R.string.habits_edit))
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (report != null) {
      val color = loopColor(report.color) ?: MaterialTheme.colorScheme.primary
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        item(key = "health") { HealthLine(report) }
        item(key = "summary") { Summary(report) }
        item(key = "strength") { StrengthCard(report, color) }
        item(key = "calendar") { CalendarCard(report, color) }
        if (report.schedule.kind == HabitSchedule.Kind.DAILY || report.schedule.kind == HabitSchedule.Kind.WEEKDAYS) {
          item(key = "weekdays") { WeekdaysCard(report) }
        }
        item(key = "numbers") { NumbersCard(report) }
      }
    }
  }
}

// "● Thriving · Mon, Wed, Fri · bonus"
@Composable
private fun HealthLine(report: HabitReport) {
  val dot = healthColor(report.health)
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    dot?.let { Box(modifier = Modifier.size(10.dp).background(it, CircleShape)) }
    Text(
      text = listOfNotNull(
        healthText(report.health),
        scheduleText(report.schedule) ?: stringResource(R.string.habit_page_every_day),
        stringResource(if (report.isBonus) R.string.habits_row_bonus else R.string.habit_page_must),
      ).joinToString(" · "),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun Summary(report: HabitReport) {
  val streak = report.streak
  val unit = when (report.schedule.kind) {
    HabitSchedule.Kind.WEEKLY -> R.plurals.habit_page_streak_weeks
    HabitSchedule.Kind.MONTHLY -> R.plurals.habit_page_streak_months
    else -> R.plurals.habit_page_streak_days
  }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
      StatTile(
        value = stringResource(R.string.today_strength_value, (report.strength * PERCENT).roundToInt()),
        label = stringResource(R.string.today_strength),
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      StatTile(
        value = stringResource(R.string.today_flame, streak.current),
        label = pluralStringResource(unit, streak.current),
        valueColor = flameColor(),
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
      StatTile(
        value = streak.best.toString(),
        label = stringResource(R.string.habit_page_best),
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
      StatTile(
        value = stringResource(R.string.habit_page_shields_value, streak.shields, Streak.MAX_SHIELDS),
        label = pluralStringResource(R.plurals.habit_page_shields, streak.shields),
        modifier = Modifier.weight(1f).fillMaxHeight(),
      )
    }
    Text(
      text = stringResource(R.string.habit_page_shields_hint, Streak.SHIELD_EVERY, Streak.MAX_SHIELDS),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun StrengthCard(report: HabitReport, color: Color) {
  val first = report.strengths.firstOrNull() ?: 0f
  SectionCard(title = stringResource(R.string.habit_page_strength_title), subtitle = stringResource(R.string.habit_page_strength_subtitle)) {
    StrengthChart(
      strengths = report.strengths,
      color = color,
      description = stringResource(
        R.string.habit_page_strength_description,
        (first * PERCENT).roundToInt(),
        (report.strength * PERCENT).roundToInt(),
      ),
    )
  }
}

@Composable
private fun CalendarCard(report: HabitReport, color: Color) {
  SectionCard(title = stringResource(R.string.habit_page_calendar_title)) {
    HabitCalendar(report = report, color = color)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      calendarLegend(color).forEach { (swatch, label) -> LegendItem(swatch, label) }
    }
  }
}

@Composable
private fun WeekdaysCard(report: HabitReport) {
  val locale = LocalConfiguration.current.locales[0]
  val slipsOn = report.slipsOn
  val slipping = healthColor(HabitHealth.SLIPPING) ?: MaterialTheme.colorScheme.error
  SectionCard(
    title = stringResource(R.string.habit_page_weekdays_title),
    subtitle = slipsOn?.let { stringResource(R.string.habit_page_slips_on, it.getDisplayName(TextStyle.FULL, locale)) }
      ?: stringResource(R.string.habit_page_no_slip),
  ) {
    report.weekdays.forEach { record ->
      val rate = record.keptRate
      val barColor = if (record.day == slipsOn) slipping else MaterialTheme.colorScheme.primary
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = record.day.getDisplayName(TextStyle.SHORT, locale),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.widthIn(min = 40.dp),
        )
        LinearProgressIndicator(
          progress = { rate ?: 0f },
          color = barColor,
          trackColor = barColor.copy(alpha = TRACK_ALPHA),
          gapSize = 0.dp,
          drawStopIndicator = {},
          modifier = Modifier.weight(1f).height(8.dp),
        )
        Text(
          text = rate?.let { stringResource(R.string.today_strength_value, (it * PERCENT).roundToInt()) } ?: "–",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.widthIn(min = 40.dp),
        )
      }
    }
  }
}

@Composable
private fun NumbersCard(report: HabitReport) {
  val locale = LocalConfiguration.current.locales[0]
  val numbers = NumberFormat.getIntegerInstance(locale)
  SectionCard(title = stringResource(R.string.habit_page_numbers_title)) {
    StatRow(label = stringResource(R.string.habit_page_times_done), value = numbers.format(report.timesDone))
    StatRow(label = pluralStringResource(R.plurals.habit_page_last_days, HabitReport.MONTH_DAYS, HabitReport.MONTH_DAYS), value = numbers.format(report.doneLastMonth))
    StatRow(label = stringResource(R.string.habit_page_minutes), value = stringResource(R.string.habits_row_reward, report.minutesEarned.toInt()))
    if (report.minutesLost > 0) {
      StatRow(
        label = stringResource(R.string.report_lost),
        value = stringResource(R.string.report_lost_value, report.minutesLost.toInt()),
        valueColor = missedColor(),
      )
    }
    StatRow(
      label = stringResource(R.string.habit_page_since),
      value = report.since?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)) }
        ?: stringResource(R.string.habit_page_never),
    )
  }
}
