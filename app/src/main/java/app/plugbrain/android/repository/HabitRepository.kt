package app.plugbrain.android.repository

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitTask

/** The habits, from the tracker where they're made, imported and set up. */
class HabitRepository(private val source: suspend () -> List<Habit>) {
  /** Every habit, with how it's done and what it earns. */
  suspend fun habits(): List<Habit> = source()

  /** The habits the gate can ask for: the ones done right there, on the counter. The rest are ticked once done. */
  suspend fun gateHabits(): List<Habit> = habits().filter { it.task is HabitTask.Counter }
}
