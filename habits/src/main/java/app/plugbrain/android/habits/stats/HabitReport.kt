package app.plugbrain.android.habits.stats

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.scores
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** How one day of a habit's calendar went. */
enum class DayMark {
  /** Done. */
  DONE,

  /** Due, not done, and over: for a habit counted in weeks or months, its week or month too. */
  MISSED,

  /** Skipped, as in Loop: neither done nor missed. */
  SKIPPED,

  /** Not due: a day off, or its week or month already met. Or not met yet, but not over. */
  REST,

  /** Today, due and not done yet. */
  LEFT,

  /** After today. */
  FUTURE,

  /** Before the habit's first check mark. */
  UNTRACKED,
}

/** How a weekday went over the weeks looked at: the days due on it that were [kept] and [missed]. */
data class WeekdayRecord(
  val day: DayOfWeek,
  val kept: Int,
  val missed: Int,
) {
  val due: Int get() = kept + missed

  /** The share kept, from 0 to 1, or null when it was never due. */
  val keptRate: Float? get() = due.takeIf { it > 0 }?.let { kept.toFloat() / it }
}

/**
 * One habit, for its page, on a day:
 *
 * @param strengths its strength (Loop's score) on each of the last [DAYS] days, today last.
 * @param calendar the last [WEEKS] whole weeks from [calendarStart], a first day of the week, the
 *   days after today included.
 * @param weekdays how each weekday went over the same weeks, today left out, in the week's order.
 * @param timesDone the days it was done, all its history; [doneLastMonth] the last 30 days.
 * @param minutesEarned what its ticks put in the time bank, from the journal, ticks taken back
 *   taken off.
 * @param since its first check mark, or null for a habit never marked.
 * @param minutesLost what missing it at the end of its time of day took from the time bank, from
 *   the journal, misses given back taken off.
 */
data class HabitReport(
  val habitId: String,
  val name: String,
  val color: String,
  val schedule: HabitSchedule,
  val isBonus: Boolean,
  val health: HabitHealth,
  val streak: Streak,
  val strengths: List<Float>,
  val calendarStart: Long,
  val calendar: List<DayMark>,
  val weekdays: List<WeekdayRecord>,
  val timesDone: Int,
  val doneLastMonth: Int,
  val minutesEarned: Long,
  val since: Long?,
  val minutesLost: Long = 0,
) {
  val strength: Float get() = strengths.lastOrNull() ?: 0f

  /**
   * The weekday it slips on, when one stands out: kept at least [SLIP_MARGIN] less often than the
   * habit overall, with [MIN_SLIPS] misses or more. Null when no day does.
   */
  val slipsOn: DayOfWeek?
    get() {
      val due = weekdays.sumOf { it.due }
      val overall = if (due > 0) weekdays.sumOf { it.kept }.toFloat() / due else return null
      val worst = weekdays.filter { it.due >= MIN_WEEKDAY_DUE }.minByOrNull { it.keptRate ?: 1f }
      return worst?.takeIf { it.missed >= MIN_SLIPS && (it.keptRate ?: 1f) <= overall - SLIP_MARGIN }?.day
    }

  companion object {
    const val WEEKS = 13
    const val DAYS = WEEKS * HabitSchedule.WEEK
    const val MONTH_DAYS = 30
    const val SLIP_MARGIN = 0.15f
    const val MIN_SLIPS = 2
    private const val MIN_WEEKDAY_DUE = 3

    /** [habitId]'s report on [today], or null for a habit the tracker doesn't have. */
    fun of(
      tracker: Tracker,
      habitId: String,
      today: Long,
      journal: List<JournalEntry> = emptyList(),
      firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): HabitReport? {
      val habit = tracker.habit(habitId) ?: return null
      val history = HabitHistory(tracker, habitId, firstDayOfWeek)
      val calendarStart = LocalDate.ofEpochDay(today - DAYS + HabitSchedule.WEEK)
        .with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        .toEpochDay()
      val calendar = (calendarStart until calendarStart + DAYS).map { markOf(history, it, today, firstDayOfWeek) }
      return HabitReport(
        habitId = habitId,
        name = habit.name.trim(),
        color = habit.color,
        schedule = history.schedule,
        isBonus = tracker.setup(habitId)?.isBonus == true,
        health = HabitHealth.of(tracker, history, today),
        streak = Streak.of(history, today),
        strengths = tracker.scores(habitId, today - DAYS + 1..today).map { it.toFloat() },
        calendarStart = calendarStart,
        calendar = calendar,
        weekdays = weekdaysOf(calendarStart, calendar, today, firstDayOfWeek),
        timesDone = tracker.entries[habitId].orEmpty().count { it.value == Checkmark.YES_MANUAL },
        doneLastMonth = (today - MONTH_DAYS + 1..today).count(history::isDone),
        minutesEarned = journal.filter { it.habit == habitId }.sumOf(::minutesOf),
        since = history.start,
        minutesLost = journal.filter { it.habit == habitId }.sumOf(::lostOf),
      )
    }

    private fun markOf(history: HabitHistory, day: Long, today: Long, firstDayOfWeek: DayOfWeek): DayMark {
      val start = history.start
      return when {
        day > today -> DayMark.FUTURE
        history.isDone(day) -> DayMark.DONE
        history.value(day) == Checkmark.SKIP -> DayMark.SKIPPED
        start == null || day < start -> DayMark.UNTRACKED
        history.state(day) != DueState.DUE -> DayMark.REST
        day == today -> DayMark.LEFT
        // A week or month still running can still be met.
        history.isPeriodic && history.schedule.period(day, firstDayOfWeek).last >= today -> DayMark.REST
        else -> DayMark.MISSED
      }
    }

    // Today isn't over, so only the days before it count.
    private fun weekdaysOf(start: Long, calendar: List<DayMark>, today: Long, firstDayOfWeek: DayOfWeek): List<WeekdayRecord> {
      val marks = calendar.withIndex().filter { (index, _) -> start + index < today }.groupBy({ (index, _) -> dayOfWeek(start + index) }, { it.value })
      return List(HabitSchedule.WEEK) { firstDayOfWeek.plus(it.toLong()) }.map { day ->
        val days = marks[day].orEmpty()
        WeekdayRecord(day, kept = days.count { it == DayMark.DONE }, missed = days.count { it == DayMark.MISSED })
      }
    }

    private fun dayOfWeek(day: Long): DayOfWeek = LocalDate.ofEpochDay(day).dayOfWeek

    private fun minutesOf(entry: JournalEntry): Long = when (entry.event) {
      JournalEvent.TICK.code -> entry.value ?: 0
      JournalEvent.UNTICK.code -> -(entry.value ?: 0)
      else -> 0
    }

    private fun lostOf(entry: JournalEntry): Long = when (entry.event) {
      JournalEvent.HABIT_MISSED.code -> entry.value ?: 0
      JournalEvent.MISS_EXCUSED.code -> -(entry.value ?: 0)
      else -> 0
    }
  }
}
