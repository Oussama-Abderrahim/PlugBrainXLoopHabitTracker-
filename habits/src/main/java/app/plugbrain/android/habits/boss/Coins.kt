package app.plugbrain.android.habits.boss

/**
 * Coins, spent in the shop: bosses beaten pay their prize, and during a fight rows cleared pay
 * [PER_ROW] and perfect days [PER_PERFECT_DAY]. A boss that escapes leaves a debt, the share of its
 * prize it still had in health; beating it in a rematch pays that back. Coins can go below zero.
 */
object Coins {
  const val PER_ROW = 2
  const val PER_PERFECT_DAY = 10
  const val REMATCH_PERCENT = 150

  /** What a boss escaping with [healthLeft] of [health] costs: that share of its [prize], rounded. */
  fun debt(prize: Int, healthLeft: Long, health: Long): Int = ((prize * healthLeft + health / 2) / health).toInt()

  /** The debt the last fight against [bossId] left if it was lost, which a rematch won pays back. */
  fun debtLeftBy(bossId: String, results: List<FightResult>): Int =
    results.lastOrNull { it.bossId == bossId && !it.isRaid }?.takeIf { !it.won }?.let { -it.coins } ?: 0

  /** The coins held: [fromDays] from rows and perfect days, every fight in [results], less what was [spent]. */
  fun balance(fromDays: Int, results: List<FightResult>, spent: Int): Int = fromDays + results.sumOf { it.coins } - spent
}
