package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getBrainCountsFrom
import app.plugbrain.android.datastore.setBrainCountsFrom
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** The level the Brain starts at, from a long history: one to grow from, and soon a new one. */
const val BRAIN_START_LEVEL = 10

/** The earliest day the Brain counts from, however short the history since. */
val BRAIN_EARLIEST: LocalDate = LocalDate.of(2026, 1, 1)

/**
 * Picks the day the Brain's XP counts from, once, the first time there's a history: the one that
 * puts it at [BRAIN_START_LEVEL] today, not before [BRAIN_EARLIEST]. Years of Loop's history would
 * otherwise start it at a level that says nothing.
 * @return the day, saved or just picked; null while there's no history.
 */
suspend fun brainCountsFrom(dataStore: DataStore<Preferences>, tracker: TrackerRepository, clock: Clock): Long? {
  val saved = dataStore.getBrainCountsFrom().first()
  val checks = tracker.current()
  if (saved != null || checks.entries.values.all { it.isEmpty() }) return saved
  val from = BrainGame.countFrom(checks, clock.today(), BRAIN_START_LEVEL, BRAIN_EARLIEST.toEpochDay(), firstDayOfWeek())
  dataStore.setBrainCountsFrom(from)
  return from
}
