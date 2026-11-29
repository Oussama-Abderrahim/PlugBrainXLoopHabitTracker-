package app.plugbrain.android.habits

/** What the user does to complete a habit, one step at a time. */
sealed interface HabitTask {
  /** What the task screen shows: the phrase to repeat, or what to confirm. */
  val text: String

  /** How many steps complete the task. */
  val target: Int

  /** Steps closer together than this don't count, so the task can't be tapped through mindlessly. */
  val minMillisPerStep: Long

  /** Whether another round the same day still makes sense: more تسبيح does, a second Dhuhr doesn't. */
  val isRepeatable: Boolean

  /** Repeat [text] [target] times, counted one tap at a time, like a تسبيح. */
  data class Counter(
    override val text: String,
    override val target: Int,
    override val minMillisPerStep: Long = DEFAULT_MIN_MILLIS_PER_COUNT,
  ) : HabitTask {
    init {
      require(target > 0) { "A counter needs a target above zero, got $target" }
      require(minMillisPerStep >= 0) { "minMillisPerStep can't be negative, got $minMillisPerStep" }
    }

    override val isRepeatable: Boolean get() = true
  }

  /** Do something once and confirm it, like a prayer. Asked only until it's done for the day. */
  data class Confirm(override val text: String) : HabitTask {
    override val target: Int get() = 1
    override val minMillisPerStep: Long get() = 0
    override val isRepeatable: Boolean get() = false
  }

  companion object {
    /** Fast enough for a short dhikr, too slow to mash through a hundred taps in a few seconds. */
    const val DEFAULT_MIN_MILLIS_PER_COUNT = 400L
  }
}
