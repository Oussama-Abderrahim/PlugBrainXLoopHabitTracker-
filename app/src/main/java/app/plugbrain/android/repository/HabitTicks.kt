package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getBrainCountsFrom
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.TrackerTables
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Ticks made by hand, in the Habits tab, from a home-screen widget or a reminder. A tick means the habit was done
 * (the 100 تسبيح, the pages read), whenever it's ticked. So a habit ticked today banks its reward, as
 * one finished at the gate does: one missed at the end of its time of day ([MissedHabits]) and
 * ticked late earns it back, unless it's said to be done in time ([doneInTime]), which gives the
 * miss back. Unticking it, after a tick by mistake, takes all that reward back (the bank owes it if
 * it was spent), and its count at the gate starts over. What a change wins in the game
 * ([BrainGame]) is written down too.
 */
class HabitTicks(
  private val tracker: TrackerRepository,
  private val habitRepository: HabitRepository,
  private val dataStore: DataStore<Preferences>,
  private val timeBank: TimeBankAccess,
  private val clock: Clock,
  private val journal: Journal = Journal.None,
  private val compute: CoroutineDispatcher = Dispatchers.Default,
  private val misses: MissedHabits? = null,
) {
  /**
   * A tap on [habitId]'s [day] in the Habits tab, as in Loop: unknown, then done, skipped, not done.
   * @return what the tick won in the game: a full row, a perfect day, a new level.
   */
  suspend fun toggle(habitId: String, day: Long, source: String): List<GameEvent> = change(habitId, day, source) { it.toggled(habitId, day) }

  /**
   * A tap on a home-screen widget or a Today tile: done, or cleared when it already was, a tick by
   * mistake undone. Not marked not done: that's for a miss, or a tap in the Habits tab. @return as [toggle].
   */
  suspend fun flip(habitId: String, day: Long, source: String): List<GameEvent> =
    change(habitId, day, source) { checks ->
      checks.withValue(habitId, day, if (Checkmark.isYes(checks.value(habitId, day))) null else Checkmark.YES_MANUAL)
    }

  /** A tap on a reminder's button: done, and left as it is when it already was. @return as [toggle]. */
  suspend fun done(habitId: String, day: Long, source: String): List<GameEvent> =
    if (tracker.current().value(habitId, day) == Checkmark.YES_MANUAL) {
      emptyList()
    } else {
      change(habitId, day, source) { it.withValue(habitId, day, Checkmark.YES_MANUAL) }
    }

  /** A must missed at the end of its time of day, done in time but ticked late: done, and the miss given back. @return as [toggle]. */
  suspend fun doneInTime(habitId: String, day: Long, source: String): List<GameEvent> {
    val won = done(habitId, day, source)
    misses?.doneInTime(habitId, day)
    return won
  }

  private suspend fun change(habitId: String, day: Long, source: String, change: (Tracker) -> Tracker): List<GameEvent> {
    var before = Tracker()
    var after = Tracker()
    tracker.update { checks ->
      before = checks
      change(checks).also { after = it }
    }
    val was = before.value(habitId, day)
    val now = after.value(habitId, day)
    val event = when {
      Checkmark.isYes(now) && !Checkmark.isYes(was) -> JournalEvent.TICK
      Checkmark.isYes(was) && !Checkmark.isYes(now) -> JournalEvent.UNTICK
      else -> JournalEvent.MARK
    }
    val minutes = moveTimeBank(habitId, day, event)
    val detail = if (event == JournalEvent.MARK) now?.let(TrackerTables::valueName) ?: "cleared" else ""
    journal.log(event, habit = habitId, value = minutes.toLong(), source = source, detail = detail, day = day)
    // A day of a time of day already over is missed, or given back, as it changes.
    misses?.settle()
    val from = dataStore.getBrainCountsFrom().first()
    val won = withContext(compute) { BrainGame.events(before, after, day, clock.today(), firstDayOfWeek(), from) }
    won.forEach { logGame(it, day) }
    return won
  }

  private suspend fun logGame(event: GameEvent, day: Long) = when (event) {
    is FullRow -> journal.log(JournalEvent.FULL_ROW, value = event.xp.toLong(), detail = event.tag.orEmpty(), day = day)
    GameEvent.PerfectDay -> journal.log(JournalEvent.PERFECT_DAY, value = BrainGame.PERFECT_DAY_XP.toLong(), day = day)
    is GameEvent.LevelUp -> journal.log(JournalEvent.LEVEL_UP, value = event.level.toLong(), day = day)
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
