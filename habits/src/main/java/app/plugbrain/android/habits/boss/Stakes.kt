package app.plugbrain.android.habits.boss

import java.time.LocalTime

/**
 * A victory buff or a boss's curse: [minutes] more, or fewer, on every blocked app's daily limit each
 * day from [from] to [until], after the fight against [bossId].
 */
data class LimitStake(val bossId: String, val minutes: Int, val from: Long, val until: Long) {
  val isBuff: Boolean get() = minutes > 0

  fun isOn(day: Long): Boolean = day in from..until

  /** The days left from [today], today included. */
  fun daysLeft(today: Long): Int = if (today > until) 0 else (until - maxOf(today, from) + 1).toInt()
}

/** What fights and passes do to the blocked apps and the time bank, day by day. */
object Stakes {
  /** A win adds [BUFF_MINUTES] to every app's limit, [TITAN_BUFF_MINUTES] after a Titan, for [DAYS] days. */
  const val BUFF_MINUTES = 5
  const val TITAN_BUFF_MINUTES = 10

  /** A loss takes [CURSE_MINUTES] off every app's limit for [DAYS] days. */
  const val CURSE_MINUTES = 5
  const val DAYS = 7

  /** A free night's hours, on the day it's bought. */
  val FREE_NIGHT_FROM: LocalTime = LocalTime.of(19, 0)
  val FREE_NIGHT_UNTIL: LocalTime = LocalTime.of(23, 0)

  /** A double bank day's rewards count this many times. */
  const val DOUBLE_BANK_FACTOR = 2

  /**
   * The buff or curse of the last fight in [results], from the day after it ended, for [DAYS] days.
   * The newest replaces the one before: they never add up. A raid leaves neither.
   */
  fun limitStake(results: List<FightResult>): LimitStake? = results.lastOrNull { !it.isRaid }?.let { last ->
    val minutes = when {
      !last.won -> -CURSE_MINUTES
      last.difficulty == Difficulty.TITAN -> TITAN_BUFF_MINUTES
      else -> BUFF_MINUTES
    }
    LimitStake(last.bossId, minutes, from = last.day + 1, until = last.day + DAYS)
  }

  /** The minutes the buff or curse on [today] adds to every limit, or takes off. */
  fun limitMinutes(results: List<FightResult>, today: Long): Int = limitStake(results)?.takeIf { it.isOn(today) }?.minutes ?: 0

  /** Whether habits bank twice their reward on [today]: a double bank day bought the day before. */
  fun isDoubleBank(purchases: List<Purchase>, today: Long): Boolean =
    purchases.any { it.pass == Pass.DOUBLE_BANK && it.day + 1 == today }

  /** The app [purchases] made free tonight, on [today], if one was. */
  fun freeNight(purchases: List<Purchase>, today: Long): String? =
    purchases.lastOrNull { it.pass == Pass.FREE_NIGHT && it.day == today }?.target

  /** A habit's [minutes] of reward on [today], twice on a double bank day. */
  fun reward(minutes: Int, purchases: List<Purchase>, today: Long): Int =
    if (isDoubleBank(purchases, today)) minutes * DOUBLE_BANK_FACTOR else minutes
}
