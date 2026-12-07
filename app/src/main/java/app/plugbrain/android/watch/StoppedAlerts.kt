package app.plugbrain.android.watch

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Why no gate can open: the blocking service is [OFF] in Accessibility, or on but [NOT_RUNNING]. */
enum class Stopped(val code: String) {
  OFF("off"),
  NOT_RUNNING("not_running"),
}

/**
 * When to say that blocking stopped: once in the morning and once in the afternoon at most, never
 * in the quiet hours, and when to look on its own, at [MORNING] and at [AFTERNOON].
 */
class StoppedAlerts(private val zone: ZoneId = ZoneId.systemDefault()) {
  /** The half day [millis] falls in: a number that goes up by one each morning and each afternoon. */
  fun halfDayOf(millis: Long): Long {
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    return time.toLocalDate().toEpochDay() * 2 + if (time.toLocalTime() < LocalTime.NOON) 0 else 1
  }

  /** Whether to tell at [now], when the last notice was in the half day [toldIn]; not when [isQuiet]. */
  fun shouldTell(now: Long, toldIn: Long?, isQuiet: Boolean): Boolean = !isQuiet && toldIn != halfDayOf(now)

  /** The next look of its own after [now]: the next [MORNING] or [AFTERNOON]. */
  fun nextLook(now: Long): Long {
    val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return listOf(date, date.plusDays(1))
      .flatMap { day -> listOf(MORNING, AFTERNOON).map { day.atTime(it).atZone(zone).toInstant().toEpochMilli() } }
      .first { it > now }
  }

  companion object {
    val MORNING: LocalTime = LocalTime.of(9, 0)
    val AFTERNOON: LocalTime = LocalTime.of(15, 0)

    /** How long to wait for Android to bring the service back by itself, after it let go or the phone started. */
    val SETTLE: Duration = Duration.ofMinutes(2)
  }
}
