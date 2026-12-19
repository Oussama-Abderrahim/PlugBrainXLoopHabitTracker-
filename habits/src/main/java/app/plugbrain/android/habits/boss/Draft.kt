package app.plugbrain.android.habits.boss

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/** A boss on offer in the draft at [difficulty], weak to [weakTo], or back for a [rematch][isRematch]. */
data class Offer(
  val boss: Boss,
  val difficulty: Difficulty,
  val weakTo: String? = null,
  val isRematch: Boolean = false,
) {
  /** The coins it pays for a fight of [days]: a rematch half as much again. */
  fun prize(days: Int): Int = difficulty.coinsPerDay * days * (if (isRematch) Coins.REMATCH_PERCENT else PERCENT) / PERCENT

  private companion object {
    const val PERCENT = 100
  }
}

/**
 * The draft between two fights: a boss for each difficulty, from the tier the player's rank meets at
 * it, and the boss of a fight just lost, back for a rematch. The player picks one and its length.
 */
object Draft {
  /** The usual lengths of a fight, in days. */
  val LENGTHS: List<Int> = listOf(3, 5, 7, 10)

  /** The days from [start] to the end of its week, Saturday, [start] included: the week starts on Sunday. */
  fun daysToSaturday(start: Long): Int {
    val day = LocalDate.ofEpochDay(start).dayOfWeek
    return (DayOfWeek.SATURDAY.value - day.value + DAYS_IN_WEEK) % DAYS_IN_WEEK + 1
  }

  /** The lengths to offer for a fight from [start]: the usual ones, and the days to Saturday. */
  fun lengths(start: Long): List<Int> = (LENGTHS + daysToSaturday(start)).distinct().sorted()

  /**
   * The offers: first the boss of [lost], the last fight if it was lost, for a rematch; then one boss
   * for each difficulty, drawn by [random] from the arcs finished ([arcs]). Each is weak to a tag
   * drawn from [weakTags].
   */
  fun offers(
    rank: Rank,
    arcs: Set<Arc>,
    weakTags: List<String>,
    random: Random,
    lost: FightResult? = null,
  ): List<Offer> {
    val rematch = lost?.takeIf { !it.won && !it.isRaid }?.let { result ->
      Roster.boss(result.bossId)?.let { Offer(it, result.difficulty, weakTags.randomOrNull(random), isRematch = true) }
    }
    val taken = listOfNotNull(rematch?.boss?.id).toMutableSet()
    val drawn = Difficulty.entries.mapNotNull { difficulty ->
      val tier = rank.tierAt(difficulty)
      val candidates = Roster.bosses.filter { it.tier == tier && it.id !in taken }
      val boss = candidates.filter { it.arc in arcs }.ifEmpty { candidates }.randomOrNull(random) ?: return@mapNotNull null
      taken += boss.id
      Offer(boss, difficulty, weakTags.randomOrNull(random))
    }
    return listOfNotNull(rematch) + drawn
  }

  /** The fight picked from [offer], for [days] from [start], its health set from [game]. */
  fun fight(offer: Offer, start: Long, days: Int, game: FightGame): Fight = Fight(
    bossId = offer.boss.id,
    difficulty = offer.difficulty,
    start = start,
    days = days,
    health = game.healthFor(offer.difficulty, start, days),
    prize = offer.prize(days),
    weakTo = offer.weakTo,
    isRematch = offer.isRematch,
  )

  private const val DAYS_IN_WEEK = 7
}
