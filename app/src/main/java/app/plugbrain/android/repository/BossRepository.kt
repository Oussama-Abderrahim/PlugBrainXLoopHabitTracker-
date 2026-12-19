package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getFight
import app.plugbrain.android.datastore.getFightResults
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
import app.plugbrain.android.habits.boss.Offer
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
 * Where the boss game stands: a fight on, or none, and the [ladder] and [coins] either way. A fight
 * over but not yet settled shows as over, with the [result] it will settle to.
 */
sealed interface BossStatus {
  val ladder: Ladder
  val coins: Int

  /** A fight on, as it stands today. */
  data class Fighting(val state: FightState, override val ladder: Ladder, override val coins: Int) : BossStatus

  /** No fight on: the blocked apps are closed until the next boss is picked. [result] is the last fight's. */
  data class Between(val result: FightResult?, override val ladder: Ladder, override val coins: Int) : BossStatus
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

  /** The game as it stands, following the check marks and the fights. */
  val status: Flow<BossStatus> =
    combine(tracker.tracker, dataStore.getFight(), dataStore.getFightResults()) { checks, fight, results ->
      status(checks, FightCodec.decodeFight(fight), FightCodec.decodeResults(results), clock.today())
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

  /** Starts a fight against [offer] for [days] from today, unless one is on already. */
  suspend fun pick(offer: Offer, days: Int) = mutex.withLock {
    if (FightCodec.decodeFight(dataStore.getFight().first()) != null) return@withLock
    val fight = withContext(compute) { Draft.fight(offer, clock.today(), days, FightGame(tracker.current(), weekStart())) }
    dataStore.startFight(FightCodec.encode(fight), fight.end)
    journal.log(
      JournalEvent.FIGHT_STARTED,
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
    dataStore.settleFight(FightCodec.encode(after))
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

  private fun status(checks: Tracker, fight: Fight?, results: List<FightResult>, today: Long): BossStatus {
    val ladder = Ladder.of(results)
    val coins = Coins.balance(0, results, spent = 0)
    val state = fight?.let { FightGame(checks, weekStart()).state(it, today) }
    val pending = state?.result(refund(state.fight, results))
    return when {
      state != null && pending == null -> BossStatus.Fighting(state, ladder, coins + state.dayCoins)
      pending != null -> (results + pending).let { BossStatus.Between(pending, Ladder.of(it), Coins.balance(0, it, spent = 0)) }
      else -> BossStatus.Between(results.lastOrNull(), ladder, coins)
    }
  }

  // A rematch won pays back the debt the boss left last time.
  private fun refund(fight: Fight, results: List<FightResult>): Int = if (fight.isRematch) Coins.debtLeftBy(fight.bossId, results) else 0

  private companion object {
    // Keeps each day's draft its own.
    const val SEED_DAYS = 1_000L
  }
}
