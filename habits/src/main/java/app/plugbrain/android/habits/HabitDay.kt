package app.plugbrain.android.habits

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** The day [millis] falls on in [zone], as an epoch day. Habit progress starts over when it changes. */
fun epochDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
  Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

/** The time of day [millis] falls on in [zone], to tell which habit time slots are open. */
fun timeOfDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime =
  Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()
