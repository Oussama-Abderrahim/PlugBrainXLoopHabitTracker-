package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.habits.game.GameDay
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Outcome
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek

/**
 * The fight, worked out from the check marks like the XP, so an untick takes its hit back:
 *
 * - **Hits**: every habit done hits for its XP ([BrainGame.xpOf]); one of the tag the boss is weak
 *   to hits twice.
 * - **Critical**: a row cleared hits for its row XP twice.
 * - **Ultimate**: a perfect day hits for its XP twice, and the boss can't heal the next day.
 * - **Heals**: a must due day by day and missed gives the boss back its XP once the day is over,
 *   unless a shield took the miss. A late tick, taken as done in time, takes the heal back.
 *
 * The boss never heals above the health it started with, and the fight is won the day it reaches zero.
 */
class FightGame(
  tracker: Tracker,
  firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  private val game = BrainGame(tracker, firstDayOfWeek)
  private val histories = tracker.habits.filterNot { it.isNumerical }.associate { it.id to HabitHistory(tracker, it.id, firstDayOfWeek) }
  private val xp = histories.keys.associateWith { BrainGame.xpOf(tracker.setup(it)) }
  private val categories = tracker.habits.associate { it.id to it.category.trim() }
  private val musts = tracker.activeHabits.filter { !it.isNumerical && tracker.setup(it.id)?.isBonus != true }

  // Only musts due day by day are missed on a day; those counted in weeks or months aren't.
  private val dailyMusts = musts.map { it.id }.filter { histories.getValue(it).schedule.kind in DAY_BY_DAY }

  // The first day anything was ticked: days before it say nothing about the player.
  private val historyStart = histories.values.mapNotNull { it.start }.minOrNull()

  /** The tags of the musts, any of which a boss can be weak to. */
  val weakTags: List<String> = musts.mapNotNull { categories[it.id]?.takeIf(String::isNotEmpty) }.distinct().sorted()

  /** How [fight] stands on [today]: each day so far, the boss's health, and the outcome. */
  fun state(fight: Fight, today: Long): FightState {
    val shielded = dailyMusts.associateWith { shieldedMisses(it, today) }
    val days = mutableListOf<FightDay>()
    var health = fight.health
    var defeatedOn: Long? = null
    var isStaggered = false
    for (day in fight.start..minOf(fight.end, today)) {
      val fightDay = day(day, today, fight.weakTo, isStaggered, shielded)
      days += fightDay
      health -= fightDay.damage
      if (health <= 0) {
        health = 0
        defeatedOn = day
        break
      }
      health = minOf(fight.health, health + fightDay.heals)
      isStaggered = fightDay.isPerfect
    }
    val outcome = when {
      defeatedOn != null -> FightOutcome.WON
      today > fight.end -> FightOutcome.LOST
      else -> FightOutcome.ONGOING
    }
    return FightState(fight, days, health, defeatedOn, outcome, today)
  }

  /**
   * The damage of an average day over the [AVERAGE_DAYS] before [before], without weak spots or
   * heals; [DEFAULT_DAILY_DAMAGE] before there's any history, and never under [MIN_DAILY_DAMAGE].
   */
  fun averageDamage(before: Long): Long {
    val days = historyStart?.let { (maxOf(it, before - AVERAGE_DAYS) until before).toList() }.orEmpty()
    return if (days.isEmpty()) DEFAULT_DAILY_DAMAGE else maxOf(MIN_DAILY_DAMAGE, days.sumOf { baseDamage(game.day(it)).toLong() } / days.size)
  }

  /** A boss's health for a fight of [days] from [start] at [difficulty], to the nearest [HEALTH_STEP]. */
  fun healthFor(difficulty: Difficulty, start: Long, days: Int): Long = healthFor(difficulty.healthPercent, start, days)

  /** A boss's health for [days] from [start] at [percent] of an average day's damage, to the nearest [HEALTH_STEP]. */
  fun healthFor(percent: Int, start: Long, days: Int): Long {
    val health = averageDamage(start) * days * percent / PERCENT
    return maxOf(HEALTH_STEP, (health + HEALTH_STEP / 2) / HEALTH_STEP * HEALTH_STEP)
  }

  private fun day(day: Long, today: Long, weakTo: String?, isStaggered: Boolean, shielded: Map<String, Set<Long>>): FightDay {
    val game = game.day(day)
    val hits = buildList {
      addAll(done(day, weakTo))
      game.fullRows.forEach { add(Hit.Critical(it, it.xp * 2)) }
      if (game.isPerfect) add(Hit.Ultimate(BrainGame.PERFECT_DAY_XP * 2))
      // A miss is a miss once its day is over.
      if (day < today) addAll(misses(day, isStaggered, shielded))
    }
    return FightDay(day, hits, game.isPerfect)
  }

  private fun done(day: Long, weakTo: String?): List<Hit> = histories.filterValues { it.isDone(day) }.keys.map { id ->
    val isWeakSpot = weakTo != null && categories[id] == weakTo
    val amount = xp.getValue(id)
    Hit.Done(id, if (isWeakSpot) amount * 2 else amount, isWeakSpot)
  }

  private fun misses(day: Long, isStaggered: Boolean, shielded: Map<String, Set<Long>>): List<Hit> =
    dailyMusts.filter { histories.getValue(it).state(day) == DueState.DUE }.map { id ->
      when {
        isStaggered -> Hit.Blocked(id, Hit.Blocked.Reason.STAGGERED)
        day in shielded[id].orEmpty() -> Hit.Blocked(id, Hit.Blocked.Reason.SHIELD)
        else -> Hit.Heal(id, xp.getValue(id))
      }
    }

  // The days a shield took [habitId]'s miss: missed while its streak held a shield, earned or bought.
  private fun shieldedMisses(habitId: String, today: Long): Set<Long> {
    val days = mutableSetOf<Long>()
    Streak.walk(histories.getValue(habitId), today) { dated, streak ->
      if (dated.outcome == Outcome.MISSED && streak.shields > 0) days += dated.days.first
    }
    return days
  }

  private fun baseDamage(day: GameDay): Int =
    day.tickXp + day.fullRows.sumOf { it.xp * 2 } + if (day.isPerfect) BrainGame.PERFECT_DAY_XP * 2 else 0

  companion object {
    const val AVERAGE_DAYS = 28
    const val DEFAULT_DAILY_DAMAGE = 1_000L
    const val MIN_DAILY_DAMAGE = 300L
    const val HEALTH_STEP = 50L
    private const val PERCENT = 100
    private val DAY_BY_DAY = setOf(HabitSchedule.Kind.DAILY, HabitSchedule.Kind.WEEKDAYS)
  }
}

/** Something that hit the boss on a day, healed it, or would have. */
sealed interface Hit {
  val amount: Int

  /** A habit done, twice as hard on the boss's weak spot. */
  data class Done(val habitId: String, override val amount: Int, val isWeakSpot: Boolean) : Hit

  /** A row cleared. */
  data class Critical(val row: FullRow, override val amount: Int) : Hit

  /** A perfect day. */
  data class Ultimate(override val amount: Int) : Hit

  /** A must missed, giving the boss back its XP. */
  data class Heal(val habitId: String, override val amount: Int) : Hit

  /** A must missed that didn't heal the boss, and why. */
  data class Blocked(val habitId: String, val reason: Reason) : Hit {
    override val amount: Int get() = 0

    enum class Reason { SHIELD, STAGGERED }
  }
}

/** One day of a fight: everything that hit or healed the boss, and whether the day was perfect. */
data class FightDay(
  val day: Long,
  val hits: List<Hit>,
  val isPerfect: Boolean,
) {
  val damage: Int get() = hits.filterNot { it is Hit.Heal }.sumOf { it.amount }
  val heals: Int get() = hits.filterIsInstance<Hit.Heal>().sumOf { it.amount }

  /** The coins its rows cleared and its perfect day bring. */
  val coins: Int get() = hits.count { it is Hit.Critical } * Coins.PER_ROW + if (isPerfect) Coins.PER_PERFECT_DAY else 0
}

/**
 * A fight on [today]: its [days] so far, the boss's [healthLeft], the day it was [defeatedOn] if it
 * was, and the [outcome].
 */
data class FightState(
  val fight: Fight,
  val days: List<FightDay>,
  val healthLeft: Long,
  val defeatedOn: Long?,
  val outcome: FightOutcome,
  val today: Long,
) {
  /** The fight's days left, today included, while it's on. */
  val daysLeft: Int get() = if (outcome == FightOutcome.ONGOING) (fight.end - today + 1).toInt() else 0

  /** The days a won fight had left after the boss fell. */
  val daysToSpare: Int get() = defeatedOn?.let { (fight.end - it).toInt() } ?: 0

  /** The coins the fight's rows and perfect days brought so far. */
  val dayCoins: Int get() = days.sumOf { it.coins }

  /** The habits done that hit the boss's weak spot so far. */
  val weakHits: Int get() = days.sumOf { day -> day.hits.count { it is Hit.Done && it.isWeakSpot } }

  /**
   * The fight settled, once it's over, with its [dayCoins]: the prize, and any [refund] of the debt
   * this boss left last time, when won; when lost, the share of the prize the boss still had in
   * health, as a debt.
   */
  fun result(refund: Int = 0): FightResult? = when (outcome) {
    FightOutcome.ONGOING -> null
    FightOutcome.WON -> FightResult(
      fight.bossId,
      fight.difficulty,
      won = true,
      day = defeatedOn ?: fight.end,
      coins = fight.prize + refund + dayCoins,
      daysToSpare = daysToSpare,
      isRematch = fight.isRematch,
      weakHits = weakHits,
    )
    FightOutcome.LOST -> FightResult(
      fight.bossId,
      fight.difficulty,
      won = false,
      day = fight.end,
      coins = dayCoins - Coins.debt(fight.prize, healthLeft, fight.health),
      isRematch = fight.isRematch,
      weakHits = weakHits,
    )
  }

  /**
   * The raid settled, once it's over: its prize when won, nothing when lost. Rows and perfect days
   * pay in the fights, not twice here.
   */
  fun raidResult(): FightResult? = when (outcome) {
    FightOutcome.ONGOING -> null
    FightOutcome.WON -> FightResult(fight.bossId, fight.difficulty, won = true, day = defeatedOn ?: fight.end, coins = fight.prize, daysToSpare, isRaid = true)
    FightOutcome.LOST -> FightResult(fight.bossId, fight.difficulty, won = false, day = fight.end, coins = 0, isRaid = true)
  }
}
