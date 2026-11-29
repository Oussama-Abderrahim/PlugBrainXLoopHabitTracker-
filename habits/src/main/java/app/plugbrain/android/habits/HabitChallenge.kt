package app.plugbrain.android.habits

import app.plugbrain.android.challenges.Challenge

/**
 * A habit shown as the challenge that unlocks the apps: finishing its task solves it.
 *
 * Progress is counted per day across rounds: 160 تسبيح of a 100 target is one round done and 60 into
 * the next. So leaving at 60 of 100 and coming back later resumes at 60.
 *
 * @param doneToday steps already done today, from earlier challenges.
 */
data class HabitChallenge(
  val habit: Habit,
  val doneToday: Int = 0,
) : Challenge {
  override val difficultyLevel: Int get() = habit.level

  override fun string(): String = habit.name

  private val target: Int get() = habit.task.target

  /** Where this round starts: today's unfinished round carries over, a finished one starts over. */
  fun startProgress(): TaskProgress = TaskProgress(count = doneToday.coerceAtLeast(0) % target, target = target)

  /** Steps done today once this round reaches [progress], the value to save for the day. */
  fun doneTodayWith(progress: TaskProgress): Int = doneToday.coerceAtLeast(0) / target * target + progress.count
}
