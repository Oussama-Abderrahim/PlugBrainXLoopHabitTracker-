package app.plugbrain.android.habits

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * The daily time slot a habit belongs to, such as نافلة الضحى between sunrise and Dhuhr. It can
 * cross midnight, like قيام الليل from 23:00 to 05:00. [start] is in the slot, [end] isn't.
 */
data class TimeWindow(val start: LocalTime, val end: LocalTime) {
  init {
    require(start != end) { "A time window needs different start and end times, got $start twice" }
  }

  operator fun contains(time: LocalTime): Boolean =
    if (start < end) time >= start && time < end else time >= start || time < end

  /**
   * When this time of day ends on [day], in milliseconds: the end of the one that starts in that
   * day, for days that start at [dayStart]. One crossing midnight ends the next morning; one starting
   * before the day start, at 01:00 with days from 04:00, belongs to the night before.
   */
  fun endsOn(day: Long, dayStart: LocalTime = LocalTime.MIDNIGHT, zone: ZoneId = ZoneId.systemDefault()): Long {
    val opens = LocalDate.ofEpochDay(day).let { if (start < dayStart) it.plusDays(1) else it }
    val ends = if (end > start) opens else opens.plusDays(1)
    return ends.atTime(end).atZone(zone).toInstant().toEpochMilli()
  }
}
