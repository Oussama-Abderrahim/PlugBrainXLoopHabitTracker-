package app.plugbrain.android.habits

import java.time.LocalTime

/**
 * Something the user wants to do every day, used as the task that unlocks distractive apps.
 *
 * @param id stable across imports, so the day's progress follows the habit.
 * @param name short title shown above the task, such as "استغفار" or "الورد الأول".
 * @param level the difficulty level the habit is asked at. The more the user scrolls, the higher the
 *   level, and habits of the same level come up at random.
 * @param window when the habit can be asked, like a نافلة prayer's time; null for any time of day.
 * @param rewardMinutes what finishing it adds to the day's time bank, to spend on apps at the gate.
 */
data class Habit(
  val id: String,
  val name: String,
  val level: Int,
  val task: HabitTask,
  val window: TimeWindow? = null,
  val rewardMinutes: Int = DEFAULT_REWARD_MINUTES,
) {
  /** Whether the habit still has to be done today, given how many steps were done so far. */
  fun isPending(doneToday: Int): Boolean = doneToday < task.target

  /** Whether the habit can be asked today: still pending, or done but worth another round. */
  fun isAskable(doneToday: Int): Boolean = isPending(doneToday) || task.isRepeatable

  /** Whether [time] falls in the habit's time slot; always true for a habit without one. */
  fun isInWindow(time: LocalTime): Boolean = window?.contains(time) ?: true

  companion object {
    const val DEFAULT_REWARD_MINUTES = 10
  }
}
