package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.timeOfDay
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.util.Clock

/**
 * Ticks made by hand, in the Habits tab or from a home-screen widget. A tick means the habit was done
 * (the 100 تسبيح, the pages read), so a habit ticked today banks its reward, as one finished at the
 * gate does. Unticking it takes back what's left of that reward, and its count at the gate starts over.
 */
class HabitTicks(
  private val tracker: TrackerRepository,
  private val habitRepository: HabitRepository,
  private val dataStore: DataStore<Preferences>,
  private val timeBank: TimeBankAccess,
  private val clock: Clock,
) {
  /** A tap on [habitId]'s [day] in the Habits tab, as in Loop: unknown, then done, then not done. */
  suspend fun toggle(habitId: String, day: Long) = change(habitId, day) { it.toggled(habitId, day) }

  /** A tap on a home-screen widget: done, or not done when it already was. */
  suspend fun flip(habitId: String, day: Long) =
    change(habitId, day) { checks ->
      checks.withValue(habitId, day, if (Checkmark.isYes(checks.value(habitId, day))) Checkmark.NO else Checkmark.YES_MANUAL)
    }

  private suspend fun change(habitId: String, day: Long, change: (Tracker) -> Tracker) {
    val now = clock.now()
    val today = epochDay(now)
    val habit = habitRepository.habits().firstOrNull { it.id == habitId }
    // A timed habit can only be done today in its time: before it, or once it's over, a tick is refused.
    val closed = day == today && habit?.isInWindow(timeOfDay(now)) == false
    var wasDone = false
    var isDone = false
    tracker.update { checks ->
      wasDone = Checkmark.isYes(checks.value(habitId, day))
      val changed = change(checks)
      isDone = Checkmark.isYes(changed.value(habitId, day))
      if (closed && isDone && !wasDone) checks.also { isDone = false } else changed
    }
    if (habit == null || day != today) return
    if (isDone && !wasDone) timeBank.deposit(habit.rewardMinutes)
    if (wasDone && !isDone) {
      timeBank.takeBack(habit.rewardMinutes)
      dataStore.setHabitProgress(habitId, today, 0)
    }
  }
}
