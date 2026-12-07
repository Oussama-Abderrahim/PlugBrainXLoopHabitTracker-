package app.plugbrain.android.habits

/** What the user does to complete a habit, one step at a time. */
sealed interface HabitTask {
  /** What the task screen shows: the phrase to repeat, or what to confirm. */
  val text: String

  /** How many steps complete the task. */
  val target: Int

  /** Repeat [text] [target] times, counted one tap at a time, like a تسبيح. */
  data class Counter(
    override val text: String,
    override val target: Int,
  ) : HabitTask {
    init {
      require(target > 0) { "A counter needs a target above zero, got $target" }
    }
  }

  /** Do something once and confirm it, like a prayer. */
  data class Confirm(override val text: String) : HabitTask {
    override val target: Int get() = 1
  }
}
