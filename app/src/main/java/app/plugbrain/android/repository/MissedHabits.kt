package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getMissedHabits
import app.plugbrain.android.datastore.setMissedHabits
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.misses.MissChange
import app.plugbrain.android.habits.misses.MissLedger
import app.plugbrain.android.habits.misses.Misses
import app.plugbrain.android.habits.misses.TimedDay
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Musts missed at the end of their time of day ([Misses]): marked not done, their reward taken from
 * the time bank, and written in the journal. Settled as each time of day ends (the reminders' alarm
 * looks then), after every tick, and whenever the app looks.
 */
class MissedHabits(
  private val tracker: TrackerRepository,
  private val dataStore: DataStore<Preferences>,
  private val timeBank: TimeBankAccess,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
  private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
  private val mutex = Mutex()

  /** The days settled lately: what each miss costs now. */
  val ledger: Flow<MissLedger> = dataStore.getMissedHabits().map(MissLedger::decode)

  /** Settles the musts whose time of day ended since the last look. @return the ones just missed, to tell. */
  suspend fun settle(): List<TimedDay> = mutex.withLock {
    val settled = rules().settle(tracker.current(), saved(), clock.today(), clock.now())
    if (settled.toMark.isNotEmpty()) {
      tracker.update { checks -> settled.toMark.fold(checks) { marked, day -> marked.markedMissed(day) } }
    }
    if (settled.bankChange != 0) timeBank.forMisses(settled.bankChange)
    dataStore.setMissedHabits(settled.ledger.encode())
    settled.changes.forEach { log(it) }
    settled.missed
  }

  /** [habitId]'s [day], ticked after its time ended, was done in time: its minutes come back. */
  suspend fun doneInTime(habitId: String, day: Long) {
    mutex.withLock { dataStore.setMissedHabits(saved().doneInTime(habitId, day).encode()) }
    settle()
  }

  /** The next time a must's time of day ends, to settle it then; null when none has one. */
  fun nextEnd(checks: Tracker): Long? = rules().nextEnd(checks, clock.today(), clock.now())

  private suspend fun saved(): MissLedger = MissLedger.decode(dataStore.getMissedHabits().first())

  private fun rules(): Misses {
    val dayStart = clock.dayStart(clock.now())
    val zone = zone()
    return Misses { window, day -> window.endsOn(day, dayStart, zone) }
  }

  private suspend fun log(change: MissChange) {
    val day = change.day
    when (change) {
      is MissChange.Missed ->
        journal.log(JournalEvent.HABIT_MISSED, habit = day.habitId, value = day.minutes.toLong(), detail = if (change.isLater) "later" else "", day = day.day)
      is MissChange.Excused ->
        journal.log(JournalEvent.MISS_EXCUSED, habit = day.habitId, value = day.minutes.toLong(), detail = if (change.isSkipped) "skipped" else "in_time", day = day.day)
    }
  }
}

// Not done, Loop's ✗, unless a tick or a mark came in the meantime.
private fun Tracker.markedMissed(day: TimedDay): Tracker =
  if (value(day.habitId, day.day) == null) withValue(day.habitId, day.day, Checkmark.NO) else this
