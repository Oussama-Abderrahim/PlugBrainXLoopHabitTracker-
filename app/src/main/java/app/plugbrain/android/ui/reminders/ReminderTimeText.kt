package app.plugbrain.android.ui.reminders

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.LocalDate
import java.time.LocalTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle

// The sheet's sliders pick times in quarter hours after midnight, past midnight counted on from the evening.
internal const val QUARTERS_PER_HOUR = 4
private const val MINUTES_PER_QUARTER = 15
private const val HOURS_PER_DAY = 24
private const val QUARTERS_PER_DAY = HOURS_PER_DAY * QUARTERS_PER_HOUR

@Composable
internal fun timeFormat(): DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])

@Composable
internal fun timeText(time: LocalTime): String = time.format(timeFormat())

// The hour alone, "5 PM" or "17", short enough for the labels under a slider.
@Composable
internal fun hourFormat(): DateTimeFormatter {
  val locale = LocalConfiguration.current.locales[0]
  val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(null, FormatStyle.SHORT, IsoChronology.INSTANCE, locale)
  return DateTimeFormatter.ofPattern(if ('a' in pattern) "h a" else "H", locale)
}

@Composable
internal fun dateText(epochDay: Long): String =
  LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE d MMM", LocalConfiguration.current.locales[0]))

// The quarter hour of [time] on a slider over [quarters]; past midnight counts on from the evening.
internal fun quarterOf(time: LocalTime, quarters: List<Int>): Int {
  val quarter = time.hour * QUARTERS_PER_HOUR + time.minute / MINUTES_PER_QUARTER
  return (if (quarter < quarters.first()) quarter + QUARTERS_PER_DAY else quarter).coerceIn(quarters.first(), quarters.last())
}

internal fun timeOf(quarter: Int): LocalTime =
  LocalTime.of(quarter / QUARTERS_PER_HOUR % HOURS_PER_DAY, quarter % QUARTERS_PER_HOUR * MINUTES_PER_QUARTER)
