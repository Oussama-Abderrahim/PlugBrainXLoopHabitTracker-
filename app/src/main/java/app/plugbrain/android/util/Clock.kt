package app.plugbrain.android.util

import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.habits.epochDay
import java.time.LocalTime

/**
 * The current time in milliseconds, and when the day starts. Tests pass a fixed time instead of
 * waiting for minutes to pass, and get days that start at midnight.
 */
fun interface Clock {
  fun now(): Long

  /** The time of day the day [millis] falls in started at: limits, the time bank and today's habits start over then. */
  fun dayStart(millis: Long): LocalTime = LocalTime.MIDNIGHT

  companion object {
    val System: Clock get() = SystemClock
  }
}

/** The device's clock, with the day start the user chose, which the app keeps up to date from its settings. */
object SystemClock : Clock {
  @Volatile
  var dayStarts: DayLocked<LocalTime> = DayLocked(LocalTime.MIDNIGHT)

  override fun now(): Long = java.lang.System.currentTimeMillis()

  override fun dayStart(millis: Long): LocalTime = dayStartAt(dayStarts, millis)
}

/**
 * The day start in effect at [millis]. A new one applies from the day it was set for, that day
 * counted with the new start: moving it from 00:00 to 04:00 lets the old day end at midnight, and the
 * next one, started then, go on until 04:00 the day after.
 */
fun dayStartAt(dayStarts: DayLocked<LocalTime>, millis: Long): LocalTime {
  val next = dayStarts.next ?: return dayStarts.current
  return if (epochDay(millis, dayStart = next) >= dayStarts.nextFromDay) next else dayStarts.current
}
