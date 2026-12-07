package app.plugbrain.android.habits.game

import kotlin.math.max
import kotlin.math.min

/**
 * A habit's streak: the days it was done in a row (or weeks, or months, for a habit counted in
 * them), its best, and the shields it holds. Days off and skipped days neither count nor break it.
 *
 * Every [SHIELD_EVERY] in a row earns a shield, up to [MAX_SHIELDS]; a shield is spent on a missed
 * day, which then doesn't break the streak. It's all worked out from the check marks, so an untick
 * or an import gives the same streak as if it had always been so.
 */
data class Streak(
  val current: Int = 0,
  val best: Int = 0,
  val shields: Int = 0,
) {
  /** One more day or period, kept, missed or neither. */
  fun then(outcome: Outcome): Streak = when (outcome) {
    Outcome.KEPT -> (current + 1).let { count ->
      Streak(count, max(best, count), if (count % SHIELD_EVERY == 0) min(shields + 1, MAX_SHIELDS) else shields)
    }
    Outcome.MISSED -> if (shields > 0) copy(shields = shields - 1) else copy(current = 0)
    Outcome.NEUTRAL -> this
  }

  companion object {
    const val SHIELD_EVERY = 7
    const val MAX_SHIELDS = 2

    /** The streak of [history] on [today]. */
    fun of(history: HabitHistory, today: Long): Streak = history.outcomes(today).fold(Streak(), Streak::then)
  }
}
