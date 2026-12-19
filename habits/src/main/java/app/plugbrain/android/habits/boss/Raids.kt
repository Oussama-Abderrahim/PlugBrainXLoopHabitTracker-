package app.plugbrain.android.habits.boss

import java.time.LocalDate
import java.time.YearMonth
import kotlin.random.Random

/**
 * The monthly raid: a boss from the top tier open to the player, fought all month alongside the
 * fights, every hit and heal counting on both. Its health is the average day's damage over the days
 * of the month. Beaten before the month ends, it pays [PRIZE] coins and two levels; lost, it costs
 * nothing.
 */
object Raids {
  const val PRIZE = 300

  /** The month [day] falls in. */
  fun monthOf(day: Long): YearMonth = YearMonth.from(LocalDate.ofEpochDay(day))

  /**
   * The raid of the month holding [today], for a player at [rank]. The first raid ever starts
   * [today], with the days left in the month; the next ones on the first of their month. It isn't
   * [lastBossId], the last raid's boss.
   */
  fun raid(today: Long, rank: Rank, isFirst: Boolean, lastBossId: String?, game: FightGame): Fight {
    val month = monthOf(today)
    val start = if (isFirst) today else month.atDay(1).toEpochDay()
    val days = (month.atEndOfMonth().toEpochDay() - start + 1).toInt()
    val bosses = Roster.bosses.filter { it.tier == rank.topTier }
    val pool = bosses.filterNot { it.id == lastBossId }.ifEmpty { bosses }
    val boss = pool[Random(month.year * MONTHS + month.monthValue).nextInt(pool.size)]
    return Fight(boss.id, Difficulty.TITAN, start, days, game.healthFor(RAID_DIFFICULTY_PERCENT, start, days), PRIZE)
  }

  /** Whether [results] hold a raid of the month holding [today] already: one a month. */
  fun isSettled(results: List<FightResult>, today: Long): Boolean = results.any { it.isRaid && monthOf(it.day) == monthOf(today) }

  private const val MONTHS = 12

  // The raid has an average day's damage for each day, no more.
  private const val RAID_DIFFICULTY_PERCENT = 100
}
