package app.plugbrain.android.stats

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.appsusage.DayUsage
import app.plugbrain.android.datastore.getClosedDay
import app.plugbrain.android.datastore.getProgressiveDifficulty
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.datastore.setClosedDay
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.startOfEpochDay
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Writes each finished day's numbers into the journal: every app's time and opens, the screen's
 * time, how often it turned on and was unlocked, and for yesterday the time bank and the gate
 * difficulty it ended with.
 *
 * Android keeps usage events for about a week, so the first run fills in the days it still has, and
 * a day missed while the phone was off is filled in later, while Android has it.
 */
class DayClose(
  private val dataStore: DataStore<Preferences>,
  private val clock: Clock,
  private val journal: JournalRepository,
  private val usage: AppsUsageStats,
  private val hasUsageAccess: () -> Boolean,
) {
  private val mutex = Mutex()

  /** Closes every day that ended since the last one closed. @return the days closed. */
  suspend fun closeEndedDays(): Int = mutex.withLock {
    val today = clock.today()
    val closed = dataStore.getClosedDay().first()
    val from = maxOf(closed?.plus(1) ?: Long.MIN_VALUE, today - KEPT_DAYS)
    // Without usage access, the days would be closed empty: they wait for it instead.
    val days = if (hasUsageAccess() && from < today) from until today else LongRange.EMPTY
    days.forEach { day -> journal.write(entriesOf(day, isYesterday = day == today - 1)) }
    if (!days.isEmpty()) dataStore.setClosedDay(today - 1)
    days.count()
  }

  private suspend fun entriesOf(day: Long, isYesterday: Boolean): List<JournalEntry> {
    val now = clock.now()
    fun entry(event: JournalEvent, value: Long, app: String = "") = JournalEntry(now, day, event.code, app = app, value = value)
    val used = usage.dayUsage(clock.startOfEpochDay(day), clock.startOfEpochDay(day + 1))
    return buildList {
      addAll(appEntries(used) { event, app, value -> entry(event, value, app) })
      if (!used.isEmpty) {
        add(entry(JournalEvent.SCREEN_TIME, used.screenOnMillis / MILLIS_PER_SECOND))
        add(entry(JournalEvent.SCREEN_ONS, used.screenOns.toLong()))
        add(entry(JournalEvent.UNLOCKS, used.unlocks.toLong()))
      }
      if (isYesterday) {
        dataStore.getTimeBank().first()?.takeIf { it.day == day }?.let { add(entry(JournalEvent.BANK_END, it.minutes.toLong())) }
        add(entry(JournalEvent.GATE_DIFFICULTY_END, dataStore.getProgressiveDifficulty().first().toLong()))
      }
    }
  }

  // Apps seen for a few seconds, like the system's own screens, are left out.
  private fun appEntries(used: DayUsage, entry: (JournalEvent, String, Long) -> JournalEntry): List<JournalEntry> =
    used.foregroundMillis.filterValues { it >= MIN_APP_MILLIS }.toSortedMap().flatMap { (app, millis) ->
      listOfNotNull(
        entry(JournalEvent.APP_TIME, app, millis / MILLIS_PER_SECOND),
        used.opens[app]?.let { entry(JournalEvent.APP_OPENS, app, it.toLong()) },
      )
    }

  private companion object {
    // About what Android keeps of its usage events.
    const val KEPT_DAYS = 10
    const val MIN_APP_MILLIS = 10_000L
    const val MILLIS_PER_SECOND = 1_000L
  }
}
