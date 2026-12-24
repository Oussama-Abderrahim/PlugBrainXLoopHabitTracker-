package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getComebackTold
import app.plugbrain.android.datastore.setComebackTold
import app.plugbrain.android.habits.away.Away
import app.plugbrain.android.habits.away.Comeback
import app.plugbrain.android.habits.away.awayOn
import app.plugbrain.android.habits.away.backOn
import app.plugbrain.android.habits.away.withAway
import app.plugbrain.android.habits.away.withoutAway
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Days away ([Away]), saved with the habits: set ahead, or after the fact up to two weeks back, cut
 * short by coming back early, or taken off. Back home, the comeback week's welcome is told once.
 */
class AwayRepository(
  private val tracker: TrackerRepository,
  private val dataStore: DataStore<Preferences>,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
) {
  /** The stretches away, oldest first. */
  val stretches: Flow<List<LongRange>> = tracker.tracker.map { it.away }.distinctUntilChanged()

  /** Sets [days] away. @return false, changing nothing, for days too far back or too many. */
  suspend fun set(days: LongRange): Boolean {
    if (!Away.canSet(days, clock.today())) return false
    tracker.update { it.withAway(days) }
    journal.log(JournalEvent.AWAY_SET, value = days.last - days.first + 1, detail = "${days.first}..${days.last}", day = days.first)
    return true
  }

  /** Takes the stretch [days] off: its days count as any others again. */
  suspend fun remove(days: LongRange) {
    tracker.update { it.withoutAway(days) }
    journal.log(JournalEvent.AWAY_REMOVED, value = days.last - days.first + 1, detail = "${days.first}..${days.last}", day = days.first)
  }

  /** Back today: the stretch on ends yesterday, and the comeback week starts. */
  suspend fun back() {
    val today = clock.today()
    if (tracker.current().awayOn(today) == null) return
    tracker.update { it.backOn(today) }
    journal.log(JournalEvent.AWAY_BACK, day = today)
  }

  /**
   * The comeback to welcome now: in its first two days, not told yet, written down as told. Null
   * when there's none, as for days away set after the comeback was well on.
   */
  suspend fun takeToTell(): Comeback? {
    val comeback = Comeback.of(tracker.current(), clock.today(), firstDayOfWeek())?.takeIf { it.day <= WELCOME_DAYS }
    if (comeback == null || dataStore.getComebackTold().first() == comeback.stretch.last) return null
    dataStore.setComebackTold(comeback.stretch.last)
    return comeback
  }

  private companion object {
    const val WELCOME_DAYS = 2
  }
}
