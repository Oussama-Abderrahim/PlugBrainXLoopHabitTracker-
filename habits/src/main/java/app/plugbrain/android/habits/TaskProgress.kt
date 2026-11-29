package app.plugbrain.android.habits

/**
 * How far the user got on a task: [count] of [target] steps. Immutable: each step returns a new one,
 * so it can sit in a StateFlow as is.
 *
 * @param lastStepAt when the last step counted, to space steps by the task's minimum interval.
 */
data class TaskProgress(
  val count: Int,
  val target: Int,
  val lastStepAt: Long? = null,
) {
  val isComplete: Boolean get() = count >= target

  /** Share of the task done, from 0 to 1, for a progress ring. */
  val fraction: Float get() = (count.toFloat() / target).coerceIn(0f, 1f)

  /**
   * One more step at [now], unless the task is complete or the last step was less than
   * [minMillisBetween] ago. A clock that went back never blocks the next step.
   */
  fun step(now: Long, minMillisBetween: Long = 0): TaskProgress {
    val sinceLast = lastStepAt?.let { now - it }
    return when {
      isComplete -> this
      sinceLast != null && sinceLast in 0 until minMillisBetween -> this
      else -> copy(count = count + 1, lastStepAt = now)
    }
  }
}
