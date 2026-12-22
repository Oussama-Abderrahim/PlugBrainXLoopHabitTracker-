package app.plugbrain.android.habits.season

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * When a habit is in season: all year for none, or one of Ramadan's. Days are the app's days, so a
 * night's habit belongs to the evening it starts on.
 */
enum class Season {
  /** Ramadan's days, from the 1st to the last: fasting, a juz a day. */
  RAMADAN_DAYS,

  /** Ramadan's nights: from the eve of the 1st to the eve of the last day, as tarawih is prayed. */
  RAMADAN_NIGHTS,

  /** The last ten nights, from the eve of the 21st to the eve of the last day: qiyam, Laylat al-Qadr. */
  LAST_TEN_NIGHTS,
}

/** One Ramadan: its [first] and [last] days, as epoch days. */
data class RamadanDates(val first: Long, val last: Long) {
  val length: Int get() = (last - first + 1).toInt()

  /** Ramadan's day number of [day], from 1, or null outside it. */
  fun dayOf(day: Long): Int? = (day - first + 1).toInt().takeIf { day in first..last }

  /** The days [season] covers in this Ramadan. */
  fun daysOf(season: Season): LongRange = when (season) {
    Season.RAMADAN_DAYS -> first..last
    Season.RAMADAN_NIGHTS -> first - 1 until last
    Season.LAST_TEN_NIGHTS -> first + LAST_TEN_FROM - 2 until last
  }

  /** Whether [day] is one of the last ten nights' evenings. */
  fun isLastTen(day: Long): Boolean = day in daysOf(Season.LAST_TEN_NIGHTS)

  private companion object {
    // The 21st night's eve is the 20th day.
    const val LAST_TEN_FROM = 21
  }
}

/**
 * Ramadan's dates from the Umm al-Qura calendar, which Java knows, moved by a [shift] of a day or
 * two where the month starts with the moon seen locally, a day later in Algeria some years.
 */
object Ramadan {
  const val MONTH = 9

  /** How far the start can be moved, either way. */
  const val MAX_SHIFT = 2

  /** The Ramadan of the Hijri [year], moved by [shift] days. */
  fun of(year: Int, shift: Int = 0): RamadanDates {
    val first = LocalDate.from(HijrahDate.of(year, MONTH, 1)).toEpochDay() + shift
    return RamadanDates(first, first + HijrahDate.of(year, MONTH, 1).lengthOfMonth() - 1)
  }

  /** The Ramadan [day] is in, or the next one after it, its nights' eve included. */
  fun around(day: Long, shift: Int = 0): RamadanDates {
    val year = HijrahDate.from(LocalDate.ofEpochDay(day - shift)).get(ChronoField.YEAR)
    val thisYear = of(year, shift)
    return if (day > thisYear.last) of(year + 1, shift) else thisYear
  }

  /** The Ramadan [day] is in, or null. */
  fun on(day: Long, shift: Int = 0): RamadanDates? = around(day, shift).takeIf { day in it.first..it.last }

  /** Whether [season] holds [day]. */
  fun isIn(season: Season, day: Long, shift: Int = 0): Boolean = day in around(day, shift).daysOf(season)
}
