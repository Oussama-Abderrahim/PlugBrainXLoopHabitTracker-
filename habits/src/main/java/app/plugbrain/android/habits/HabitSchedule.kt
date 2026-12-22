package app.plugbrain.android.habits

import app.plugbrain.android.habits.season.Ramadan
import app.plugbrain.android.habits.season.Season
import app.plugbrain.android.habits.tracker.Checkmark
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * When a habit is due: [times] in [perDays] days, as Loop keeps a habit's frequency, or on set
 * [weekdays].
 *
 * - Every day: 1 in 1.
 * - On set days ("Mon, Wed, Fri"): each of [weekdays]. Loop has no such schedule, so the habit's
 *   frequency there is the number of days in 7, which its score uses.
 * - A few times a week: n in 7, counted in the calendar week.
 * - A few times a month: n in 30, counted in the calendar month.
 * - Any other frequency from Loop (every other day, 3 in 10): counted over the last [perDays] days.
 *
 * A seasonal habit, of Ramadan's nights say, is due only in its [season], with Ramadan moved by
 * [seasonShift] days.
 */
data class HabitSchedule(
  val times: Int = 1,
  val perDays: Int = 1,
  val weekdays: Set<DayOfWeek> = emptySet(),
  val season: Season? = null,
  val seasonShift: Int = 0,
) {
  enum class Kind { DAILY, WEEKDAYS, WEEKLY, MONTHLY, OTHER }

  val kind: Kind
    get() = when {
      weekdays.isNotEmpty() -> Kind.WEEKDAYS
      times >= perDays -> Kind.DAILY
      perDays == WEEK -> Kind.WEEKLY
      perDays == MONTH -> Kind.MONTHLY
      else -> Kind.OTHER
    }

  /** Done on the days it's due, a habit due on days needs once a day; else [times] in its period. */
  val timesPerPeriod: Int get() = if (kind == Kind.DAILY || kind == Kind.WEEKDAYS) 1 else times

  /** Whether [day] is one of the habit's days. Only a habit on set days, or in a season, has days off. */
  fun isDueOn(day: Long): Boolean =
    (weekdays.isEmpty() || LocalDate.ofEpochDay(day).dayOfWeek in weekdays) && (season == null || Ramadan.isIn(season, day, seasonShift))

  /**
   * The days [day] is counted with: the day itself for a habit due on days, else its calendar week
   * (from [firstDayOfWeek]) or month, or the last [perDays] days for any other frequency.
   */
  fun period(day: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): LongRange {
    val date = LocalDate.ofEpochDay(day)
    return when (kind) {
      Kind.DAILY, Kind.WEEKDAYS -> day..day
      Kind.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).toEpochDay().let { it until it + WEEK }
      Kind.MONTHLY -> date.withDayOfMonth(1).toEpochDay()..date.with(TemporalAdjusters.lastDayOfMonth()).toEpochDay()
      Kind.OTHER -> day - perDays + 1..day
    }
  }

  /**
   * Where the habit stands on [day], from its check marks [valueOf]. Only the days ticked by hand
   * count towards a period: Loop's automatic ticks only say the period was met.
   */
  fun on(day: Long, valueOf: (Long) -> Int?, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): Due {
    val period = period(day, firstDayOfWeek)
    val done = period.count { valueOf(it) == Checkmark.YES_MANUAL }
    val value = valueOf(day)
    val state = when {
      Checkmark.isYes(value) -> DueState.DONE
      value == Checkmark.SKIP || !isDueOn(day) -> DueState.OFF
      done >= timesPerPeriod -> DueState.MET
      else -> DueState.DUE
    }
    // A rolling period has no end: missing today is what matters.
    val daysLeft = if (kind == Kind.OTHER) 1 else (period.last - day + 1).toInt()
    return Due(state, done = done, times = timesPerPeriod, daysLeft = daysLeft)
  }

  companion object {
    const val WEEK = 7
    const val MONTH = 30

    val EVERY_DAY = HabitSchedule()

    /** The schedule of a habit Loop keeps as [numerator] in [denominator] days, on [weekdays] if set here, in its [season]. */
    fun of(numerator: Int, denominator: Int, weekdays: Set<DayOfWeek> = emptySet(), season: Season? = null, seasonShift: Int = 0): HabitSchedule =
      HabitSchedule(times = numerator.coerceAtLeast(1), perDays = denominator.coerceAtLeast(1), weekdays = weekdays, season = season, seasonShift = seasonShift)
  }
}

/** Where a habit stands on a day. */
enum class DueState {
  /** Ticked that day. */
  DONE,

  /** Still to do that day. */
  DUE,

  /** Not ticked, but its week or month already has all it needs. */
  MET,

  /** Not one of its days, or skipped. */
  OFF,
}

/**
 * A habit on a day: its [state], and its period so far: [done] days ticked of the [times] it needs,
 * with [daysLeft] days left to do them, that day included.
 */
data class Due(
  val state: DueState,
  val done: Int = 0,
  val times: Int = 1,
  val daysLeft: Int = 1,
) {
  val left: Int get() = (times - done).coerceAtLeast(0)

  /** Still due, and every day left is needed: missing this one misses the period. */
  val isUrgent: Boolean get() = state == DueState.DUE && left >= daysLeft
}
