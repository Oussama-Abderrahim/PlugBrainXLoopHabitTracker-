package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.TrackerTables
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today

/**
 * Ticks made by hand, in the Habits tab or from a home-screen widget. A tick means the habit was done
 * (the 100 تسبيح, the pages read), whenever it's ticked: one done in its time and ticked later still
 * counts. So a habit ticked today banks its reward, as one finished at the gate does. Unticking it,
 * after a tick by mistake, takes all that reward back (the bank owes it if it was spent), and its
 * count at the gate starts over.
 */
class HabitTicks(
  private val tracker: TrackerRepository,
  private val habitRepository: HabitRepository,
  private val dataStore: DataStore<Preferences>,
  private val timeBank: TimeBankAccess,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
) {
  /** A tap on [habitId]'s [day] in the Habits tab, as in Loop: unknown, then done, then not done. */
  suspend fun toggle(habitId: String, day: Long, source: String) = change(habitId, day, source) { it.toggled(habitId, day) }

  /** A tap on a home-screen widget or a Today tile: done, or not done when it already was. */
  suspend fun flip(habitId: String, day: Long, source: String) =
    change(habitId, day, source) { checks ->
      checks.withValue(habitId, day, if (Checkmark.isYes(checks.value(habitId, day))) Checkmark.NO else Checkmark.YES_MANUAL)
    }

  private suspend fun change(habitId: String, day: Long, source: String, change: (Tracker) -> Tracker) {
    var before: Int? = null
    var after: Int? = null
    tracker.update { checks ->
      before = checks.value(habitId, day)
      change(checks).also { after = it.value(habitId, day) }
    }
    val event = when {
      Checkmark.isYes(after) && !Checkmark.isYes(before) -> JournalEvent.TICK
      Checkmark.isYes(before) && !Checkmark.isYes(after) -> JournalEvent.UNTICK
      else -> JournalEvent.MARK
    }
    val minutes = moveTimeBank(habitId, day, event)
    val detail = if (event == JournalEvent.MARK) after?.let(TrackerTables::valueName) ?: "cleared" else ""
    journal.log(event, habit = habitId, value = minutes.toLong(), source = source, detail = detail, day = day)
  }

  // Only today's ticks move the time bank. @return the minutes moved.
  private suspend fun moveTimeBank(habitId: String, day: Long, event: JournalEvent): Int {
    val habit = habitRepository.habits().firstOrNull { it.id == habitId }
    val minutes = habit?.rewardMinutes?.takeIf { day == clock.today() && event != JournalEvent.MARK } ?: return 0
    if (event == JournalEvent.TICK) {
      timeBank.deposit(minutes)
    } else {
      timeBank.takeBack(minutes)
      dataStore.setHabitProgress(habitId, day, 0)
    }
    return minutes
  }
}
