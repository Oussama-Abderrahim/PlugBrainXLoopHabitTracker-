package app.plugbrain.android.habits.boss

/**
 * The player's rank, from their level: it decides who turns up in the draft. Each difficulty meets
 * bosses of one tier: [minion], [champion] or [titan].
 */
enum class Rank(
  val fromLevel: Int,
  private val minion: Tier,
  private val champion: Tier,
  private val titan: Tier,
) {
  RANK_AND_FILE(fromLevel = 0, minion = Tier.RANK_AND_FILE, champion = Tier.RANK_AND_FILE, titan = Tier.ENFORCER),
  ENFORCER(fromLevel = 4, minion = Tier.RANK_AND_FILE, champion = Tier.ENFORCER, titan = Tier.ANGUIS),
  ANGUIS(fromLevel = 10, minion = Tier.ENFORCER, champion = Tier.ANGUIS, titan = Tier.ANGUIS),
  ;

  /** The tier of the bosses met at [difficulty]. */
  fun tierAt(difficulty: Difficulty): Tier = when (difficulty) {
    Difficulty.MINION -> minion
    Difficulty.CHAMPION -> champion
    Difficulty.TITAN -> titan
  }

  /** The top tier open at this rank: the raid's. */
  val topTier: Tier get() = titan

  /** The rank above, or null at the top. */
  val next: Rank? get() = entries.getOrNull(ordinal + 1)

  companion object {
    fun of(level: Int): Rank = entries.last { level >= it.fromLevel }
  }
}

/**
 * The player's level and rank, from the fights settled: a win climbs its difficulty's levels (a raid
 * two), and [LOSSES_TO_DROP] losses in a row cost one, never below 0. Any win starts the count over;
 * a lost raid doesn't count.
 */
data class Ladder(
  val level: Int = 0,
  val lossStreak: Int = 0,
) {
  val rank: Rank get() = Rank.of(level)

  /** Losses in a row before a level is lost, while there's one to lose. */
  val lossesToDrop: Int? get() = if (level > 0) LOSSES_TO_DROP - lossStreak else null

  /** Levels to climb to the next rank, or null at the top. */
  val levelsToNextRank: Int? get() = rank.next?.let { it.fromLevel - level }

  fun then(result: FightResult): Ladder = when {
    result.won -> Ladder(level + if (result.isRaid) RAID_LEVELS else result.difficulty.levels, lossStreak = 0)
    result.isRaid -> this
    lossStreak + 1 >= LOSSES_TO_DROP -> Ladder(maxOf(0, level - 1), lossStreak = 0)
    else -> copy(lossStreak = lossStreak + 1)
  }

  companion object {
    const val LOSSES_TO_DROP = 3
    const val RAID_LEVELS = 2

    /** The ladder after every fight in [results], in the order they ended. */
    fun of(results: List<FightResult>): Ladder = results.sortedBy { it.day }.fold(Ladder(), Ladder::then)
  }
}
