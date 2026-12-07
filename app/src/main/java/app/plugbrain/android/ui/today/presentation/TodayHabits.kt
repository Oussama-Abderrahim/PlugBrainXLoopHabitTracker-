package app.plugbrain.android.ui.today.presentation

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/**
 * Today's habits, to tick at a glance like a home screen of habit widgets: in rows by tag, with how
 * much of the day is done.
 *
 * @param doneCount the must-do habits done today, of the [totalCount] due today.
 * @param bonusDone the bonus habits done today, which don't count in the total.
 * @param earnedMinutes the rewards of the habits done today.
 * @param strength the habits' average score, from 0 to 1, as Loop works it out.
 */
data class TodayHabits(
  val groups: List<HabitGroup>,
  val doneCount: Int,
  val totalCount: Int,
  val earnedMinutes: Int,
  val strength: Float,
  val bonusDone: Int = 0,
)

/** The habits with one [tag], or of one Loop color when they have none (then [tag] is null). */
data class HabitGroup(
  val tag: String?,
  val tiles: List<HabitTile>,
)

/**
 * A habit as a tile: its Loop color and score ring, ticked once done today. [due] says whether it's
 * still due today: a habit not due, or whose week or month has all it needs, rests.
 */
data class HabitTile(
  val id: String,
  val name: String,
  val color: String,
  val score: Float,
  val isDone: Boolean,
  val rewardMinutes: Int,
  val due: DueState = if (isDone) DueState.DONE else DueState.DUE,
  val isBonus: Boolean = false,
) {
  val isResting: Boolean get() = !isDone && (due == DueState.MET || due == DueState.OFF)
}

/**
 * The tracker's yes/no habits on [today]. Groups are tags, then Loop colors for the habits without a
 * tag, each in the order of its first habit in the list, its habits in list order. Weeks start on
 * [firstDayOfWeek], for the habits due a few times a week.
 */
fun todayHabits(tracker: Tracker, today: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): TodayHabits {
  val rewards = tracker.toHabits().associate { it.id to it.rewardMinutes }
  val habits = tracker.activeHabits.filterNot { it.isNumerical }
  val tiles = habits.map { habit ->
    HabitTile(
      id = habit.id,
      name = habit.name.trim(),
      color = habit.color,
      score = tracker.score(habit.id, today).toFloat(),
      isDone = Checkmark.isYes(tracker.value(habit.id, today)),
      rewardMinutes = rewards[habit.id] ?: 0,
      due = tracker.due(habit.id, today, firstDayOfWeek)?.state ?: DueState.DUE,
      isBonus = tracker.setup(habit.id)?.isBonus == true,
    )
  }
  val groups = habits.zip(tiles)
    .groupBy { (habit, _) -> habit.category.trim().ifEmpty { null }?.let { Group.Tag(it) } ?: Group.Color(habit.color) }
    .map { (group, members) -> HabitGroup(tag = (group as? Group.Tag)?.name, tiles = members.map { it.second }) }
  val done = tiles.filter { it.isDone }
  // The day's musts: the habits due today and the ones done anyway, without the bonus ones.
  val musts = tiles.filter { !it.isBonus && !it.isResting }
  return TodayHabits(
    groups = groups,
    doneCount = musts.count { it.isDone },
    totalCount = musts.size,
    earnedMinutes = done.sumOf { it.rewardMinutes },
    strength = if (tiles.isEmpty()) 0f else tiles.map { it.score }.average().toFloat(),
    bonusDone = done.count { it.isBonus },
  )
}

// What puts habits in the same row: a tag, or, without one, the same Loop color.
private sealed interface Group {
  data class Tag(val name: String) : Group

  data class Color(val hex: String) : Group
}
