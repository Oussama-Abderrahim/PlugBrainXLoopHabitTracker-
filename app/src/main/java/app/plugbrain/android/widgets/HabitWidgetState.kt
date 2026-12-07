package app.plugbrain.android.widgets

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/**
 * What a habit widget shows: the habit in its Loop color, its score, whether it's done today, or
 * missed, marked not done, and its health, a dot unless it's steady.
 */
data class HabitWidgetState(
  val habitId: String,
  val name: String,
  val color: String,
  val score: Float,
  val isDone: Boolean,
  val health: HabitHealth = HabitHealth.STEADY,
  val isMissed: Boolean = false,
)

/** [habitId]'s widget on [today], or null once the tracker no longer has it, after an import without it. */
fun habitWidgetState(
  tracker: Tracker,
  habitId: String,
  today: Long,
  firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
): HabitWidgetState? {
  val habit = tracker.habit(habitId)?.takeUnless { it.isArchived } ?: return null
  val value = tracker.value(habitId, today)
  return HabitWidgetState(
    habitId = habitId,
    name = habit.name,
    color = habit.color,
    score = tracker.score(habitId, today).toFloat(),
    isDone = Checkmark.isYes(value),
    health = HabitHealth.of(tracker, HabitHistory(tracker, habitId, firstDayOfWeek), today),
    isMissed = value == Checkmark.NO,
  )
}

/** A habit a widget can tick, and the minutes ticking it earns, if any. */
data class HabitChoice(
  val habitId: String,
  val name: String,
  val rewardMinutes: Int?,
)

/** The habits a widget can tick: the tracker's yes/no habits, in Loop's order. */
fun habitChoices(tracker: Tracker, habits: List<Habit>): List<HabitChoice> =
  tracker.activeHabits.filterNot { it.isNumerical }.map { habit ->
    HabitChoice(habit.id, habit.name, habits.firstOrNull { it.id == habit.id }?.rewardMinutes?.takeIf { it > 0 })
  }
