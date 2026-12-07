package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.tracker.Tracker
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * How a habit is doing, from Loop's strength (its score), the strength's change over a week, and
 * its last misses:
 *
 * - [THRIVING]: strength 80% or more, and not falling.
 * - [STEADY]: anything else; a new habit too.
 * - [SLIPPING]: down 10 points or more in a week, or 2 of its last 3 due days (or weeks, or months)
 *   missed.
 * - [BEHIND]: under 40% and falling, or not done for a week (longer for a habit due less often).
 *
 * The strength is today's once the habit is done today, else yesterday's: a habit not ticked yet
 * isn't falling behind for it.
 */
enum class HabitHealth {
  THRIVING,
  STEADY,
  SLIPPING,
  BEHIND,
  ;

  companion object {
    const val THRIVING_STRENGTH = 0.8
    const val BEHIND_STRENGTH = 0.4
    const val SLIPPING_DROP = 0.1

    // A drop smaller than this is noise, not a fall.
    private const val FALLING = 0.005
    private const val WEEK = 7
    private const val RECENT = 3
    private const val RECENT_MISSES = 2

    fun of(tracker: Tracker, history: HabitHistory, today: Long): HabitHealth {
      val start = history.start ?: return STEADY
      val day = if (history.isDone(today)) today else today - 1
      val strength = tracker.score(history.habitId, day)
      val trend = strength - tracker.score(history.habitId, day - WEEK)
      // Today, or the period still running, isn't over: only the ones before it.
      val recentMisses = history.outcomes(today).dropLast(1).filter { it != Outcome.NEUTRAL }.takeLast(RECENT).count { it == Outcome.MISSED }
      return when {
        (strength < BEHIND_STRENGTH && trend < -FALLING) || isAbsent(history, start, today) -> BEHIND
        trend <= -SLIPPING_DROP || recentMisses >= RECENT_MISSES -> SLIPPING
        strength >= THRIVING_STRENGTH && trend >= -FALLING -> THRIVING
        else -> STEADY
      }
    }

    // Not done for a week, or twice the days between two times for a habit due less often.
    private fun isAbsent(history: HabitHistory, start: Long, today: Long): Boolean {
      val schedule = history.schedule
      val gap = max(WEEK.toLong(), (2.0 * schedule.perDays / schedule.times).roundToLong())
      val last = history.lastActive(today) ?: start
      return today - start >= gap && today - last >= gap
    }
  }
}
