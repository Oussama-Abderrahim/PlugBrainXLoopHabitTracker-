package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek
import kotlin.math.sqrt

/**
 * The game on top of the habits, worked out from the check marks alone, so an untick takes back
 * what its tick gave and a Loop import counts from its first day:
 *
 * - **XP**: every habit done gives [xpOf] its setup, [XP_PER_TICK] and [XP_PER_REWARD_MINUTE] for
 *   each minute of its reward, a counter a fifth more. XP is never spent.
 * - **Full row**: all the musts of a row (a tag, or a color without one) due that day, at least
 *   [MIN_ROW] of them, are done: [FULL_ROW_XP_PER_HABIT] for each.
 * - **Perfect day**: every must due that day, at least [MIN_PERFECT], is done: [PERFECT_DAY_XP].
 *
 * Bonus habits earn XP when done, and are left out of rows and perfect days. The Brain counts from a
 * day ([countFrom]), so a long history from Loop doesn't start it at a level that means nothing.
 */
class BrainGame(
  tracker: Tracker,
  private val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  private val habits = tracker.habits.filterNot { it.isNumerical }
  private val histories = habits.associate { it.id to HabitHistory(tracker, it.id, firstDayOfWeek) }
  private val tickXp = habits.associate { it.id to xpOf(tracker.setup(it.id)) }
  private val musts = tracker.activeHabits.filter { !it.isNumerical && tracker.setup(it.id)?.isBonus != true }

  /** What [day] earned. */
  fun day(day: Long): GameDay {
    val earned = habits.filter { history(it).isDone(day) }.sumOf { tickXp.getValue(it.id) }
    // The musts due that day, done or not; the ones resting don't count either way.
    val due = musts.associateWith { history(it).state(day) }.filterValues { it == DueState.DONE || it == DueState.DUE }
    val rows = due.keys.groupBy(::rowKey)
      .filter { (_, row) -> row.size >= MIN_ROW && row.all { due[it] == DueState.DONE } }
      .map { (key, row) -> FullRow(key, row.first().category.trim().ifEmpty { null }, row.size) }
    val isPerfect = due.size >= MIN_PERFECT && due.values.all { it == DueState.DONE }
    return GameDay(earned, rows, isPerfect)
  }

  /**
   * All the XP from [from], or the first day of the history, up to [today], and the perfect days in a
   * row up to it (today counts once perfect).
   */
  fun brain(today: Long, from: Long? = null): Brain {
    val start = histories.values.mapNotNull { it.start }.minOrNull() ?: return Brain(0, 0)
    val first = maxOf(start, from ?: start)
    var xp = 0L
    var perfectDays = 0
    for (day in first..today) {
      val game = day(day)
      xp += game.xp
      perfectDays = when {
        game.isPerfect -> perfectDays + 1
        day == today -> perfectDays
        else -> 0
      }
    }
    return Brain(xp, perfectDays)
  }

  private fun history(habit: LoopHabit): HabitHistory = histories.getValue(habit.id)

  private fun rowKey(habit: LoopHabit): String = habit.category.trim().ifEmpty { COLOR_ROW + habit.color }

  companion object {
    const val XP_PER_TICK = 10
    const val XP_PER_REWARD_MINUTE = 10
    const val FULL_ROW_XP_PER_HABIT = 20
    const val PERFECT_DAY_XP = 200
    const val MIN_ROW = 2
    const val MIN_PERFECT = 2
    private const val COUNTER_BONUS_PERCENT = 20
    private const val PERCENT = 100
    private const val COLOR_ROW = "color:"

    /** The XP a habit set up as [setup] gives each time it's done. */
    fun xpOf(setup: HabitSetup?): Int {
      val xp = XP_PER_TICK + (setup?.rewardMinutes ?: 0) * XP_PER_REWARD_MINUTE
      return if (setup?.task is HabitTask.Counter) xp + xp * COUNTER_BONUS_PERCENT / PERCENT else xp
    }

    /**
     * What changing [day] from [before] to [after] won: rows filled, a perfect day, a new level for a
     * Brain counting [from] that day.
     */
    fun events(
      before: Tracker,
      after: Tracker,
      day: Long,
      today: Long,
      firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
      from: Long? = null,
    ): List<GameEvent> {
      val was = BrainGame(before, firstDayOfWeek)
      val now = BrainGame(after, firstDayOfWeek)
      val dayBefore = was.day(day)
      val dayAfter = now.day(day)
      val level = BrainLevel.of(now.brain(today, from).xp).level
      return buildList {
        addAll(dayAfter.fullRows.filterNot { row -> dayBefore.fullRows.any { it.key == row.key } })
        if (dayAfter.isPerfect && !dayBefore.isPerfect) add(GameEvent.PerfectDay)
        if (level > BrainLevel.of(was.brain(today, from).xp).level) add(GameEvent.LevelUp(level))
      }
    }

    /**
     * The day for the Brain to count from so that it's at [level] on [today]: the latest day whose
     * XP up to today reaches the level, but not before [earliest], from where it's whatever the
     * history gives.
     */
    fun countFrom(
      tracker: Tracker,
      today: Long,
      level: Int,
      earliest: Long,
      firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): Long {
      val game = BrainGame(tracker, firstDayOfWeek)
      val needed = BrainLevel(level, 0).levelStartXp
      var xp = 0L
      var day = today
      while (day > earliest) {
        xp += game.day(day).xp
        if (xp >= needed) return day
        day--
      }
      return earliest
    }
  }
}

/** What one day earned: [tickXp] for the habits done, its full rows, and whether it was perfect. */
data class GameDay(
  val tickXp: Int,
  val fullRows: List<FullRow>,
  val isPerfect: Boolean,
) {
  val xp: Int get() = tickXp + fullRows.sumOf { it.xp } + if (isPerfect) BrainGame.PERFECT_DAY_XP else 0
}

/** Something won by a tick, to celebrate. */
sealed interface GameEvent {
  data object PerfectDay : GameEvent

  data class LevelUp(val level: Int) : GameEvent
}

/** A row whose musts were all done: its [tag], or null for a row of one color, and its [habits]. */
data class FullRow(
  val key: String,
  val tag: String?,
  val habits: Int,
) : GameEvent {
  val xp: Int get() = habits * BrainGame.FULL_ROW_XP_PER_HABIT
}

/** The Brain: all its [xp], and the perfect days in a row. */
data class Brain(
  val xp: Long,
  val perfectDays: Int,
) {
  val level: BrainLevel get() = BrainLevel.of(xp)
}

/**
 * The Brain's level for its [xp]: level n starts at [XP_SCALE] × (n - 1)² XP, so each level takes a
 * little longer than the last. A new title every [LEVELS_PER_TITLE] levels.
 */
data class BrainLevel(
  val level: Int,
  val xp: Long,
) {
  val levelStartXp: Long get() = XP_SCALE * (level - 1) * (level - 1)
  val nextLevelXp: Long get() = XP_SCALE * level * level

  /** How far into this level, from 0 to 1. */
  val progress: Float get() = (xp - levelStartXp).toFloat() / (nextLevelXp - levelStartXp)

  /** The title's place in the list of titles, from 0 at the first level. */
  val titleIndex: Int get() = level / LEVELS_PER_TITLE

  companion object {
    const val XP_SCALE = 500L
    const val LEVELS_PER_TITLE = 5

    fun of(xp: Long): BrainLevel {
      var level = sqrt(xp.coerceAtLeast(0).toDouble() / XP_SCALE).toInt() + 1
      // Square roots of doubles can land a hair either side of a whole level.
      while (XP_SCALE * level * level <= xp) level++
      while (level > 1 && XP_SCALE * (level - 1) * (level - 1) > xp) level--
      return BrainLevel(level, xp)
    }
  }
}
