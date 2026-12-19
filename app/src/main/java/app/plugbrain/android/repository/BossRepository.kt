package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getFight
import app.plugbrain.android.datastore.getFightResults
import app.plugbrain.android.datastore.getPurchases
import app.plugbrain.android.datastore.getWager
import app.plugbrain.android.datastore.settleFight
import app.plugbrain.android.datastore.startFight
import app.plugbrain.android.habits.boss.Arc
import app.plugbrain.android.habits.boss.Coins
import app.plugbrain.android.habits.boss.Draft
import app.plugbrain.android.habits.boss.Fight
import app.plugbrain.android.habits.boss.FightCodec
import app.plugbrain.android.habits.boss.FightGame
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.FightState
import app.plugbrain.android.habits.boss.Ladder
import app.plugbrain.android.habits.boss.LimitStake
import app.plugbrain.android.habits.boss.Offer
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import java.time.DayOfWeek
import kotlin.random.Random
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Where the boss game stands: a fight on, or none, and the [ladder] and [coins] either way, with the
 * buff or curse the last fight left while it lasts ([stake]). A fight over but not yet settled shows
 * as over, with the [result] it will settle to.
 */
sealed interface BossStatus {
  val ladder: Ladder
  val coins: Int
  val stake: LimitStake?

  /** The day it stands on. */
  val today: Long

  /** A fight on, as it stands today, with the app [wager]ed on it, if one was. */
  data class Fighting(
    val state: FightState,
    override val ladder: Ladder,
    override val coins: Int,
    override val stake: LimitStake? = null,
    val wager: String? = null,
  ) : BossStatus {
    override val today: Long get() = state.today
  }

  /** No fight on: the blocked apps are closed until the next boss is picked. [result] is the last fight's. */
  data class Between(
    val result: FightResult?,
    override val ladder: Ladder,
    override val coins: Int,
    override val stake: LimitStake? = null,
    override val today: Long = 0,
  ) : BossStatus
}

/**
 * The boss fights: the draft, the fight picked, and each fight settled once it's over, kept for the
 * ladder and the coins. A fight is worked out from the check marks every time, so it follows ticks,
 * unticks and late ticks until it's settled: the moment its boss falls, or the morning after its
 * last day.
 */
class BossRepository(
  private val dataStore: DataStore<Preferences>,
  private val tracker: TrackerRepository,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
  private val weekStart: () -> DayOfWeek = { firstDayOfWeek() },
  private val compute: CoroutineDispatcher = Dispatchers.Default,
) {
  private val mutex = Mutex()

  /** The game as it stands, following the check marks, the fights and what the shop took. */
  val status: Flow<BossStatus> =
    combine(tracker.tracker, dataStore.getFight(), dataStore.getFightResults(), dataStore.getPurchases(), dataStore.getWager()) {
        checks,
        fight,
        results,
        purchases,
        wager,
      ->
      val spent = Shop.spent(ShopCodec.decodePurchases(purchases))
      status(checks, FightCodec.decodeFight(fight), FightCodec.decodeResults(results), spent, clock.today()).let {
        if (it is BossStatus.Fighting) it.copy(wager = wager) else it
      }
    }.flowOn(compute)

  /** The draft between fights, the same all day until a fight is picked or settled. */
  suspend fun offers(): List<Offer> {
    val results = results()
    val today = clock.today()
    val game = withContext(compute) { FightGame(tracker.current(), weekStart()) }
    return Draft.offers(Ladder.of(results).rank, Arc.entries.toSet(), game.weakTags, Random(today * SEED_DAYS + results.size), results.lastOrNull())
  }

  /** The health [offer] would have over [days] from today, from the player's last four weeks. */
  suspend fun healthFor(offer: Offer, days: Int): Long =
    withContext(compute) { FightGame(tracker.current(), weekStart()).healthFor(offer.difficulty, clock.today(), days) }

  /**
   * Starts a fight against [offer] for [days] from today, unless one is on already, with [wager], an
   * app's package, closed all the next day if it's lost.
   */
  suspend fun pick(offer: Offer, days: Int, wager: String? = null) = mutex.withLock {
    if (FightCodec.decodeFight(dataStore.getFight().first()) != null) return@withLock
    val fight = withContext(compute) { Draft.fight(offer, clock.today(), days, FightGame(tracker.current(), weekStart())) }
    dataStore.startFight(FightCodec.encode(fight), fight.end, wager)
    journal.log(
      JournalEvent.FIGHT_STARTED,
      app = wager.orEmpty(),
      value = fight.health,
      detail = listOfNotNull(fight.bossId, fight.difficulty.name.lowercase(), "${fight.days}d", fight.weakTo).joinToString(" "),
    )
  }

  /**
   * Settles the fight on if it's over: its result is kept, and the blocked apps close until the next
   * pick. @return what it won or lost, to tell.
   */
  suspend fun settle(): List<GameEvent> = mutex.withLock {
    val fight = FightCodec.decodeFight(dataStore.getFight().first()) ?: return@withLock emptyList()
    val results = results()
    val state = withContext(compute) { FightGame(tracker.current(), weekStart()).state(fight, clock.today()) }
    val result = state.result(refund(fight, results)) ?: return@withLock emptyList()
    val after = results + result
    // A wager lost closes its app the day after the fight's last, the one it's settled on at the latest.
    val closed = dataStore.getWager().first()?.takeIf { !result.won }?.let { it to fight.end + 1 }
    dataStore.settleFight(FightCodec.encode(after), closed)
    journal.log(if (result.won) JournalEvent.FIGHT_WON else JournalEvent.FIGHT_LOST, value = result.coins.toLong(), detail = fight.bossId)
    val before = Ladder.of(results).level
    val now = Ladder.of(after).level
    if (now != before) journal.log(if (now > before) JournalEvent.LEVEL_UP else JournalEvent.LEVEL_DOWN, value = now.toLong())
    buildList {
      add(if (result.won) GameEvent.BossBeaten(fight.bossId, result.coins, result.daysToSpare) else GameEvent.BossEscaped(fight.bossId, result.coins))
      if (now > before) add(GameEvent.LevelUp(now))
      if (now < before) add(GameEvent.LevelDown(now))
    }
  }

  private suspend fun results(): List<FightResult> = FightCodec.decodeResults(dataStore.getFightResults().first())

  private fun status(checks: Tracker, fight: Fight?, results: List<FightResult>, spent: Int, today: Long): BossStatus {
    val ladder = Ladder.of(results)
    val coins = Coins.balance(0, results, spent)
    val state = fight?.let { FightGame(checks, weekStart()).state(it, today) }
    val pending = state?.result(refund(state.fight, results))
    return when {
      state != null && pending == null -> BossStatus.Fighting(state, ladder, coins + state.dayCoins, stakeOf(results, today))
      pending != null -> (results + pending).let {
        BossStatus.Between(pending, Ladder.of(it), Coins.balance(0, it, spent), stakeOf(it, today), today)
      }
      else -> BossStatus.Between(results.lastOrNull(), ladder, coins, stakeOf(results, today), today)
    }
  }

  // The buff or curse of the last fight, while it isn't over.
  private fun stakeOf(results: List<FightResult>, today: Long): LimitStake? = Stakes.limitStake(results)?.takeIf { it.daysLeft(today) > 0 }

  // A rematch won pays back the debt the boss left last time.
  private fun refund(fight: Fight, results: List<FightResult>): Int = if (fight.isRematch) Coins.debtLeftBy(fight.bossId, results) else 0

  private companion object {
    // Keeps each day's draft its own.
    const val SEED_DAYS = 1_000L
  }
}
