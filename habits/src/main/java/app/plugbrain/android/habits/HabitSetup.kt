package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.season.Season
import java.time.DayOfWeek

/**
 * How a habit is done in this app and what it earns, which Loop knows nothing about:
 *
 * - [task]: a [HabitTask.Counter], done here on the counter, which the gate can ask for; or a
 *   [HabitTask.Confirm], done away from the phone and ticked once done.
 * - [window]: the time of day it can be done in, or null for any time. Outside it, it can't be done
 *   that day.
 * - [rewardMinutes]: what doing it adds to the day's time bank, 0 for nothing.
 * - [weekdays]: the days of the week it's due on, or none for its Loop frequency
 *   ([HabitSchedule]).
 * - [isBonus]: a plus rather than a must: doing it earns, missing it costs nothing, not even a
 *   streak.
 * - [season]: the part of the year it's for, such as Ramadan's nights, or null for all year. Out of
 *   it, it's hidden and never due.
 */
data class HabitSetup(
  val task: HabitTask,
  val window: TimeWindow? = null,
  val rewardMinutes: Int = Habit.DEFAULT_REWARD_MINUTES,
  val weekdays: Set<DayOfWeek> = emptySet(),
  val isBonus: Boolean = false,
  val season: Season? = null,
) {
  init {
    require(rewardMinutes >= 0) { "A reward can't be negative, got $rewardMinutes" }
  }

  fun habitOf(id: String, name: String): Habit = Habit(id = id, name = name, task = task, window = window, rewardMinutes = rewardMinutes)

  companion object {
    fun of(habit: Habit): HabitSetup = HabitSetup(habit.task, habit.window, habit.rewardMinutes)

    /**
     * A habit's setup until it's edited here: the preset of one of [MyHabits], or what its Loop
     * settings give (a confirmation for a yes/no habit), or else a confirmation of its name.
     */
    fun defaultFor(habit: LoopHabit): HabitSetup {
      val preset = MyHabits.all.firstOrNull { it.id == habit.id } ?: habit.toHabit()
      return preset?.let(::of) ?: HabitSetup(HabitTask.Confirm(habit.name.trim()))
    }
  }
}
