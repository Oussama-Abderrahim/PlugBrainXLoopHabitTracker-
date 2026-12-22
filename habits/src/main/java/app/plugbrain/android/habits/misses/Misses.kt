package app.plugbrain.android.habits.misses

import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/**
 * Missed habits. Every must left undone costs its reward from the time bank, which can owe it:
 *
 * - A must due day by day, with a time of day, is missed as that time ends; one without, as its
 *   day ends. It's marked not done then, Loop's ✗.
 * - A must due a few times a week or month is missed as its week or month ends, its reward once for
 *   each time it's short. A day skipped in it counts as a time done.
 *
 * Then:
 *
 * - **Ticked later**, it's taken as done in time and only ticked late: the minutes come back, and
 *   the tick earns its reward as any other.
 * - **Skipped**, it's excused, and the minutes come back.
 * - **Unticked or unskipped** later, it's missed again.
 *
 * A bonus habit is never missed, nor one with another of Loop's frequencies (every other day, 3 in
 * 10): its days roll on, with no end to settle. Only today and yesterday are settled, and only the
 * ends since the last look: nothing before the first look counts, nor a time of day moved to one
 * already over.
 *
 * @param endOf when a time of day ends on a day, in milliseconds ([TimeWindow.endsOn]).
 * @param dayEnd when a day ends, in milliseconds: when the next one starts.
 * @param firstDayOfWeek the day weeks start on, for the habits due a few times a week.
 */
class Misses(
  private val endOf: (TimeWindow, Long) -> Long,
  private val dayEnd: (Long) -> Long,
  private val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  /** Settles the musts that ended by [now], on [today] or yesterday, with the check marks in [tracker]. */
  fun settle(tracker: Tracker, ledger: MissLedger, today: Long, now: Long): Settlement {
    val since = ledger.checkedAt ?: return Settlement(MissLedger(checkedAt = now))
    val kept = ledger.days.filter { it.day >= today - 1 }
    val ended = endedBetween(tracker, today, since, now).filter { new -> kept.none { it.habitId == new.habitId && it.day == new.day } }
    val before = kept + ended
    val after = before.map { recheck(tracker, it) }
    val changes = before.zip(after).mapIndexedNotNull { i, (was, now) ->
      val more = now.cost - was.cost
      when {
        more > 0 -> MissChange.Missed(now, more, isLater = i < kept.size)
        more < 0 -> MissChange.Excused(now, -more, isSkipped = hasSkip(tracker, now))
        else -> null
      }
    }
    val bankChange = changes.sumOf { if (it is MissChange.Missed) -it.minutes else it.minutes }
    val toMark = after.drop(kept.size).filter { !it.isPeriod && it.isCharged && tracker.value(it.habitId, it.day) == null }
    return Settlement(MissLedger(now, after), bankChange, changes, toMark)
  }

  // The musts that ended after [since], up to [now], on today or yesterday.
  private fun endedBetween(tracker: Tracker, today: Long, since: Long, now: Long): List<TimedDay> =
    (today - 1..today).flatMap { day ->
      tracker.activeHabits.mapNotNull { habit ->
        endOn(tracker, habit.id, day)?.takeIf { it > since && it <= now }?.let {
          val minutes = tracker.setup(habit.id)?.rewardMinutes ?: 0
          val isPeriod = settlesOf(tracker, habit.id, day, firstDayOfWeek) == Settles.AT_PERIOD_END
          TimedDay(habit.id, day, minutes, isCharged = false, inTime = false, short = 0, isPeriod = isPeriod)
        }
      }
    }

  // A day: ticked, whenever, it was done in time; neither that nor skipped, it's charged. A week or
  // month: charged for each time short, the days skipped counted as done.
  private fun recheck(tracker: Tracker, timed: TimedDay): TimedDay {
    if (!timed.isPeriod) {
      val value = tracker.value(timed.habitId, timed.day)
      val inTime = Checkmark.isYes(value)
      return timed.copy(isCharged = !inTime && value != Checkmark.SKIP, inTime = inTime, short = 1)
    }
    val schedule = tracker.schedule(timed.habitId) ?: HabitSchedule.EVERY_DAY
    val values = schedule.period(timed.day, firstDayOfWeek).map { tracker.value(timed.habitId, it) }
    val done = values.count { it == Checkmark.YES_MANUAL }
    val short = (schedule.timesPerPeriod - done - values.count { it == Checkmark.SKIP }).coerceAtLeast(0)
    return timed.copy(isCharged = short > 0, inTime = done >= schedule.timesPerPeriod, short = short)
  }

  private fun hasSkip(tracker: Tracker, timed: TimedDay): Boolean {
    val days = if (timed.isPeriod) (tracker.schedule(timed.habitId) ?: HabitSchedule.EVERY_DAY).period(timed.day, firstDayOfWeek) else timed.day..timed.day
    return days.any { tracker.value(timed.habitId, it) == Checkmark.SKIP }
  }

  // When missing [habitId] on [day] is settled, null when it can't be missed then.
  private fun endOn(tracker: Tracker, habitId: String, day: Long): Long? = when (settlesOf(tracker, habitId, day, firstDayOfWeek)) {
    Settles.AT_TIME_END -> tracker.setup(habitId)?.window?.let { endOf(it, day) }
    Settles.AT_DAY_END, Settles.AT_PERIOD_END -> dayEnd(day)
    null -> null
  }

  /** The next time after [now] a must ends, to settle it then; null when none can be missed. */
  fun nextEnd(tracker: Tracker, today: Long, now: Long): Long? =
    (today - 1..today + 1).flatMap { day -> tracker.activeHabits.mapNotNull { endOn(tracker, it.id, day) } }.filter { it > now }.minOrNull()

  /** When a must missed on a day is settled. */
  enum class Settles {
    /** As its time of day ends. */
    AT_TIME_END,

    /** As its day ends. */
    AT_DAY_END,

    /** As its week or month ends, that day being its last. */
    AT_PERIOD_END,
  }

  companion object {
    /** [habitId]'s time of day when it's a must due on [day], day by day; null when it isn't missed as one ends. */
    fun windowOf(tracker: Tracker, habitId: String, day: Long): TimeWindow? =
      tracker.setup(habitId)?.window?.takeIf { settlesOf(tracker, habitId, day) == Settles.AT_TIME_END }

    /**
     * When missing [habitId] on [day] is settled: a must due that day, day by day, as its time of day
     * or the day ends; one due a few times a week or month, as its period ends, if [day] is its last.
     * Null when it can't be missed that day.
     */
    fun settlesOf(tracker: Tracker, habitId: String, day: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): Settles? {
      val schedule = scheduleOfMust(tracker, habitId)
      return when (schedule?.kind) {
        HabitSchedule.Kind.DAILY, HabitSchedule.Kind.WEEKDAYS ->
          if (!schedule.isDueOn(day)) null else if (tracker.setup(habitId)?.window != null) Settles.AT_TIME_END else Settles.AT_DAY_END
        HabitSchedule.Kind.WEEKLY, HabitSchedule.Kind.MONTHLY -> Settles.AT_PERIOD_END.takeIf { schedule.period(day, firstDayOfWeek).last == day }
        HabitSchedule.Kind.OTHER, null -> null
      }
    }

    /**
     * What missing [habitId] on [day] costs, for the reminders: its reward for a must due day by day
     * that day, or one due a few times a week or month, whose period can't be made up once it's
     * urgent; 0 for one that costs nothing.
     */
    fun stakeOf(tracker: Tracker, habitId: String, day: Long): Int {
      val kind = scheduleOfMust(tracker, habitId)?.takeIf { it.isDueOn(day) }?.kind
      return if (kind == null || kind == HabitSchedule.Kind.OTHER) 0 else tracker.setup(habitId)?.rewardMinutes ?: 0
    }

    // The schedule of [habitId] when it's a must that can be missed: no bonus, no Loop numbers.
    private fun scheduleOfMust(tracker: Tracker, habitId: String): HabitSchedule? {
      val habit = tracker.habit(habitId)?.takeUnless { it.isArchived || it.isNumerical }
      return habit?.takeUnless { tracker.setup(it.id)?.isBonus == true }?.let { tracker.schedule(it.id) }
    }
  }
}

/**
 * What a look at the misses changed: the [ledger] after it, the minutes to move in the time bank
 * ([bankChange], below zero for misses), what happened to each must, and the days missed with no
 * mark yet, to mark not done.
 */
data class Settlement(
  val ledger: MissLedger,
  val bankChange: Int = 0,
  val changes: List<MissChange> = emptyList(),
  val toMark: List<TimedDay> = emptyList(),
) {
  /** The musts missed as they ended, to tell. */
  val missed: List<TimedDay> get() = changes.filterIsInstance<MissChange.Missed>().filterNot { it.isLater }.map { it.day }
}

/** A must's [minutes] moving: missed, or given back. */
sealed interface MissChange {
  val day: TimedDay
  val minutes: Int

  /** Missed: as it ended, or [isLater], once done or skipped then not. */
  data class Missed(override val day: TimedDay, override val minutes: Int, val isLater: Boolean) : MissChange

  /** Its minutes given back: done in time, or [isSkipped]. */
  data class Excused(override val day: TimedDay, override val minutes: Int, val isSkipped: Boolean) : MissChange
}
