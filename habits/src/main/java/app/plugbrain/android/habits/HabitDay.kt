package app.plugbrain.android.habits

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * The day [millis] falls on in [zone], as an epoch day, for a day that starts at [dayStart]: with
 * 04:00, 01:30 still belongs to the day before. Habit progress starts over when it changes.
 */
fun epochDay(millis: Long, zone: ZoneId = ZoneId.systemDefault(), dayStart: LocalTime = LocalTime.MIDNIGHT): Long =
  Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime().minusSeconds(dayStart.toSecondOfDay().toLong()).toLocalDate().toEpochDay()

/** The time of day [millis] falls on in [zone], to tell which habit time slots are open. */
fun timeOfDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime =
  Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
