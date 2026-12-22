package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.BlockingState
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.blocking.TimeBank
import app.plugbrain.android.blocking.Unlocks
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getAppUnlocks
import app.plugbrain.android.datastore.getClosedApp
import app.plugbrain.android.datastore.getFightEnd
import app.plugbrain.android.datastore.getFightResults
import app.plugbrain.android.datastore.getPurchases
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.habits.boss.FightCodec
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.dayOf
import app.plugbrain.android.util.startOfDay
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * What the blocking rules are worked out from, as saved: each app's limits and today's unlocks, the
 * boss fight's last day, the fights settled (for a buff or a curse), the app a lost wager closed,
 * the shop's purchases (for a free night), and the time bank (a day started owing cuts every limit
 * by the debt).
 */
data class BlockingInputs(
  val limits: Map<String, DayLocked<AppLimit>> = emptyMap(),
  val unlocks: Map<String, Unlocks> = emptyMap(),
  val fightEnd: Long? = null,
  val results: List<FightResult> = emptyList(),
  val closedApp: Pair<String, Long>? = null,
  val purchases: List<Purchase> = emptyList(),
  val bank: TimeBank? = null,
) {
  /** The apps closed all day on [today]. */
  fun closedOn(today: Long): Set<String> = closedApp?.takeIf { it.second == today }?.let { setOf(it.first) }.orEmpty()

  /** The blocking rules' state at [now]. */
  fun stateAt(now: Long, clock: Clock, zone: ZoneId = ZoneId.systemDefault()): BlockingState {
    val today = clock.dayOf(now)
    val closed = closedOn(today)
    val freeNight = Stakes.freeNight(purchases, today)?.takeIf { it in limits && it !in closed }
    val debtCut = bank?.owedAtStart(today) ?: 0
    return BlockingState(
      limits = LimitRules.todaysLimits(limits, today, fightEnd, Stakes.limitMinutes(results, today) - debtCut, closed),
      // A closed app's unlocks don't open it.
      unlocks = unlocks - closed,
      today = today,
      dayStart = clock.startOfDay(now),
      isFightOn = LimitRules.isFightOn(today, fightEnd),
      closedApps = closed,
      freeWindows = freeNight?.let { mapOf(it to freeNightOf(today, zone)) }.orEmpty(),
      debtCutMinutes = debtCut,
    )
  }

  companion object {
    /** A free night's hours on [day], in epoch milliseconds, the end excluded. */
    fun freeNightOf(day: Long, zone: ZoneId = ZoneId.systemDefault()): LongRange =
      millisAt(day, Stakes.FREE_NIGHT_FROM, zone) until millisAt(day, Stakes.FREE_NIGHT_UNTIL, zone)

    private fun millisAt(day: Long, time: LocalTime, zone: ZoneId): Long =
      LocalDate.ofEpochDay(day).atTime(time).atZone(zone).toInstant().toEpochMilli()
  }
}

/** [BlockingInputs] as saved, following every change. */
fun DataStore<Preferences>.blockingInputs(): Flow<BlockingInputs> = combine(
  getAppLimits(),
  getAppUnlocks(),
  getFightEnd(),
  combine(getFightResults(), getClosedApp(), getPurchases(), ::Triple),
  getTimeBank(),
) { limits, unlocks, fightEnd, (results, closed, purchases), bank ->
  BlockingInputs(limits, unlocks, fightEnd, FightCodec.decodeResults(results), closed, ShopCodec.decodePurchases(purchases), bank)
}
