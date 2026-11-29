package app.plugbrain.android.habits

/**
 * How far the user got on a task: [count] of [target] steps. Immutable: each step returns a new one,
 * so it can sit in a StateFlow as is.
 */
data class TaskProgress(
  val count: Int,
  val target: Int,
) {
  val isComplete: Boolean get() = count >= target

  /** Share of the task done, from 0 to 1, for a progress ring. */
  val fraction: Float get() = (count.toFloat() / target).coerceIn(0f, 1f)

  /** One more step, until the task is complete. */
  fun step(): TaskProgress = if (isComplete) this else copy(count = count + 1)
}
