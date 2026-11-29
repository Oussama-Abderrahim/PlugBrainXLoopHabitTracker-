package app.plugbrain.android.habits

/**
 * Something the user wants to do every day, used as the task that unlocks distractive apps.
 *
 * @param id stable across imports, so the day's progress follows the habit.
 * @param name short title shown above the task, such as "استغفار" or "الورد الأول".
 * @param level the difficulty level the habit is asked at. The more the user scrolls, the higher the
 *   level, and habits of the same level come up at random.
 */
data class Habit(
  val id: String,
  val name: String,
  val level: Int,
  val task: HabitTask,
) {
  /** Whether the habit still has to be done today, given how many steps were done so far. */
  fun isPending(doneToday: Int): Boolean = doneToday < task.target

  /** Whether the habit can be asked today: still pending, or done but worth another round. */
  fun isAskable(doneToday: Int): Boolean = isPending(doneToday) || task.isRepeatable
}
