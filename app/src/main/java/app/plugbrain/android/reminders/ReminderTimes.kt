package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.habits.TimeWindow
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** A reminder before a time of day ends: when it's due, [at], and when the time of day [ends]. */
data class Ending(
  val at: Long,
  val ends: Long,
)

/**
 * When each reminder is due, in days that start at [dayStart]. A time earlier than the day start
 * falls in the night after: with days starting at 04:00, 01:00 is the end of the day, not its start.
 */
class ReminderTimes(
  private val settings: ReminderSettings,
  private val dayStart: LocalTime,
  private val zone: ZoneId = ZoneId.systemDefault(),
) {
  private val quiet: TimeWindow? = settings.quietFrom.takeIf { it != settings.quietUntil }?.let { TimeWindow(it, settings.quietUntil) }

  fun startOf(day: Long): Long = at(day, dayStart)

  /** The check-in's time on [day], or null when it's off. */
  fun checkIn(day: Long): Long? = settings.checkIn?.let { at(day, it) }

  /** The morning alert's time on [day]: when the day starts, or when quiet hours end if it starts in them. */
  fun slipping(day: Long): Long = if (quiet != null && dayStart in quiet) at(day, settings.quietUntil) else startOf(day)

  /**
   * The reminders due on [day] before [window] ends: [WINDOW_LEAD] before its end, or at its start
   * for a shorter one. A window crossing midnight ends the day after it starts.
   */
  fun endings(window: TimeWindow, day: Long): List<Ending> {
    val from = startOf(day)
    val until = startOf(day + 1)
    val date = LocalDate.ofEpochDay(day)
    return (-1L..1L).map { date.plusDays(it) }.map { start ->
      val opens = millis(start.atTime(window.start).atZone(zone).toInstant())
      val endDate = if (window.end > window.start) start else start.plusDays(1)
      val ends = millis(endDate.atTime(window.end).atZone(zone).toInstant())
      Ending(at = maxOf(opens, ends - WINDOW_LEAD.toMillis()), ends = ends)
    }.filter { it.at in from until until }
  }

  /** Whether [millis] is in the quiet hours, when no reminder but the check-in comes. */
  fun isQuiet(millis: Long): Boolean = quiet?.contains(Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()) == true

  private fun at(day: Long, time: LocalTime): Long {
    val date = LocalDate.ofEpochDay(day).let { if (time < dayStart) it.plusDays(1) else it }
    return millis(date.atTime(time).atZone(zone).toInstant())
  }

  private fun millis(instant: Instant): Long = instant.toEpochMilli()

  companion object {
    /** How long before a time of day ends its reminder comes. */
    val WINDOW_LEAD: Duration = Duration.ofMinutes(30)
  }
}
