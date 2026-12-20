package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.addPurchase
import app.plugbrain.android.datastore.getPurchases
import app.plugbrain.android.datastore.getShopMenu
import app.plugbrain.android.datastore.setShopMenu
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.boss.Treat
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.withShield
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The shop: coins spent on treats, on honor, or on passes the app applies itself. Everything bought
 * is kept, and takes its price off the coins for good. Nothing is sold while the coins or the time
 * bank owe ([Shop.isOpen]), or for more coins than there are; but a pass that saves a must just
 * missed can be bought while the only debt is the one that miss left ([missedMinutes]).
 */
class ShopRepository(
  private val dataStore: DataStore<Preferences>,
  private val boss: BossRepository,
  private val timeBank: TimeBankAccess,
  private val tracker: TrackerRepository,
  private val ticks: HabitTicks,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
  private val weekStart: () -> DayOfWeek = { firstDayOfWeek() },
  private val zone: () -> ZoneId = { ZoneId.systemDefault() },
  private val missedMinutes: suspend (habitId: String, day: Long) -> Int = { _, _ -> 0 },
) {
  private val mutex = Mutex()

  /** The treats on the menu. */
  val menu: Flow<List<Treat>> = dataStore.getShopMenu().map(ShopCodec::decodeMenu)

  /** Everything bought, oldest first. */
  val purchases: Flow<List<Purchase>> = dataStore.getPurchases().map(ShopCodec::decodePurchases)

  /** Buys [treat], on honor. @return whether it was bought. */
  suspend fun buyTreat(treat: Treat): Boolean = buy(Purchase(clock.today(), treat.price, name = treat.name))

  /** Buys a shield for [habitId]'s streak, unless it holds the most it can. @return whether it was bought. */
  suspend fun buyShield(habitId: String): Boolean {
    val today = clock.today()
    if (habitId !in Shop.shieldable(tracker.current(), today, weekStart())) return false
    return buy(Purchase(today, Pass.SHIELD.price, Pass.SHIELD, habitId), missedMinutes(habitId, today)) {
      tracker.update { it.withShield(habitId, today) }
    }
  }

  /**
   * Buys a skip of [habitId] on [day], a must still due, or missed: today, or yesterday for a time of
   * day that ended in the night. @return whether it was bought.
   */
  suspend fun buySkip(habitId: String, day: Long = clock.today()): Boolean {
    val today = clock.today()
    if (day !in today - 1..today || habitId !in Shop.skippable(tracker.current(), day, weekStart())) return false
    return buy(Purchase(today, Pass.SKIP.price, Pass.SKIP, habitId), missedMinutes(habitId, day)) { ticks.skip(habitId, day, SOURCE) }
  }

  /** Buys tonight's free night for [packageName]. @return whether it was bought. */
  suspend fun buyFreeNight(packageName: String): Boolean {
    val today = clock.today()
    if (!Shop.canBuyFreeNight(purchases.first(), today, timeNow())) return false
    return buy(Purchase(today, Pass.FREE_NIGHT.price, Pass.FREE_NIGHT, packageName))
  }

  /** Buys a double bank day for tomorrow. @return whether it was bought. */
  suspend fun buyDoubleBank(): Boolean {
    val today = clock.today()
    if (!Shop.canBuyDoubleBank(purchases.first(), today)) return false
    return buy(Purchase(today, Pass.DOUBLE_BANK.price, Pass.DOUBLE_BANK))
  }

  /** Saves [treats] as the menu. */
  suspend fun setMenu(treats: List<Treat>) {
    dataStore.setShopMenu(ShopCodec.encodeMenu(treats))
    journal.log(JournalEvent.MENU_CHANGED, value = treats.size.toLong())
  }

  /** The time of day now, for the free night's last call. */
  fun timeNow(): LocalTime = Instant.ofEpochMilli(clock.now()).atZone(zone()).toLocalTime()

  // Under the mutex, so two taps can't spend the same coins twice: paid, written down, then applied.
  // [owedByMiss] is the bank's debt a pass saving a miss may leave aside.
  private suspend fun buy(purchase: Purchase, owedByMiss: Int = 0, apply: suspend () -> Unit = {}): Boolean = mutex.withLock {
    val coins = boss.status.first().coins
    if (!Shop.canPay(purchase.price, coins, timeBank.balance().first() + owedByMiss)) return@withLock false
    dataStore.addPurchase(ShopCodec.encodePurchases(listOf(purchase)))
    apply()
    val habit = purchase.target.takeIf { purchase.pass == Pass.SHIELD || purchase.pass == Pass.SKIP }
    journal.log(
      JournalEvent.BOUGHT,
      habit = habit.orEmpty(),
      app = purchase.target.takeIf { purchase.pass == Pass.FREE_NIGHT }.orEmpty(),
      value = purchase.price.toLong(),
      detail = purchase.pass?.name?.lowercase() ?: purchase.name,
    )
    true
  }

  private companion object {
    const val SOURCE = "shop"
  }
}
