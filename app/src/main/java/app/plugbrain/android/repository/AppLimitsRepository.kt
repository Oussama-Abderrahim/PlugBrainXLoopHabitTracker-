package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.blocking.BlockingState
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.blocking.UsageLimit
import app.plugbrain.android.datastore.carryIntoTimeBank
import app.plugbrain.android.datastore.depositToTimeBank
import app.plugbrain.android.datastore.getPurchases
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.datastore.setAppUnlocks
import app.plugbrain.android.datastore.takeBackFromTimeBank
import app.plugbrain.android.datastore.withdrawFromTimeBank
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The day's time bank as the gate uses it: habits fill it, apps past their limit spend it. */
interface TimeBankAccess {
  /** Minutes banked today. */
  fun balance(): Flow<Int>

  /** What a habit's [minutes] of reward bank today: twice on a double bank day bought in the shop. */
  suspend fun reward(minutes: Int): Int = minutes

  /** Whether today is a double bank day. */
  fun isDoubleBank(): Flow<Boolean> = flowOf(false)

  /** Adds [minutes], earned by finishing a habit, to today's bank. */
  suspend fun deposit(minutes: Int)

  /** Takes [minutes] back from today's bank, for a habit unticked: below zero if they were spent. */
  suspend fun takeBack(minutes: Int)

  /**
   * Moves [minutes] for missed habits: below zero takes them, and the bank owes what it hasn't got;
   * above zero gives them back. The misses write it in the journal.
   */
  suspend fun forMisses(minutes: Int)

  /** As [forMisses], for musts missed before today: they count in what today started owing, which cuts its limits. */
  suspend fun forPastMisses(minutes: Int) = forMisses(minutes)

  /**
   * Moves [minutes] from today's bank to [packageName]'s allowance for today.
   * @return false, changing nothing, when the bank doesn't have them, the app has no limit, or a
   * lost wager closed it all day.
   */
  suspend fun spendOn(packageName: String, minutes: Int): Boolean

  /**
   * Charges what [packageName] was used today past its allowance, when the gate didn't stop it (Android
   * held the service back): taken from today's bank, below zero when it hasn't got them. Only once.
   * @return the minutes charged; 0 when the app wasn't past its allowance.
   */
  suspend fun chargeOverdue(packageName: String): Int
}

/** Each blocked app's limit, today's unlocks and time bank, and the state the blocking rules read. */
class AppLimitsRepository(
  private val dataStore: DataStore<Preferences>,
  private val usageLimit: UsageLimit,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
) : TimeBankAccess {
  private val mutex = Mutex()

  /**
   * The blocking rules' state for [now], from the saved limits and unlocks, the boss fight on, and
   * what fights and the shop do to the limits.
   */
  fun blockingState(now: () -> Long = clock::now): Flow<BlockingState> = dataStore.blockingInputs().map { it.stateAt(now(), clock) }

  override fun balance(): Flow<Int> = dataStore.getTimeBank().map { it?.balance(clock.today()) ?: 0 }

  override suspend fun reward(minutes: Int): Int = Stakes.reward(minutes, ShopCodec.decodePurchases(dataStore.getPurchases().first()), clock.today())

  override fun isDoubleBank(): Flow<Boolean> = dataStore.getPurchases().map { Stakes.isDoubleBank(ShopCodec.decodePurchases(it), clock.today()) }

  override suspend fun deposit(minutes: Int) {
    dataStore.depositToTimeBank(clock.today(), minutes)
    journal.log(JournalEvent.BANK_DEPOSIT, value = minutes.toLong())
  }

  override suspend fun takeBack(minutes: Int) {
    dataStore.takeBackFromTimeBank(clock.today(), minutes)
    journal.log(JournalEvent.BANK_TAKE_BACK, value = minutes.toLong())
  }

  override suspend fun forMisses(minutes: Int) {
    dataStore.depositToTimeBank(clock.today(), minutes)
  }

  override suspend fun forPastMisses(minutes: Int) {
    dataStore.carryIntoTimeBank(clock.today(), minutes)
  }

  override suspend fun spendOn(packageName: String, minutes: Int): Boolean = mutex.withLock {
    // The overdue first, or the minutes given would count from now and forgive it.
    charge(packageName)
    val now = clock.now()
    val state = blockingState { now }.first()
    val limit = state.limits[packageName]?.takeIf { packageName !in state.closedApps }
    val spent = limit != null && dataStore.withdrawFromTimeBank(state.today, minutes)
    if (spent) {
      val used = usageLimit.usedMinutesToday(packageName, state, now)
      dataStore.setAppUnlocks(packageName, LimitRules.allocate(limit, state.unlocks[packageName], state.today, used, minutes))
      journal.log(JournalEvent.BANK_SPENT, app = packageName, value = minutes.toLong())
    }
    spent
  }

  override suspend fun chargeOverdue(packageName: String): Int = mutex.withLock { charge(packageName) }

  /** Charges every blocked app's overdue ([chargeOverdue]): the minutes of each app charged. */
  suspend fun chargeAllOverdue(): Map<String, Int> = mutex.withLock {
    blockingState().first().limits.keys.associateWith { charge(it) }.filterValues { it > 0 }
  }

  /**
   * Starts [packageName]'s limit now it's blocked: today's use so far is allowed, so only what
   * comes after is ever charged.
   */
  suspend fun startLimit(packageName: String): Unit = mutex.withLock {
    val now = clock.now()
    val state = blockingState { now }.first()
    val limit = state.limits[packageName] ?: return@withLock
    val unlocks = state.unlocks[packageName]
    val used = usageLimit.usedMinutesToday(packageName, state, now)
    if (used > LimitRules.allowedMinutes(limit, unlocks, state.today)) {
      dataStore.setAppUnlocks(packageName, LimitRules.overduePaid(limit, unlocks, state.today, used))
    }
  }

  // Under the mutex, so two looks at once can't charge the same minutes twice. Between boss fights
  // there's no allowance to go past, so nothing is overdue; nor on a day a lost wager closed the app.
  private suspend fun charge(packageName: String): Int {
    val now = clock.now()
    val state = blockingState { now }.first()
    val limit = state.limits[packageName]?.takeIf { state.isFightOn && packageName !in state.closedApps } ?: return 0
    val unlocks = state.unlocks[packageName]
    val used = usageLimit.usedMinutesToday(packageName, state, now)
    val overdue = LimitRules.overdueMinutes(limit, unlocks, state.today, used).toInt()
    if (overdue > 0) {
      // The allowance first: stopped in between, the minutes go uncharged rather than charged twice.
      dataStore.setAppUnlocks(packageName, LimitRules.overduePaid(limit, unlocks, state.today, used))
      dataStore.takeBackFromTimeBank(state.today, overdue)
      journal.log(JournalEvent.OVERUSE_CHARGED, app = packageName, value = overdue.toLong())
    }
    return overdue
  }
}
