package app.plugbrain.android.habits.away

import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek
import kotlin.math.roundToInt

/**
 * Days away: travel, holidays, when habits are hard to keep. The musts still cost their minutes and
 * heal the boss, but days away don't break a streak, nor count in a habit's strength or health:
 * they wait. Back home, a [comeback week][Comeback] gives each habit one more missed day free of its
 * streak, and asks for three days at the pace kept before leaving.
 *
 * Days can be set away up to [MAX_DAYS_BACK] days back, for a trip not set in time, and for
 * [MAX_DAYS] days at most.
 */
object Away {
  const val MAX_DAYS_BACK = 14
  const val MAX_DAYS = 60
  const val COMEBACK_DAYS = 7

  /** Whether [days] can be set away on [today]: not too far back, nor too long. */
  fun canSet(days: LongRange, today: Long): Boolean =
    !days.isEmpty() && days.first >= today - MAX_DAYS_BACK && days.last - days.first + 1 <= MAX_DAYS

  /** The comeback week after [stretch]. */
  fun comebackAfter(stretch: LongRange): LongRange = stretch.last + 1..stretch.last + COMEBACK_DAYS

  /** [stretches] with [days] added, the ones overlapping or touching it joined. */
  fun added(stretches: List<LongRange>, days: LongRange): List<LongRange> {
    val (touching, apart) = stretches.partition { it.first <= days.last + 1 && days.first <= it.last + 1 }
    val all = touching + listOf(days)
    val joined = LongRange(all.minOf { it.first }, all.maxOf { it.last })
    return (apart + listOf(joined)).sortedBy { it.first }
  }

  /** [stretches] once back on [today]: the stretch on is cut to yesterday, or dropped if it began today. */
  fun backOn(stretches: List<LongRange>, today: Long): List<LongRange> =
    stretches.mapNotNull { stretch -> if (today in stretch) (stretch.first until today).takeUnless { it.isEmpty() } else stretch }
}

/** With [days] set away, joined to the stretches they overlap or touch. */
fun Tracker.withAway(days: LongRange): Tracker = copy(away = Away.added(away, days))

/** Without the stretch [days] away. */
fun Tracker.withoutAway(days: LongRange): Tracker = copy(away = away - setOf(days))

/** Back on [today]: the stretch away on is cut to yesterday. */
fun Tracker.backOn(today: Long): Tracker = copy(away = Away.backOn(away, today))

/** Whether [day] is a day away. */
fun Tracker.isAway(day: Long): Boolean = away.any { day in it }

/** The stretch away on [day], or null. */
fun Tracker.awayOn(day: Long): LongRange? = away.firstOrNull { day in it }

/**
 * Back from days away: the [stretch] away, the comeback [week] after it, on [today], with the
 * [pace] kept before leaving (the share of musts done, from 0 to 1) and the [daysOnPace] of the week
 * so far, today counted once it's there. [held] are the streaks that waited, the longest first.
 */
data class Comeback(
  val stretch: LongRange,
  val week: LongRange,
  val today: Long,
  val pace: Float,
  val daysOnPace: Int,
  val held: List<HeldStreak> = emptyList(),
) {
  /** Today's number in the week, from 1. */
  val day: Int get() = (today - week.first + 1).toInt()

  val isBackOnPace: Boolean get() = daysOnPace >= DAYS_TO_PACE

  val daysAway: Int get() = (stretch.last - stretch.first + 1).toInt()

  companion object {
    /** Days at the old pace that make the comeback. */
    const val DAYS_TO_PACE = 3

    /** How far back the pace before leaving is taken from. */
    const val PACE_DAYS = 28

    /** The pace when there's nothing to take it from: four musts in five. */
    const val DEFAULT_PACE = 0.8f

    private const val HELD_SHOWN = 3

    /** The comeback on [today], or null outside a comeback week. */
    fun of(tracker: Tracker, today: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): Comeback? {
      val stretch = tracker.away.lastOrNull { today in Away.comebackAfter(it) && !tracker.isAway(today) } ?: return null
      val week = Away.comebackAfter(stretch)
      val game = BrainGame(tracker, firstDayOfWeek)
      val pace = paceBefore(tracker, game, stretch)
      // Today counts as soon as it's there; it isn't over, so it can't fall short yet.
      val daysOnPace = (week.first..today).count { day -> game.day(day).let { it.mustsDue > 0 && it.mustsDone >= needed(it.mustsDue, pace) } }
      val held = tracker.activeHabits.filter { tracker.setup(it.id)?.isBonus != true }
        .map { HeldStreak(it.name.trim(), Streak.of(HabitHistory(tracker, it.id, firstDayOfWeek), today).current) }
        .filter { it.days > 0 }
        .sortedByDescending { it.days }
        .take(HELD_SHOWN)
      return Comeback(stretch, week, today, pace, daysOnPace, held)
    }

    /** The musts out of [due] a day needs done to be at [pace]: at least one. */
    fun needed(due: Int, pace: Float): Int = (due * pace).roundToInt().coerceIn(1, due)

    // The share of musts done in the four weeks before leaving, days away left out.
    private fun paceBefore(tracker: Tracker, game: BrainGame, stretch: LongRange): Float {
      val days = (stretch.first - PACE_DAYS until stretch.first).filterNot(tracker::isAway).map(game::day)
      val due = days.sumOf { it.mustsDue }
      return if (due == 0) DEFAULT_PACE else days.sumOf { it.mustsDone }.toFloat() / due
    }
  }
}

/** A streak of [days] that waited through the days away. */
data class HeldStreak(val name: String, val days: Int)
