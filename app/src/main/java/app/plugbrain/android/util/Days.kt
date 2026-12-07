package app.plugbrain.android.util

import app.plugbrain.android.habits.epochDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

/** When the day of [millis] started, for days that start at [dayStart]: today's app use counts from there. */
fun dayStartMillis(millis: Long, dayStart: LocalTime = LocalTime.MIDNIGHT, zone: ZoneId = ZoneId.systemDefault()): Long =
  LocalDate.ofEpochDay(epochDay(millis, zone, dayStart)).atTime(dayStart).atZone(zone).toInstant().toEpochMilli()

/** When the day after [millis]'s starts, for days that start at [dayStart]: what's counted per day starts over then. */
fun nextDayStartMillis(millis: Long, dayStart: LocalTime = LocalTime.MIDNIGHT, zone: ZoneId = ZoneId.systemDefault()): Long =
  LocalDate.ofEpochDay(epochDay(millis, zone, dayStart) + 1).atTime(dayStart).atZone(zone).toInstant().toEpochMilli()

/** Today, as an epoch day, with the day start in effect now. */
fun Clock.today(): Long = dayOf(now())

/** The day [millis] falls in, as an epoch day, with the day start in effect then. */
fun Clock.dayOf(millis: Long): Long = epochDay(millis, dayStart = dayStart(millis))

/** When the day of [millis] started. */
fun Clock.startOfDay(millis: Long): Long = dayStartMillis(millis, dayStart(millis))

/** When the day after [millis]'s starts. */
fun Clock.startOfNextDay(millis: Long): Long = nextDayStartMillis(millis, dayStart(millis))

/** When the epoch [day] started, with the day start in effect now. */
fun Clock.startOfEpochDay(day: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
  LocalDate.ofEpochDay(day).atTime(dayStart(now())).atZone(zone).toInstant().toEpochMilli()

/** The first day of the week where the user lives: weekly habits count their week from it. */
fun firstDayOfWeek(locale: Locale = Locale.getDefault()): DayOfWeek = WeekFields.of(locale).firstDayOfWeek
