package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.away.Comeback
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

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
 * Bonus habits earn XP when done, and are left out of rows and perfect days. XP is what habits hit
 * bosses for ([app.plugbrain.android.habits.boss.FightGame]).
 */
class BrainGame(
  tracker: Tracker,
  private val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  private val habits = tracker.habits.filterNot { it.isNumerical }
  private val histories = habits.associate { it.id to HabitHistory(tracker, it.id, firstDayOfWeek) }
  private val tickXp = habits.associate { it.id to xpOf(tracker.setup(it.id)) }
  private val musts = tracker.activeHabits.filter { !it.isNumerical && tracker.setup(it.id)?.isBonus != true }
  private val away = tracker.away.flatMap { it }.toSet()

  /** What [day] earned. */
  fun day(day: Long): GameDay {
    val earned = habits.filter { history(it).isDone(day) }.sumOf { tickXp.getValue(it.id) }
    // The musts due that day, done or not; the ones resting don't count either way.
    val due = musts.associateWith { history(it).state(day) }.filterValues { it == DueState.DONE || it == DueState.DUE }
    val rows = due.keys.groupBy(::rowKey)
      .filter { (_, row) -> row.size >= MIN_ROW && row.all { due[it] == DueState.DONE } }
      .map { (key, row) -> FullRow(key, row.first().category.trim().ifEmpty { null }, row.size) }
    val isPerfect = due.size >= MIN_PERFECT && due.values.all { it == DueState.DONE }
    return GameDay(earned, rows, isPerfect, mustsDue = due.size, mustsDone = due.values.count { it == DueState.DONE })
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
        // Today isn't over, and a day away waits, as a streak does.
        day == today || day in away -> perfectDays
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

    /** What changing [day] from [before] to [after] won: rows filled and a perfect day. */
    fun events(
      before: Tracker,
      after: Tracker,
      day: Long,
      firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): List<GameEvent> {
      val dayBefore = BrainGame(before, firstDayOfWeek).day(day)
      val dayAfter = BrainGame(after, firstDayOfWeek).day(day)
      return buildList {
        addAll(dayAfter.fullRows.filterNot { row -> dayBefore.fullRows.any { it.key == row.key } })
        if (dayAfter.isPerfect && !dayBefore.isPerfect) add(GameEvent.PerfectDay)
        val wasBack = Comeback.of(before, day, firstDayOfWeek)?.isBackOnPace == true
        if (!wasBack && Comeback.of(after, day, firstDayOfWeek)?.isBackOnPace == true) add(GameEvent.BackOnPace)
      }
    }
  }
}

/**
 * What one day earned: [tickXp] for the habits done, its full rows, and whether it was perfect, with
 * the [mustsDone] of the [mustsDue] that day.
 */
data class GameDay(
  val tickXp: Int,
  val fullRows: List<FullRow>,
  val isPerfect: Boolean,
  val mustsDue: Int = 0,
  val mustsDone: Int = 0,
) {
  val xp: Int get() = tickXp + fullRows.sumOf { it.xp } + if (isPerfect) BrainGame.PERFECT_DAY_XP else 0
}

/** Something won or lost, to tell. */
sealed interface GameEvent {
  data object PerfectDay : GameEvent

  /** Three days at the pace kept before days away: the comeback made. */
  data object BackOnPace : GameEvent

  /** The boss [bossId] fell with [daysToSpare] left, for [coins]. */
  data class BossBeaten(val bossId: String, val coins: Int, val daysToSpare: Int) : GameEvent

  /** The boss [bossId] escaped; the fight brought [coins], below zero for a debt. */
  data class BossEscaped(val bossId: String, val coins: Int) : GameEvent

  /** The player climbed to [level]. */
  data class LevelUp(val level: Int) : GameEvent

  /** Three losses in a row took the player down to [level]. */
  data class LevelDown(val level: Int) : GameEvent

  /** The month's raid boss [bossId] fell, for [coins]. */
  data class RaidWon(val bossId: String, val coins: Int) : GameEvent

  /** The month ended with the raid boss [bossId] standing, which costs nothing. */
  data class RaidLost(val bossId: String) : GameEvent

  /** A new month's raid against [bossId] began. */
  data class RaidStarted(val bossId: String) : GameEvent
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
)
