package app.plugbrain.android.ui.shop

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.Shop
import app.plugbrain.android.habits.boss.Treat
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.ShopRepository
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A habit or an app to pick, for a pass or a wager: its [id] (a habit id or a package), [name], and the [shields] a habit holds. */
data class PassChoice(val id: String, val name: String, val shields: Int = 0)

/** Why a pass can't be bought now, besides the coins. */
enum class PassBlock {
  /** Every habit holds the most shields it can. */
  ALL_SHIELDED,

  /** No must is still due today. */
  NOTHING_TO_SKIP,

  /** Tonight's free night is bought already. */
  FREE_NIGHT_TAKEN,

  /** Too late tonight for a free night. */
  TOO_LATE,

  /** No app is blocked. */
  NO_APPS,

  /** Tomorrow is a double bank day already. */
  DOUBLE_BANK_TAKEN,
}

/** A pass on sale: [choices] for one that goes to a habit or an app, and what stops it, if anything. */
data class PassOffer(
  val pass: Pass,
  val choices: List<PassChoice> = emptyList(),
  val block: PassBlock? = null,
)

/**
 * The shop: the [coins] held and the time bank's [bankMinutes], the [passes] and [treats] on sale,
 * and what was [bought], newest first, with [names] for what passes went to.
 */
data class ShopState(
  val coins: Int,
  val bankMinutes: Int,
  val passes: List<PassOffer>,
  val treats: List<Treat>,
  val bought: List<Purchase>,
  val names: Map<String, String> = emptyMap(),
  val today: Long = 0,
) {
  val isOpen: Boolean get() = Shop.isOpen(coins, bankMinutes)

  fun canPay(price: Int): Boolean = Shop.canPay(price, coins, bankMinutes)
}

/** What a purchase came to: bought, or not, with the treat's name or the pass. */
sealed interface ShopEvent {
  data class Bought(val pass: Pass?, val name: String) : ShopEvent

  data object Failed : ShopEvent
}

/**
 * The shop's screen: what can be bought now, and buying it. [blockedApps] are the apps a free night
 * can go to, with their names.
 */
class ShopViewModel(
  private val shop: ShopRepository,
  boss: BossRepository,
  timeBank: TimeBankAccess,
  tracker: TrackerRepository,
  private val clock: Clock,
  blockedApps: Flow<List<PassChoice>>,
  compute: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
  val state: StateFlow<ShopState?> = combine(
    combine(boss.status, timeBank.balance(), ::Pair),
    shop.menu,
    shop.purchases,
    tracker.tracker,
    blockedApps,
  ) { (status, bank), menu, purchases, checks, apps ->
    val today = clock.today()
    val weekStart = firstDayOfWeek()
    val habitNames = checks.activeHabits.associate { it.id to it.name.trim() }
    val shields = Shop.shieldable(checks, today, weekStart).map { (id, held) -> PassChoice(id, habitNames[id] ?: id, held) }
    val skips = Shop.skippable(checks, today, weekStart).map { PassChoice(it, habitNames[it] ?: it) }
    ShopState(
      coins = status.coins,
      bankMinutes = bank,
      passes = listOf(
        PassOffer(Pass.SHIELD, shields, PassBlock.ALL_SHIELDED.takeIf { shields.isEmpty() }),
        PassOffer(Pass.SKIP, skips, PassBlock.NOTHING_TO_SKIP.takeIf { skips.isEmpty() }),
        PassOffer(
          Pass.FREE_NIGHT,
          apps,
          when {
            apps.isEmpty() -> PassBlock.NO_APPS
            purchases.any { it.pass == Pass.FREE_NIGHT && it.day == today } -> PassBlock.FREE_NIGHT_TAKEN
            !Shop.canBuyFreeNight(purchases, today, shop.timeNow()) -> PassBlock.TOO_LATE
            else -> null
          },
        ),
        PassOffer(Pass.DOUBLE_BANK, block = PassBlock.DOUBLE_BANK_TAKEN.takeIf { !Shop.canBuyDoubleBank(purchases, today) }),
      ),
      treats = menu,
      bought = purchases.takeLast(HISTORY).reversed(),
      names = habitNames + apps.associate { it.id to it.name },
      today = today,
    )
  }.flowOn(compute).stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), null)

  private val events = Channel<ShopEvent>(Channel.BUFFERED)

  /** What each purchase came to, to tell once. */
  val bought: Flow<ShopEvent> = events.receiveAsFlow()

  fun buyTreat(treat: Treat) = tell(null, treat.name) { shop.buyTreat(treat) }

  /** Buys [pass], for [target], a habit or an app, when it goes to one. */
  fun buyPass(pass: Pass, target: String?) = tell(pass, "") {
    when (pass) {
      Pass.SHIELD -> target != null && shop.buyShield(target)
      Pass.SKIP -> target != null && shop.buySkip(target)
      Pass.FREE_NIGHT -> target != null && shop.buyFreeNight(target)
      Pass.DOUBLE_BANK -> shop.buyDoubleBank()
    }
  }

  fun saveMenu(treats: List<Treat>) {
    viewModelScope.launch { shop.setMenu(treats) }
  }

  private fun tell(pass: Pass?, name: String, buy: suspend () -> Boolean) {
    viewModelScope.launch { events.send(if (buy()) ShopEvent.Bought(pass, name) else ShopEvent.Failed) }
  }

  private companion object {
    const val SUBSCRIBED_MILLIS = 5_000L
    const val HISTORY = 10
  }
}
