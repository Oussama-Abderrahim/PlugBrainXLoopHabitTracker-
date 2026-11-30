package app.plugbrain.android.widgets

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker

/** What a habit widget shows: the habit in its Loop color, its score, and whether it's done today. */
data class HabitWidgetState(
  val habitId: String,
  val name: String,
  val color: String,
  val score: Float,
  val isDone: Boolean,
)

/** [habitId]'s widget on [today], or null once the tracker no longer has it, after an import without it. */
fun habitWidgetState(tracker: Tracker, habitId: String, today: Long): HabitWidgetState? {
  val habit = tracker.habit(habitId)?.takeUnless { it.isArchived } ?: return null
  return HabitWidgetState(
    habitId = habitId,
    name = habit.name,
    color = habit.color,
    score = tracker.score(habitId, today).toFloat(),
    isDone = Checkmark.isYes(tracker.value(habitId, today)),
  )
}

/** A habit a widget can tick, and the minutes ticking it earns when it's one of the gate's. */
data class HabitChoice(
  val habitId: String,
  val name: String,
  val rewardMinutes: Int?,
)

/** The habits a widget can tick: the tracker's yes/no habits, in Loop's order. */
fun habitChoices(tracker: Tracker, gateHabits: List<Habit>): List<HabitChoice> =
  tracker.activeHabits.filterNot { it.isNumerical }.map { habit ->
    HabitChoice(habit.id, habit.name, gateHabits.firstOrNull { it.id == habit.id }?.rewardMinutes)
  }
