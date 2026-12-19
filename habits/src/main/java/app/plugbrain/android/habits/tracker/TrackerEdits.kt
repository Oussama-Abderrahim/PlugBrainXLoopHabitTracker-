package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.loop.LoopHabit

// The changes to the tracker's habits themselves: adding, editing and deleting them, and an import.

/** With [habit] added at the end of the list, or replacing the one with its id, set up as [setup]. */
fun Tracker.withHabit(habit: LoopHabit, setup: HabitSetup): Tracker {
  val known = habits.any { it.id == habit.id }
  val saved = if (known) habits.map { if (it.id == habit.id) habit else it } else habits + habit.copy(position = nextPosition())
  return copy(habits = saved, setups = setups + (habit.id to setup))
}

/** Without the habit [id], its check marks and its setup. */
fun Tracker.withoutHabit(id: String): Tracker =
  copy(habits = habits.filterNot { it.id == id }, entries = entries - id, setups = setups - id, shields = shields - id)

/**
 * With Loop's export [imported] brought in. Habits new to the tracker come after the others, and
 * Loop's check marks win on the days it has one. Habits already here keep the name, color, place,
 * tag (Loop's category, unless it has none here), schedule and setup given here, and habits Loop
 * doesn't have, such as the ones made here, stay.
 */
fun Tracker.mergedWith(imported: Tracker): Tracker {
  val byId = imported.habits.associateBy { it.id }
  val updated = habits.map { habit ->
    byId[habit.id]?.let { loop ->
      loop.copy(
        name = habit.name,
        color = habit.color,
        position = habit.position,
        category = habit.category.ifBlank { loop.category },
        frequencyNumerator = habit.frequencyNumerator,
        frequencyDenominator = habit.frequencyDenominator,
      )
    } ?: habit
  }
  val known = habits.map { it.id }.toSet()
  val added = imported.habits.filterNot { it.id in known }.sortedBy { it.position }
    .mapIndexed { index, habit -> habit.copy(position = nextPosition() + index) }
  val merged = imported.entries.mapValues { (id, days) -> entries[id].orEmpty() + days }
  return copy(habits = updated + added, entries = entries + merged)
}

private fun Tracker.nextPosition(): Int = (habits.maxOfOrNull { it.position } ?: 0) + 1

/** With a shield bought for [habitId] on [day], kept by its streak for the next miss. */
fun Tracker.withShield(habitId: String, day: Long): Tracker = copy(shields = shields + (habitId to shields[habitId].orEmpty() + day))
