package app.plugbrain.android.habits.misses

import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker

/**
 * Missed habits. A must with a time of day, due day by day, that isn't done when that time ends is
 * missed: it's marked not done, Loop's ✗, and costs its reward from the time bank, which can owe it.
 * Then:
 *
 * - **Ticked late**, it earns its reward again, so a late habit comes out even; the miss stays.
 * - **Done in time but ticked late**, once said so ([MissLedger] keeps it), the minutes come back.
 * - **Skipped**, it's excused, and the minutes come back.
 * - **Unticked or unskipped** later, it's missed again.
 *
 * A bonus habit, or one due a few times a week or month, is never missed this way. Only today and
 * yesterday are settled, and only times of day that ended since the last look: nothing before the
 * first look counts, nor a time of day moved to one already over.
 *
 * @param endOf when a time of day ends on a day, in milliseconds ([TimeWindow.endsOn]).
 */
class Misses(private val endOf: (TimeWindow, Long) -> Long) {
  /** Settles the musts whose time of day ended by [now], on [today] or yesterday, with the check marks in [tracker]. */
  fun settle(tracker: Tracker, ledger: MissLedger, today: Long, now: Long): Settlement {
    val since = ledger.checkedAt ?: return Settlement(MissLedger(checkedAt = now))
    val kept = ledger.days.filter { it.day >= today - 1 }
    val ended = endedBetween(tracker, today, since, now).filter { new -> kept.none { it.habitId == new.habitId && it.day == new.day } }
    val before = kept + ended
    val after = before.map { recheck(it, tracker.value(it.habitId, it.day)) }
    val changes = before.zip(after).mapIndexedNotNull { i, (was, timed) ->
      when {
        timed.isCharged && !was.isCharged -> MissChange.Missed(timed, isLater = i < kept.size)
        !timed.isCharged && was.isCharged -> MissChange.Excused(timed, isSkipped = tracker.value(timed.habitId, timed.day) == Checkmark.SKIP)
        else -> null
      }
    }
    val bankChange = changes.sumOf { if (it is MissChange.Missed) -it.day.minutes else it.day.minutes }
    val toMark = after.drop(kept.size).filter { it.isCharged && tracker.value(it.habitId, it.day) == null }
    return Settlement(MissLedger(now, after), bankChange, changes, toMark)
  }

  // The musts whose time of day ended after [since], up to [now], on today or yesterday.
  private fun endedBetween(tracker: Tracker, today: Long, since: Long, now: Long): List<TimedDay> =
    (today - 1..today).flatMap { day ->
      tracker.activeHabits.mapNotNull { habit ->
        windowOf(tracker, habit.id, day)?.let { endOf(it, day) }?.takeIf { it > since && it <= now }?.let {
          val minutes = tracker.setup(habit.id)?.rewardMinutes ?: 0
          TimedDay(habit.id, day, minutes, isCharged = false, inTime = Checkmark.isYes(tracker.value(habit.id, day)))
        }
      }
    }

  // Done in time stays so only while it's ticked; neither that nor skipped, it's charged.
  private fun recheck(timed: TimedDay, value: Int?): TimedDay {
    val inTime = timed.inTime && Checkmark.isYes(value)
    return timed.copy(isCharged = !inTime && value != Checkmark.SKIP, inTime = inTime)
  }

  /** The next time after [now] a must's time of day ends, to settle it then; null when none has one. */
  fun nextEnd(tracker: Tracker, today: Long, now: Long): Long? =
    (today - 1..today + 1).flatMap { day ->
      tracker.activeHabits.mapNotNull { habit -> windowOf(tracker, habit.id, day)?.let { endOf(it, day) } }
    }.filter { it > now }.minOrNull()

  companion object {
    /** [habitId]'s time of day when it's a must due on [day], day by day; null when it can't be missed that way. */
    fun windowOf(tracker: Tracker, habitId: String, day: Long): TimeWindow? {
      val habit = tracker.habit(habitId)?.takeUnless { it.isArchived || it.isNumerical }
      val setup = habit?.let { tracker.setup(it.id) }?.takeUnless { it.isBonus }
      val schedule = habit?.let { tracker.schedule(it.id) }
      return setup?.window?.takeIf { schedule != null && schedule.kind in DAY_BY_DAY && schedule.isDueOn(day) }
    }

    private val DAY_BY_DAY = setOf(HabitSchedule.Kind.DAILY, HabitSchedule.Kind.WEEKDAYS)
  }
}

/**
 * What a look at the misses changed: the [ledger] after it, the minutes to move in the time bank
 * ([bankChange], below zero for misses), what happened to each day, and the days missed with no
 * mark yet, to mark not done.
 */
data class Settlement(
  val ledger: MissLedger,
  val bankChange: Int = 0,
  val changes: List<MissChange> = emptyList(),
  val toMark: List<TimedDay> = emptyList(),
) {
  /** The musts missed as their time of day ended, to tell. */
  val missed: List<TimedDay> get() = changes.filterIsInstance<MissChange.Missed>().filterNot { it.isLater }.map { it.day }
}

/** A day's minutes moving: missed, or given back. */
sealed interface MissChange {
  val day: TimedDay

  /** Missed: as its time ended, or [isLater], once done or skipped then not. */
  data class Missed(override val day: TimedDay, val isLater: Boolean) : MissChange

  /** Its minutes given back: done in time, or [isSkipped]. */
  data class Excused(override val day: TimedDay, val isSkipped: Boolean) : MissChange
}
