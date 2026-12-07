package app.plugbrain.android.habits

/**
 * A habit shown at the gate: finishing its task unlocks the app. Leaving at 60 of 100 and coming
 * back later resumes at 60.
 *
 * @param doneToday steps already done today, from earlier visits.
 */
data class HabitChallenge(
  val habit: Habit,
  val doneToday: Int = 0,
) {
  private val target: Int get() = habit.task.target

  /** Where the counter starts: where it was left today. */
  fun startProgress(): TaskProgress = TaskProgress(count = doneToday.coerceIn(0, target), target = target)
}
