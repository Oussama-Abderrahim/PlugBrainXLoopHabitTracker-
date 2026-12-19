package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Outcome
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.stats.BrainReport
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.habits.stats.reportPeriod
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/** An achievement, with what earns its bronze, silver and gold ([tiers]). */
enum class Badge(val tiers: List<Int>) {
  /** Bosses beaten. */
  SLAYER(listOf(10, 25, 50)),

  /** Titans beaten. */
  TITAN_HUNTER(listOf(1, 5, 15)),

  /** Raids won. */
  RAIDER(listOf(1, 3, 6)),

  /** Wins right after a loss. */
  COMEBACK(listOf(1, 5, 10)),

  /** Bosses beaten with 2 or more days to spare. */
  CLEAN_FINISH(listOf(3, 10, 25)),

  /** Habits done that hit a boss's weak spot. */
  WEAK_SPOT(listOf(50, 200, 500)),

  /** Perfect days. */
  PERFECTIONIST(listOf(10, 50, 150)),

  /** The longest streak on one habit, in days, or weeks or months for a habit counted in them. */
  UNBROKEN(listOf(30, 100, 365)),

  /** Misses a shield took. */
  SAVED_BY_THE_SHIELD(listOf(5, 20, 50)),

  /** The most coins held at once. */
  SAVER(listOf(500, 1_500, 4_000)),

  /** Months whose musts kept beat the month before's. */
  ON_THE_UP(listOf(1, 3, 6)),

  /** Weeks the time bank never ended a day below zero. */
  NO_DEBT(listOf(4, 12, 26)),
}

/** How far the player got on a [badge]: [value], and the tiers it earned, from 0 to 3. */
data class Record(val badge: Badge, val value: Int) {
  val tier: Int get() = badge.tiers.count { value >= it }

  /** What the next tier asks for, or null once gold. */
  val next: Int? get() = badge.tiers.getOrNull(tier)
}

/**
 * The records: the same truths as the numbers (streaks, falling short, doing better) as things to
 * earn. Only what happened from the day the game started counts, so years of Loop history don't hand
 * out gold at once.
 */
object Records {
  /** What the game hands over to work the records out from. */
  data class Inputs(
    val tracker: Tracker,
    val results: List<FightResult>,
    val purchases: List<Purchase> = emptyList(),
    /** The time bank when each day ended, by day. */
    val bankEnds: Map<Long, Int> = emptyMap(),
    /** The first day of the first fight; null before any. */
    val gameStart: Long? = null,
    val today: Long,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    /** The fight on, for its weak spot hits so far. */
    val fight: FightState? = null,
  )

  fun of(inputs: Inputs): List<Record> {
    val fights = inputs.results.filterNot { it.isRaid }
    val wins = fights.filter { it.won }
    val start = inputs.gameStart
    return listOf(
      Record(Badge.SLAYER, wins.size),
      Record(Badge.TITAN_HUNTER, wins.count { it.difficulty == Difficulty.TITAN }),
      Record(Badge.RAIDER, inputs.results.count { it.isRaid && it.won }),
      Record(Badge.COMEBACK, fights.zipWithNext().count { (before, after) -> !before.won && after.won }),
      Record(Badge.CLEAN_FINISH, wins.count { it.daysToSpare >= CLEAN_DAYS }),
      Record(Badge.WEAK_SPOT, fights.sumOf { it.weakHits } + (inputs.fight?.weakHits ?: 0)),
      Record(Badge.PERFECTIONIST, start?.let { perfectDays(inputs, it) } ?: 0),
      Record(Badge.UNBROKEN, start?.let { bestStreak(inputs, it) } ?: 0),
      Record(Badge.SAVED_BY_THE_SHIELD, start?.let { shieldedMisses(inputs, it) } ?: 0),
      Record(Badge.SAVER, mostCoins(inputs)),
      Record(Badge.ON_THE_UP, start?.let { monthsUp(inputs, it) } ?: 0),
      Record(Badge.NO_DEBT, start?.let { weeksOutOfDebt(inputs, it) } ?: 0),
    )
  }

  private fun perfectDays(inputs: Inputs, start: Long): Int {
    val game = BrainGame(inputs.tracker, inputs.firstDayOfWeek)
    return (start..inputs.today).count { game.day(it).isPerfect }
  }

  private fun histories(inputs: Inputs): List<HabitHistory> =
    inputs.tracker.activeHabits.filterNot { it.isNumerical }.map { HabitHistory(inputs.tracker, it.id, inputs.firstDayOfWeek) }

  // The best run since the game started: a streak from before counts from that day.
  private fun bestStreak(inputs: Inputs, start: Long): Int = histories(inputs).maxOfOrNull { history ->
    history.datedOutcomes(inputs.today).filter { it.days.first >= start }.map { it.outcome }.fold(Streak(), Streak::then).best
  } ?: 0

  private fun shieldedMisses(inputs: Inputs, start: Long): Int = histories(inputs).sumOf { history ->
    var count = 0
    Streak.walk(history, inputs.today) { dated, streak ->
      if (dated.days.first >= start && dated.outcome == Outcome.MISSED && streak.shields > 0) count++
    }
    count
  }

  // The coins held after each fight settled and each purchase, day by day.
  private fun mostCoins(inputs: Inputs): Int {
    val moves = inputs.results.map { it.day to it.coins } + inputs.purchases.map { it.day to -it.price }
    val held = moves.sortedBy { it.first }.runningFold(0) { coins, (_, change) -> coins + change }
    return held.maxOrNull()?.coerceAtLeast(0) ?: 0
  }

  // Each month over since the one the game started in, against the month before: more of the musts kept.
  private fun monthsUp(inputs: Inputs, start: Long): Int {
    val rates = generateSequence(reportPeriod(ReportSpan.MONTH, start)) { reportPeriod(ReportSpan.MONTH, it.last + 1) }
      .takeWhile { it.last < inputs.today }
      .map { BrainReport.of(inputs.tracker, ReportSpan.MONTH, it.first, inputs.today, firstDayOfWeek = inputs.firstDayOfWeek)?.mustRate }
      .toList()
    return rates.zipWithNext().count { (before, after) -> before != null && after != null && after > before }
  }

  // Each week over since the game started whose days all ended with the bank at zero or more.
  private fun weeksOutOfDebt(inputs: Inputs, start: Long): Int {
    val first = reportPeriod(ReportSpan.WEEK, start, inputs.firstDayOfWeek).let { if (it.first < start) it.last + 1 else it.first }
    return generateSequence(first) { it + DAYS_IN_WEEK }
      .takeWhile { it + DAYS_IN_WEEK - 1 < inputs.today }
      .count { week ->
        val ends = (week until week + DAYS_IN_WEEK).mapNotNull { inputs.bankEnds[it] }
        ends.isNotEmpty() && ends.all { it >= 0 }
      }
  }

  private const val CLEAN_DAYS = 2
  private const val DAYS_IN_WEEK = 7
}
