package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * What coins buy. Treats are on the player's honor: the app takes the coins and writes it down, and
 * the coffee is theirs to go and get. Passes are applied by the app itself. The shop is closed while
 * the player owes, coins or the time bank's minutes.
 */
object Shop {
  /** The treats on the menu until the player changes it. */
  val FIRST_MENU: List<Treat> = listOf(
    Treat("☕ Coffee out", 80),
    Treat("🍰 Sweet treat", 120),
    Treat("🎬 Movie night", 250),
    Treat("🎮 Gaming evening, 2 hours", 300),
    Treat("🍔 Cheat meal", 400),
    Treat("📚 New book", 500),
    Treat("🚆 Day trip", 1_200),
    Treat("🕹️ New game", 1_500),
  )

  /** Whether the shop is open with [coins] held and [bankMinutes] in the time bank: not while either owes. */
  fun isOpen(coins: Int, bankMinutes: Int): Boolean = coins >= 0 && bankMinutes >= 0

  /** Whether [price] can be paid with [coins], the shop open. */
  fun canPay(price: Int, coins: Int, bankMinutes: Int): Boolean = isOpen(coins, bankMinutes) && price <= coins

  /** The coins [purchases] took. */
  fun spent(purchases: List<Purchase>): Int = purchases.sumOf { it.price }

  /** The last time of day a free night can be bought: an hour before it ends. */
  val FREE_NIGHT_LAST_CALL: LocalTime = Stakes.FREE_NIGHT_UNTIL.minusHours(1)

  /** Whether a free night can still be bought on [today] at [time]: one a night, until [FREE_NIGHT_LAST_CALL]. */
  fun canBuyFreeNight(purchases: List<Purchase>, today: Long, time: LocalTime): Boolean =
    time < FREE_NIGHT_LAST_CALL && purchases.none { it.pass == Pass.FREE_NIGHT && it.day == today }

  /** Whether a double bank day can be bought on [today], for tomorrow: one a day. */
  fun canBuyDoubleBank(purchases: List<Purchase>, today: Long): Boolean =
    purchases.none { it.pass == Pass.DOUBLE_BANK && it.day == today }

  /** The habits a shield can go to on [today], with the shields each holds: those under the most a streak holds. */
  fun shieldable(tracker: Tracker, today: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): Map<String, Int> =
    tracker.activeHabits.filterNot { it.isNumerical }
      .associate { it.id to Streak.of(HabitHistory(tracker, it.id, firstDayOfWeek), today).shields }
      .filterValues { it < Streak.MAX_SHIELDS }

  /** The musts a skip pass can excuse on [today]: due, and neither done nor skipped yet. */
  fun skippable(tracker: Tracker, today: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): List<String> =
    tracker.activeHabits
      .filter { !it.isNumerical && tracker.setup(it.id)?.isBonus != true }
      .filter { HabitHistory(tracker, it.id, firstDayOfWeek).state(today) == DueState.DUE }
      .filter { tracker.value(it.id, today).let { value -> !Checkmark.isYes(value) && value != Checkmark.SKIP } }
      .map { it.id }
}

/** A treat on the menu, bought on honor: [name] and its [price] in coins. */
data class Treat(val name: String, val price: Int) {
  init {
    require(price > 0) { "A treat costs something, got $price" }
  }
}

/**
 * The passes the app applies itself, at [price] coins:
 * - [SHIELD]: one more shield on a habit's streak, up to the most it can hold.
 * - [SKIP]: a must skipped today: no miss, no minutes taken, the streak kept.
 * - [FREE_NIGHT]: one blocked app unlimited tonight, from [Stakes.FREE_NIGHT_FROM] to [Stakes.FREE_NIGHT_UNTIL].
 * - [DOUBLE_BANK]: tomorrow, habits bank twice their reward.
 */
enum class Pass(val price: Int) {
  SHIELD(120),
  SKIP(150),
  FREE_NIGHT(200),
  DOUBLE_BANK(250),
}

/**
 * Something bought on [day] for [price] coins: a [pass], with what it's for ([target], a habit id or
 * an app's package), or a treat named [name].
 */
data class Purchase(
  val day: Long,
  val price: Int,
  val pass: Pass? = null,
  val target: String? = null,
  val name: String = "",
)

/**
 * The shop's purchases and menu as text, one per line. A purchase is
 * `day;price;PASS or TREAT;target;name`, a treat `price;name`; the name comes last, so it can hold
 * anything but a line break. Lines that can't be read are left out.
 */
object ShopCodec {
  private const val TREAT = "TREAT"
  private const val PURCHASE_FIELDS = 5

  fun encodePurchases(purchases: List<Purchase>): String =
    purchases.joinToString("\n") { listOf(it.day, it.price, it.pass?.name ?: TREAT, it.target.orEmpty(), it.name.oneLine()).joinToString(";") }

  fun decodePurchases(text: String?): List<Purchase> = text.orEmpty().lines().mapNotNull(::purchaseOf)

  fun encodeMenu(treats: List<Treat>): String = treats.joinToString("\n") { "${it.price};${it.name.oneLine()}" }

  /** The menu saved, or the [Shop.FIRST_MENU] when none was. */
  fun decodeMenu(text: String?): List<Treat> = text?.lines()?.mapNotNull(::treatOf) ?: Shop.FIRST_MENU

  @Suppress("MagicNumber") // The fields of a purchase line.
  private fun purchaseOf(line: String): Purchase? {
    val fields = line.split(";", limit = PURCHASE_FIELDS)
    val day = fields.getOrNull(0)?.toLongOrNull()
    val price = fields.getOrNull(1)?.toIntOrNull()
    val kind = fields.getOrNull(2)
    val pass = Pass.entries.firstOrNull { it.name == kind }
    val isKnown = fields.size == PURCHASE_FIELDS && (pass != null || kind == TREAT)
    return if (!isKnown || day == null || price == null) {
      null
    } else {
      Purchase(day, price, pass, fields[3].ifEmpty { null }, fields[4])
    }
  }

  private fun treatOf(line: String): Treat? {
    val price = line.substringBefore(";").toIntOrNull()?.takeIf { it > 0 }
    val name = line.substringAfter(";", "").trim()
    return if (price != null && name.isNotEmpty()) Treat(name, price) else null
  }

  private fun String.oneLine(): String = replace('\n', ' ').replace('\r', ' ')
}
