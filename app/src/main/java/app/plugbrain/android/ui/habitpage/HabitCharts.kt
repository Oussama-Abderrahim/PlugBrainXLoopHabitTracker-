package app.plugbrain.android.ui.habitpage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.stats.DayMark
import app.plugbrain.android.habits.stats.HabitReport
import app.plugbrain.android.ui.today.healthColor
import java.time.LocalDate
import java.time.format.TextStyle as DateTextStyle

private const val FILL_ALPHA = 0.15f
private const val MISSED_ALPHA = 0.45f
private const val REST_ALPHA = 0.16f
private const val SKIPPED_ALPHA = 0.3f
private const val UNTRACKED_ALPHA = 0.06f
private const val GRID_ALPHA = 0.6f
private const val HALF = 0.5f
private const val DASH = 4f

// A skipped day's slash, from a quarter in to a quarter from the far corner.
private const val SLASH_START = 0.25f
private const val SLASH_END = 0.75f

// A month's label only where there's room for it: three weeks to the next.
private const val MONTH_LABEL_WEEKS = 3

/** The strength, 0 to 100%, day by day, as a line in the habit's [color] over a faint fill. */
@Composable
internal fun StrengthChart(
  strengths: List<Float>,
  color: Color,
  description: String,
  modifier: Modifier = Modifier,
) {
  val grid = MaterialTheme.colorScheme.outlineVariant
  val measurer = rememberTextMeasurer()
  val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val full = stringResource(R.string.today_strength_value, PERCENT)
  val half = stringResource(R.string.today_strength_value, PERCENT / 2)
  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(160.dp)
      .semantics { contentDescription = description },
  ) {
    val line = 2.5.dp.toPx()
    // Room above the top line for its label.
    val top = measurer.measure(full, labelStyle).size.height + line
    val bottom = size.height - line
    fun y(strength: Float) = bottom - (bottom - top) * strength.coerceIn(0f, 1f)
    listOf(0f, HALF, 1f).forEach { level ->
      drawLine(
        color = grid.copy(alpha = GRID_ALPHA),
        start = Offset(0f, y(level)),
        end = Offset(size.width, y(level)),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.dp.toPx(), DASH.dp.toPx())),
      )
    }
    drawLabel(measurer, full, labelStyle, Offset(0f, y(1f)))
    drawLabel(measurer, half, labelStyle, Offset(0f, y(HALF)))
    if (strengths.size < 2) return@Canvas
    val step = size.width / (strengths.size - 1)
    val path = Path().apply {
      strengths.forEachIndexed { index, strength ->
        if (index == 0) moveTo(0f, y(strength)) else lineTo(index * step, y(strength))
      }
    }
    val fill = Path().apply {
      addPath(path)
      lineTo(size.width, bottom)
      lineTo(0f, bottom)
      close()
    }
    drawPath(fill, color.copy(alpha = FILL_ALPHA))
    drawPath(path, color, style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(color, radius = line * 2, center = Offset(size.width - line, y(strengths.last())))
  }
}

// A label just above its grid line, on a background-free spot at the start.
private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, style: TextStyle, at: Offset) {
  val measured = measurer.measure(text, style)
  drawText(measured, topLeft = Offset(at.x, (at.y - measured.size.height).coerceAtLeast(0f)))
}

/**
 * The last 13 weeks, a column a week and a row a weekday, as on GitHub: done in the habit's
 * [color], missed in red, skipped and rest days faint, today outlined until it's done. The months
 * above, the weekdays to the side.
 */
@Composable
internal fun HabitCalendar(
  report: HabitReport,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val locale = LocalConfiguration.current.locales[0]
  val measurer = rememberTextMeasurer()
  val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val colors = CalendarColors(
    done = color,
    missed = (healthColor(HabitHealth.BEHIND) ?: MaterialTheme.colorScheme.error).copy(alpha = MISSED_ALPHA),
    neutral = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  val weeks = report.calendar.size / HabitSchedule.WEEK
  val dayNames = (0 until HabitSchedule.WEEK).map { LocalDate.ofEpochDay(report.calendarStart + it).dayOfWeek.getDisplayName(DateTextStyle.NARROW, locale) }
  val months = (0 until weeks).map { LocalDate.ofEpochDay(report.calendarStart + it * HabitSchedule.WEEK.toLong()) }
  val done = report.calendar.count { it == DayMark.DONE }
  val missed = report.calendar.count { it == DayMark.MISSED }
  val description = stringResource(R.string.habit_page_calendar_description, done, missed)
  val density = LocalDensity.current
  BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
    val dayLabels = dayNames.map { measurer.measure(it, labelStyle) }
    val labelWidth = with(density) { (dayLabels.maxOf { it.size.width }.toDp() + 6.dp) }
    val labelHeight = with(density) { measurer.measure("M", labelStyle).size.height.toDp() + 4.dp }
    val gap = 3.dp
    val cell = (maxWidth - labelWidth - gap * (weeks - 1)) / weeks
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(labelHeight + cell * HabitSchedule.WEEK + gap * (HabitSchedule.WEEK - 1))
        .semantics { contentDescription = description },
    ) {
      val left = labelWidth.toPx()
      val top = labelHeight.toPx()
      val side = cell.toPx()
      val space = gap.toPx()
      val corner = CornerRadius(side / 5)
      monthLabels(months).forEach { week ->
        val text = measurer.measure(months[week].month.getDisplayName(DateTextStyle.SHORT, locale), labelStyle)
        val x = (left + week * (side + space)).coerceAtMost(size.width - text.size.width)
        drawText(text, topLeft = Offset(x, 0f))
      }
      dayLabels.forEachIndexed { day, text ->
        drawText(text, topLeft = Offset(0f, top + day * (side + space) + (side - text.size.height) / 2))
      }
      report.calendar.forEachIndexed { index, mark ->
        val at = Offset(left + index / HabitSchedule.WEEK * (side + space), top + index % HabitSchedule.WEEK * (side + space))
        drawDay(mark, at, Size(side, side), corner, colors)
      }
    }
  }
}

private class CalendarColors(val done: Color, val missed: Color, val neutral: Color)

// The weeks a month starts in, the first week's too when the next month is far enough.
private fun monthLabels(weeks: List<LocalDate>): List<Int> {
  val starts = weeks.indices.filter { it > 0 && weeks[it].month != weeks[it - 1].month }
  val first = if ((starts.firstOrNull() ?: weeks.size) >= MONTH_LABEL_WEEKS) listOf(0) else emptyList()
  return first + starts
}

private fun DrawScope.drawDay(mark: DayMark, at: Offset, size: Size, corner: CornerRadius, colors: CalendarColors) {
  when (mark) {
    DayMark.DONE -> drawRoundRect(colors.done, at, size, corner)
    DayMark.MISSED -> drawRoundRect(colors.missed, at, size, corner)
    DayMark.SKIPPED -> {
      drawRoundRect(colors.neutral.copy(alpha = REST_ALPHA), at, size, corner)
      drawLine(
        color = colors.neutral.copy(alpha = SKIPPED_ALPHA * 2),
        start = Offset(at.x + size.width * SLASH_START, at.y + size.height * SLASH_END),
        end = Offset(at.x + size.width * SLASH_END, at.y + size.height * SLASH_START),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }
    DayMark.REST -> drawRoundRect(colors.neutral.copy(alpha = REST_ALPHA), at, size, corner)
    DayMark.LEFT -> {
      val stroke = 2.dp.toPx()
      drawRoundRect(
        colors.done,
        at + Offset(stroke / 2, stroke / 2),
        Size(size.width - stroke, size.height - stroke),
        corner,
        style = Stroke(stroke),
      )
    }
    DayMark.UNTRACKED -> drawRoundRect(colors.neutral.copy(alpha = UNTRACKED_ALPHA), at, size, corner)
    DayMark.FUTURE -> Unit
  }
}

/** The calendar's colors and what they mean. */
@Composable
internal fun calendarLegend(color: Color): List<Pair<Color, String>> {
  val neutral = MaterialTheme.colorScheme.onSurfaceVariant
  return listOf(
    color to stringResource(R.string.habit_page_legend_done),
    (healthColor(HabitHealth.BEHIND) ?: MaterialTheme.colorScheme.error).copy(alpha = MISSED_ALPHA) to stringResource(R.string.habit_page_legend_missed),
    neutral.copy(alpha = REST_ALPHA) to stringResource(R.string.habit_page_legend_rest),
  )
}

@Composable
internal fun LegendItem(color: Color, label: String) {
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Canvas(modifier = Modifier.size(10.dp)) { drawRoundRect(color, cornerRadius = CornerRadius(2.dp.toPx())) }
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
