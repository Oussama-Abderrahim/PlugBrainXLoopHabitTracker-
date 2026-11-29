package app.plugbrain.android.habits

import java.time.LocalTime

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
}
