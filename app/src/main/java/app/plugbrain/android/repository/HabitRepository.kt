package app.plugbrain.android.repository

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.StarterHabits

/**
 * The habits that unlock the apps. For now the starter adhkar; the next step saves the habits
 * imported from Loop Habit Tracker (see LoopHabitsCsv) and lets the user pick and level them.
 */
class HabitRepository(private val source: () -> List<Habit> = { StarterHabits.all }) {
  fun habits(): List<Habit> = source()
}
