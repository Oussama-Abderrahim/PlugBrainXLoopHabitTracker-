package app.plugbrain.android.repository

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.MyHabits

/**
 * The habits that unlock the apps. For now the first three picked from the Loop export, set in code;
 * a later step saves the habits imported from Loop and lets the user pick and level them.
 */
class HabitRepository(private val source: () -> List<Habit> = { MyHabits.all }) {
  fun habits(): List<Habit> = source()
}
