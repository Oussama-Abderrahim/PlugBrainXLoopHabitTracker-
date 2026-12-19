package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/** How one of a habit's days or periods went, for its streak and health. */
enum class Outcome {
  /** Done, or its week or month met. */
  KEPT,

  /** Due and not done, and over. */
  MISSED,

  /** Neither: a day off, skipped, met by other days, or not over yet. */
  NEUTRAL,
}

/**
 * One habit's check marks read against its schedule, from its first check mark: a habit isn't due
 * before it was tracked.
 */
class HabitHistory(
  tracker: Tracker,
  val habitId: String,
  private val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  private val entries: Map<Long, Int> = tracker.entries[habitId].orEmpty()

  val schedule: HabitSchedule = tracker.schedule(habitId) ?: HabitSchedule.EVERY_DAY

  /** The days a shield was bought for it in the shop, oldest first. */
  val boughtShields: List<Long> = tracker.shields[habitId].orEmpty().sorted()

  /** The first day with a check mark, or null for a habit never marked. */
  val start: Long? = entries.keys.minOrNull()

  /** Whether the habit counts in weeks or months rather than days. */
  val isPeriodic: Boolean = schedule.kind == HabitSchedule.Kind.WEEKLY || schedule.kind == HabitSchedule.Kind.MONTHLY

  fun value(day: Long): Int? = entries[day]

  fun isDone(day: Long): Boolean = entries[day] == Checkmark.YES_MANUAL

  /** Where the habit stands on [day]; nothing is due before its [start]. */
  fun state(day: Long): DueState {
    val first = start
    return if (first == null || day < first) DueState.OFF else schedule.on(day, entries::get, firstDayOfWeek).state
  }

  /** The last day it was done, skipped or ticked by Loop, up to [today]. */
  fun lastActive(today: Long): Long? = entries.filter { (day, value) -> day <= today && value != Checkmark.NO }.keys.maxOrNull()

  /**
   * How each day, or each week or month for a habit counted in them, went from its [start] to
   * [today], oldest first. Today, or the period still running, is neutral until it's kept: it isn't
   * over. So is a first period cut short by the start.
   */
  fun outcomes(today: Long): List<Outcome> = datedOutcomes(today).map { it.outcome }

  /** [outcomes], each with its day or period. */
  fun datedOutcomes(today: Long): List<DatedOutcome> {
    val first = start ?: return emptyList()
    return if (isPeriodic) periodOutcomes(first, today) else dayOutcomes(first, today)
  }

  private fun dayOutcomes(first: Long, today: Long): List<DatedOutcome> =
    (first..today).map { day ->
      val outcome = when (state(day)) {
        DueState.DONE -> Outcome.KEPT
        DueState.DUE -> if (day < today) Outcome.MISSED else Outcome.NEUTRAL
        DueState.MET, DueState.OFF -> Outcome.NEUTRAL
      }
      DatedOutcome(day..day, outcome)
    }

  private fun periodOutcomes(first: Long, today: Long): List<DatedOutcome> {
    val outcomes = mutableListOf<DatedOutcome>()
    var period = schedule.period(first, firstDayOfWeek)
    while (period.first <= today) {
      val kept = period.count(::isDone) >= schedule.timesPerPeriod
      val outcome = when {
        kept -> Outcome.KEPT
        today in period || first in period -> Outcome.NEUTRAL
        else -> Outcome.MISSED
      }
      outcomes += DatedOutcome(period, outcome)
      period = schedule.period(period.last + 1, firstDayOfWeek)
    }
    return outcomes
  }
}

/** How the day or period [days] went. */
data class DatedOutcome(
  val days: LongRange,
  val outcome: Outcome,
)
