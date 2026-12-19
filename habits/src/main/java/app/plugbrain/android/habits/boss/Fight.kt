package app.plugbrain.android.habits.boss

/**
 * How hard a fight is, against the player's own average: a Minion has [healthPercent] of an average
 * stretch of days, and pays [coinsPerDay] for each day of the fight. A win climbs [levels].
 */
enum class Difficulty(
  val healthPercent: Int,
  val coinsPerDay: Int,
  val levels: Int,
) {
  MINION(healthPercent = 80, coinsPerDay = 20, levels = 1),
  CHAMPION(healthPercent = 100, coinsPerDay = 30, levels = 1),
  TITAN(healthPercent = 125, coinsPerDay = 45, levels = 2),
}

/**
 * A fight as picked in the draft: the boss [bossId] at [difficulty], from the day [start] for [days]
 * days. Its [health] and [prize] are fixed when it's picked, and so is the tag it's [weakTo], whose
 * habits hit twice as hard. A [rematch][isRematch] pays half as much again.
 */
data class Fight(
  val bossId: String,
  val difficulty: Difficulty,
  val start: Long,
  val days: Int,
  val health: Long,
  val prize: Int,
  val weakTo: String? = null,
  val isRematch: Boolean = false,
) {
  init {
    require(days > 0) { "A fight lasts at least a day, got $days" }
    require(health > 0) { "A boss has some health, got $health" }
  }

  /** Its last day. */
  val end: Long get() = start + days - 1

  val boss: Boss? get() = Roster.boss(bossId)

  fun isOn(day: Long): Boolean = day in start..end
}

/** Where a fight stands. */
enum class FightOutcome {
  /** Still on: the boss has health and days left. */
  ONGOING,

  /** The boss's health reached zero. */
  WON,

  /** Its last day ended with the boss still standing. */
  LOST,
}

/**
 * A fight once settled, kept for good: who, how hard, whether it was [won] and on which [day] it
 * ended, the coins it brought ([coins], below zero for a debt), the days it had to spare, and the
 * habits that hit its weak spot ([weakHits]). A raid climbs two levels when won and costs nothing
 * when lost.
 */
data class FightResult(
  val bossId: String,
  val difficulty: Difficulty,
  val won: Boolean,
  val day: Long,
  val coins: Int,
  val daysToSpare: Int = 0,
  val isRaid: Boolean = false,
  val isRematch: Boolean = false,
  val weakHits: Int = 0,
)
