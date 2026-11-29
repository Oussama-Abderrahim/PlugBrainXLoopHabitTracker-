package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.blocking.BlockingState
import app.plugbrain.android.blocking.LimitRules
import app.plugbrain.android.blocking.UsageLimit
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getAppUnlocks
import app.plugbrain.android.datastore.setAppUnlocks
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.startOfDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** What the habit gate does for the app it was shown for. */
interface AppUnlocks {
  /** Minutes the next habit done at [packageName]'s gate unlocks it for; 0 for an app without a limit. */
  suspend fun nextUnlockMinutes(packageName: String): Int

  /** Unlocks [packageName] for its next unlock minutes, counted from today's use so far. */
  suspend fun unlock(packageName: String)
}

/** Each blocked app's limit, today's unlocks, and the state the blocking rules read. */
class AppLimitsRepository(
  private val dataStore: DataStore<Preferences>,
  private val usageLimit: UsageLimit,
  private val clock: Clock,
) : AppUnlocks {
  /** The blocking rules' state for [now], from the saved limits and unlocks. */
  fun blockingState(now: () -> Long = clock::now): Flow<BlockingState> =
    combine(dataStore.getAppLimits(), dataStore.getAppUnlocks()) { limits, unlocks ->
      val time = now()
      BlockingState(limits = limits, unlocks = unlocks, today = epochDay(time), dayStart = startOfDay(time))
    }

  override suspend fun nextUnlockMinutes(packageName: String): Int {
    val state = blockingState().first()
    val limit = state.limits[packageName] ?: return 0
    return LimitRules.nextUnlockMinutes(limit, state.unlocks[packageName], state.today)
  }

  override suspend fun unlock(packageName: String) {
    val now = clock.now()
    val state = blockingState { now }.first()
    val limit = state.limits[packageName] ?: return
    val used = usageLimit.usedMinutesToday(packageName, state, now)
    dataStore.setAppUnlocks(packageName, LimitRules.unlock(limit, state.unlocks[packageName], state.today, used))
  }
}
