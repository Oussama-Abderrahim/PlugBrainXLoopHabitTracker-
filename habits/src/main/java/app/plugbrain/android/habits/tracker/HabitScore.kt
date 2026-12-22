package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.loop.LoopHabit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * A habit's score as Loop Habit Tracker computes it (ScoreList.recompute), so the ring shows the same
 * number as in Loop. Each day pulls the score towards how much of the habit's frequency was met over
 * its last period; a daily habit moves about 5% a day. Skipped days leave it as it was.
 */
object HabitScore {
  // Loop: the score halves its distance to a missed day's 0 in 13 days for a daily habit.
  private const val HALF_LIFE_FACTOR = 13.0
  private const val NUMERICAL_SCALE = 1000.0

  fun compute(habit: LoopHabit, entries: Map<Long, Int>, today: Long, isOff: ((Long) -> Boolean)? = null): Double =
    series(habit, entries, today..today, isOff).single()

  /**
   * The score on each day of [days], oldest first, worked out in one pass: 0 before the first check
   * mark. The days [isOff], out of a seasonal habit's season, leave it as it was, as skipped days do.
   */
  fun series(habit: LoopHabit, entries: Map<Long, Int>, days: LongRange, isOff: ((Long) -> Boolean)? = null): List<Double> {
    val scores = DoubleArray(days.count())
    val from = entries.keys.minOrNull()?.takeIf { it <= days.last } ?: return scores.toList()
    val frequency = habit.frequencyNumerator.toDouble() / habit.frequencyDenominator
    // Loop doubles the window of non-daily yes/no habits to smooth out irregular schedules.
    val widen = if (!habit.isNumerical && frequency < 1.0) 2 else 1
    val numerator = habit.frequencyNumerator * widen
    val denominator = habit.frequencyDenominator * widen
    val isAtMost = habit.isNumerical && habit.targetType == LoopHabit.TargetType.AT_MOST

    val window = ArrayDeque<Int>()
    var rollingSum = 0.0
    var score = if (isAtMost) 1.0 else 0.0
    for (day in from..days.last) {
      val value = entries[day] ?: UNKNOWN
      // A skipped day, or one out of season, leaves the score as it was.
      if (value != Checkmark.SKIP && isOff?.invoke(day) != true) {
        window.addLast(value)
        if (window.size > denominator) rollingSum -= contribution(habit, window.removeFirst())
        rollingSum += contribution(habit, value)
        val completed = if (habit.isNumerical) numericalCompletion(habit, rollingSum) else min(1.0, rollingSum / numerator)
        score = step(frequency, score, completed)
      }
      if (day >= days.first) scores[(day - days.first).toInt()] = score
    }
    return scores.toList()
  }

  /** One day's move of the score towards [completed], Loop's Score.compute. */
  fun step(frequency: Double, previous: Double, completed: Double): Double {
    val multiplier = 0.5.pow(sqrt(frequency) / HALF_LIFE_FACTOR)
    return previous * multiplier + completed * (1 - multiplier)
  }

  // Only a check made that day counts for a yes/no habit; a numerical one adds its amount.
  private fun contribution(habit: LoopHabit, value: Int): Double = when {
    habit.isNumerical -> max(0, value).toDouble()
    value == Checkmark.YES_MANUAL -> 1.0
    else -> 0.0
  }

  private fun numericalCompletion(habit: LoopHabit, rollingSum: Double): Double {
    val amount = rollingSum / NUMERICAL_SCALE
    val target = habit.targetValue ?: 0.0
    return if (habit.targetType == LoopHabit.TargetType.AT_MOST) {
      if (target > 0) (1 - (amount - target) / target).coerceIn(0.0, 1.0) else if (amount > 0) 0.0 else 1.0
    } else {
      if (target > 0) min(1.0, amount / target) else 1.0
    }
  }

  private const val UNKNOWN = -1
}
