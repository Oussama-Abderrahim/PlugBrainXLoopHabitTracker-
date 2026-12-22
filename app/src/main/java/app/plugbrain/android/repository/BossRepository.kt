package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getFight
import app.plugbrain.android.datastore.getFightResults
import app.plugbrain.android.datastore.getGameStart
import app.plugbrain.android.datastore.getPurchases
import app.plugbrain.android.datastore.getRaid
import app.plugbrain.android.datastore.getWager
import app.plugbrain.android.datastore.setGameStart
import app.plugbrain.android.datastore.settleFight
import app.plugbrain.android.datastore.settleRaid
import app.plugbrain.android.datastore.startFight
import app.plugbrain.android.datastore.startRaid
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
import app.plugbrain.android.habits.boss.Raids
import app.plugbrain.android.habits.boss.Record
import app.plugbrain.android.habits.boss.Records
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.season.RamadanPack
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
import kotlinx.coroutines.flow.map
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

  /** The month's raid, as it stands; null when there's none. */
  val raid: FightState?

  /** A fight on, as it stands today, with the app [wager]ed on it, if one was. */
  data class Fighting(
    val state: FightState,
    override val ladder: Ladder,
    override val coins: Int,
    override val stake: LimitStake? = null,
    val wager: String? = null,
    override val raid: FightState? = null,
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
    override val raid: FightState? = null,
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

  /** The game as it stands, following the check marks, the fights, the raid and what the shop took. */
  val status: Flow<BossStatus> =
    combine(
      tracker.tracker,
      combine(dataStore.getFight(), dataStore.getWager(), dataStore.getRaid(), ::Triple),
      dataStore.getFightResults(),
      dataStore.getPurchases(),
    ) { checks, (fight, wager, raid), results, purchases ->
      val spent = Shop.spent(ShopCodec.decodePurchases(purchases))
      val game = FightGame(checks, weekStart())
      val today = clock.today()
      val raidState = FightCodec.decodeFight(raid)?.let { game.state(it, today) }
      when (val status = status(game, FightCodec.decodeFight(fight), FightCodec.decodeResults(results), spent, today)) {
        is BossStatus.Fighting -> status.copy(wager = wager, raid = raidState)
        is BossStatus.Between -> status.copy(raid = raidState)
      }
    }.flowOn(compute)

  /** Every fight and raid settled, in the order they ended. */
  val results: Flow<List<FightResult>> = dataStore.getFightResults().map(FightCodec::decodeResults)

  /** The day the game started, from which the records count: the first fight's first day. */
  val gameStart: Flow<Long?> =
    combine(dataStore.getGameStart(), dataStore.getFight(), dataStore.getFightResults()) { start, fight, results ->
      start ?: FightCodec.decodeFight(fight)?.start ?: FightCodec.decodeResults(results).minOfOrNull { it.day }
    }

  /**
   * The records, following the check marks, the fights and the shop; [journal] has the time bank
   * at the end of each day.
   */
  fun records(journal: suspend () -> List<JournalEntry>): Flow<List<Record>> =
    combine(tracker.tracker, results, dataStore.getPurchases(), gameStart, status) { checks, results, purchases, start, status ->
      val bankEnds = journal().filter { it.event == JournalEvent.BANK_END.code }.mapNotNull { entry -> entry.value?.let { entry.day to it.toInt() } }.toMap()
      Records.of(
        Records.Inputs(
          tracker = checks,
          results = results,
          purchases = ShopCodec.decodePurchases(purchases),
          bankEnds = bankEnds,
          gameStart = start,
          today = clock.today(),
          firstDayOfWeek = weekStart(),
          fight = (status as? BossStatus.Fighting)?.state,
        ),
      )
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
    if (gameStart.first() == null) dataStore.setGameStart(fight.start)
    dataStore.startFight(FightCodec.encode(fight), fight.end, wager)
    journal.log(
      JournalEvent.FIGHT_STARTED,
      app = wager.orEmpty(),
      value = fight.health,
      detail = listOfNotNull(fight.bossId, fight.difficulty.name.lowercase(), "${fight.days}d", fight.weakTo).joinToString(" "),
    )
  }

  /**
   * Settles the fight on if it's over, and the month's raid: their results are kept, and the blocked
   * apps close until the next pick. Starts the month's raid once the game has begun.
   * @return what they won or lost, to tell.
   */
  suspend fun settle(): List<GameEvent> = mutex.withLock {
    settleFight() + settleRaid() + listOfNotNull(startRaid())
  }

  private suspend fun settleFight(): List<GameEvent> {
    val fight = FightCodec.decodeFight(dataStore.getFight().first()) ?: return emptyList()
    val results = results()
    val checks = tracker.current()
    val state = withContext(compute) { FightGame(checks, weekStart()).state(fight, clock.today()) }
    return state.result(refund(fight, results))?.let { RamadanPack.coinsOf(it, checks.ramadanShift) }?.let { result ->
      val after = results + result
      if (dataStore.getGameStart().first() == null) dataStore.setGameStart(gameStart.first() ?: fight.start)
      // A wager lost closes its app the day after the fight's last, the one it's settled on at the latest.
      val closed = dataStore.getWager().first()?.takeIf { !result.won }?.let { it to fight.end + 1 }
      dataStore.settleFight(FightCodec.encode(after), closed)
      journal.log(if (result.won) JournalEvent.FIGHT_WON else JournalEvent.FIGHT_LOST, value = result.coins.toLong(), detail = fight.bossId)
      val outcome = if (result.won) GameEvent.BossBeaten(fight.bossId, result.coins, result.daysToSpare) else GameEvent.BossEscaped(fight.bossId, result.coins)
      listOf(outcome) + journal.levelChange(results, after)
    }.orEmpty()
  }

  // The raid, once its boss falls or its month ends.
  private suspend fun settleRaid(): List<GameEvent> {
    val raid = FightCodec.decodeFight(dataStore.getRaid().first()) ?: return emptyList()
    val results = results()
    val checks = tracker.current()
    val result = withContext(compute) { FightGame(checks, weekStart()).state(raid, clock.today()).raidResult() }?.let { RamadanPack.coinsOf(it, checks.ramadanShift) }
    return result?.let {
      val after = results + result
      dataStore.settleRaid(FightCodec.encode(after))
      journal.log(if (result.won) JournalEvent.RAID_WON else JournalEvent.RAID_LOST, value = result.coins.toLong(), detail = raid.bossId)
      listOf(if (result.won) GameEvent.RaidWon(raid.bossId, result.coins) else GameEvent.RaidLost(raid.bossId)) + journal.levelChange(results, after)
    }.orEmpty()
  }

  // The month's raid, once the game has begun, unless this month's is on or over already.
  private suspend fun startRaid(): GameEvent? {
    val results = results()
    val today = clock.today()
    val hasBegun = results.isNotEmpty() || dataStore.getFight().first() != null
    if (!hasBegun || dataStore.getRaid().first() != null || Raids.isSettled(results, today)) return null
    val raid = withContext(compute) {
      val game = FightGame(tracker.current(), weekStart())
      Raids.raid(today, Ladder.of(results).rank, isFirst = results.none { it.isRaid }, lastBossId = results.lastOrNull { it.isRaid }?.bossId, game)
    }
    dataStore.startRaid(FightCodec.encode(raid))
    journal.log(JournalEvent.RAID_STARTED, value = raid.health, detail = raid.bossId)
    return GameEvent.RaidStarted(raid.bossId)
  }

  private suspend fun results(): List<FightResult> = FightCodec.decodeResults(dataStore.getFightResults().first())

  private fun status(game: FightGame, fight: Fight?, results: List<FightResult>, spent: Int, today: Long): BossStatus {
    val ladder = Ladder.of(results)
    val coins = Coins.balance(0, results, spent)
    val state = fight?.let { game.state(it, today) }
    val pending = state?.result(refund(state.fight, results))
    return when {
      state != null && pending == null -> BossStatus.Fighting(state, ladder, coins + state.dayCoins, stakeOf(results, today))
      pending != null -> (results + pending).let {
        BossStatus.Between(pending, Ladder.of(it), Coins.balance(0, it, spent), stakeOf(it, today), today)
      }
      else -> BossStatus.Between(results.lastOrNull(), ladder, coins, stakeOf(results, today), today)
    }
  }

  private companion object {
    // Keeps each day's draft its own.
    const val SEED_DAYS = 1_000L
  }
}

// The buff or curse of the last fight, while it isn't over.
private fun stakeOf(results: List<FightResult>, today: Long): LimitStake? = Stakes.limitStake(results)?.takeIf { it.daysLeft(today) > 0 }

// A rematch won pays back the debt the boss left last time.
private fun refund(fight: Fight, results: List<FightResult>): Int = if (fight.isRematch) Coins.debtLeftBy(fight.bossId, results) else 0

// A level won or lost from [before] to [after], written down and told.
private suspend fun Journal.levelChange(before: List<FightResult>, after: List<FightResult>): List<GameEvent> {
  val was = Ladder.of(before).level
  val now = Ladder.of(after).level
  if (now != was) log(if (now > was) JournalEvent.LEVEL_UP else JournalEvent.LEVEL_DOWN, value = now.toLong())
  return listOfNotNull(GameEvent.LevelUp(now).takeIf { now > was }, GameEvent.LevelDown(now).takeIf { now < was })
}
