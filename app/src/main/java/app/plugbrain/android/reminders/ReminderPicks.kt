package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.model.ReminderAlert
import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.misses.Misses
import app.plugbrain.android.habits.misses.TimedDay
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/**
 * What each reminder says, from the habits: only musts, never bonus habits, and none muted (a habit
 * for a week from a reminder, or a whole tag in the settings).
 *
 * A must is **left today** when it's due and not done, nor missed: every day due for a daily habit,
 * and only when its week or month needs every day left for one counted in them.
 */
class ReminderPicks(
  private val settings: ReminderSettings,
  private val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  /** The check-in on [today], or null when nothing is left. */
  fun checkIn(tracker: Tracker, today: Long, log: ReminderLog): Reminder.CheckIn? {
    val left = tracker.activeHabits.filter { isLeft(tracker, it, today, log) }.map { HabitHistory(tracker, it.id, firstDayOfWeek) }
    if (left.isEmpty()) return null
    val ranked = left.sortedBy { rank(HabitHealth.of(tracker, it, today)) }
    val streak = left.filterNot { it.isPeriodic }
      .map { it to Streak.of(it, today).current }
      .filter { (_, days) -> days >= STREAK_AT_STAKE }
      .maxByOrNull { (_, days) -> days }
    return Reminder.CheckIn(
      left = ranked.map { habitOf(tracker, it.habitId) },
      streak = streak?.let { (history, days) -> StreakAtStake(habitOf(tracker, history.habitId), days) },
      stakeMinutes = left.sumOf { Misses.stakeOf(tracker, it.habitId, today) },
    )
  }

  /**
   * The reminder that [habitId]'s time of day ends in [minutesLeft], with what missing it costs, or
   * null when it's not left today.
   */
  fun windowEnding(tracker: Tracker, habitId: String, today: Long, log: ReminderLog, minutesLeft: Int): Reminder.WindowEnding? =
    tracker.habit(habitId)?.takeIf { isLeft(tracker, it, today, log) }?.let { habit ->
      val stake = Misses.windowOf(tracker, habit.id, today)?.let { tracker.setup(habit.id)?.rewardMinutes } ?: 0
      Reminder.WindowEnding(habitOf(tracker, habit.id), minutesLeft, stake)
    }

  /** The notice that a must was [missed], with what it cost. */
  fun missed(tracker: Tracker, missed: TimedDay): Reminder.Missed {
    val ended = when {
      missed.isPeriod -> Misses.Settles.AT_PERIOD_END
      Misses.windowOf(tracker, missed.habitId, missed.day) != null -> Misses.Settles.AT_TIME_END
      else -> Misses.Settles.AT_DAY_END
    }
    return Reminder.Missed(habitOf(tracker, missed.habitId), missed.cost, missed.day, ended)
  }

  /**
   * The worst must due today that's slipping or falling behind, the first in the list of the worst.
   * A habit comes up once a week at most, sooner only once it gets worse.
   */
  fun slipping(tracker: Tracker, today: Long, log: ReminderLog): Reminder.Slipping? =
    tracker.activeHabits.asSequence()
      .filter { isDue(tracker, it, today, log) }
      .map { it to HabitHealth.of(tracker, HabitHistory(tracker, it.id, firstDayOfWeek), today) }
      .filter { (habit, health) -> health in ALERTING && !wasAlerted(log.alerts[habit.id], health, today) }
      .minByOrNull { (_, health) -> rank(health) }
      ?.let { (habit, health) -> Reminder.Slipping(habitOf(tracker, habit.id), health) }

  /** Whether a reminder about [habitId] still stands: it's a must due today, not done nor missed, nor muted. */
  fun isDue(tracker: Tracker, habitId: String, today: Long, log: ReminderLog): Boolean =
    tracker.habit(habitId)?.let { isDue(tracker, it, today, log) } == true

  private fun isLeft(tracker: Tracker, habit: LoopHabit, today: Long, log: ReminderLog): Boolean {
    val due = tracker.due(habit.id, today, firstDayOfWeek)
    return isDue(tracker, habit, today, log) && (tracker.schedule(habit.id)?.kind in DAY_BY_DAY || due?.isUrgent == true)
  }

  // Muted, or marked not done, by hand or as its time of day ended (missed: no reminder can help), it's not.
  private fun isDue(tracker: Tracker, habit: LoopHabit, today: Long, log: ReminderLog): Boolean =
    !habit.isNumerical &&
      !habit.isArchived &&
      tracker.setup(habit.id)?.isBonus != true &&
      !log.isMuted(habit.id, today) &&
      habit.category.trim() !in settings.mutedTags &&
      tracker.value(habit.id, today) != Checkmark.NO &&
      tracker.due(habit.id, today, firstDayOfWeek)?.state == DueState.DUE

  private fun habitOf(tracker: Tracker, habitId: String): ReminderHabit = ReminderHabit(habitId, tracker.habit(habitId)?.name?.trim().orEmpty())

  // Alerted about lately, and doing no worse since.
  private fun wasAlerted(alert: ReminderAlert?, health: HabitHealth, today: Long): Boolean {
    val was = alert?.takeIf { today - it.day < ALERT_AGAIN_DAYS }?.let { saved -> HabitHealth.entries.firstOrNull { it.name == saved.health } }
    return was != null && rank(was) <= rank(health)
  }

  private fun rank(health: HabitHealth): Int = when (health) {
    HabitHealth.BEHIND -> 0
    HabitHealth.SLIPPING -> 1
    HabitHealth.STEADY, HabitHealth.THRIVING -> 2
  }

  companion object {
    /** The shortest streak the check-in calls out, as a week in a row earns a shield. */
    const val STREAK_AT_STAKE = Streak.SHIELD_EVERY

    /** The days before a habit already alerted about comes up again, unless it got worse. */
    const val ALERT_AGAIN_DAYS = 7

    private val ALERTING = setOf(HabitHealth.SLIPPING, HabitHealth.BEHIND)

    // Schedules due day by day, for which every day due is left until done.
    private val DAY_BY_DAY = setOf(HabitSchedule.Kind.DAILY, HabitSchedule.Kind.WEEKDAYS)
  }
}

/**
 * The notices for musts just [missed]: one each as a time of day ends, but one for all of them when
 * several end with a day, as they do at the day start, not a pile of them.
 */
fun ReminderPicks.missedAll(tracker: Tracker, missed: List<TimedDay>): List<Reminder> {
  val (timed, dayEnds) = missed.filter { it.cost > 0 }.map { missed(tracker, it) }.partition { it.ended == Misses.Settles.AT_TIME_END }
  val together = dayEnds.takeIf { it.size > 1 }?.groupBy { it.day }?.map { (day, notices) ->
    Reminder.MissedDay(notices.map { it.habit }, notices.sumOf { it.minutes }, day)
  }
  return timed + (together ?: dayEnds)
}
