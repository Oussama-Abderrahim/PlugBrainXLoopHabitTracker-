package app.plugbrain.android.ui.challenges.presentation

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.journal.JournalSource
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock

/**
 * What happens on one gate screen, for the journal: the app it gates (none when earning time
 * ahead), the habits it asks for, how long a counter took, and how it ends.
 */
internal class GateJournal(private val journal: Journal, private val clock: Clock) {
  private var app: String = ""
  private var source: String = JournalSource.GATE

  // When the counter on screen got its first count here, to time it.
  private var firstStepAt: Long? = null

  /** The screen opened for [app], or to earn time ahead without one; [hasHabit] false when no habit was left to ask. */
  suspend fun opened(app: String?, hasHabit: Boolean) {
    this.app = app.orEmpty()
    source = if (app == null) JournalSource.EARN else JournalSource.GATE
    if (app == null) {
      journal.log(JournalEvent.EARN_OPENED, source = source)
    } else {
      journal.log(JournalEvent.GATE_SHOWN, app = app, source = source, detail = if (hasHabit) "" else "no_habit")
    }
  }

  suspend fun asked(habit: Habit, isSwitch: Boolean) {
    firstStepAt = null
    journal.log(JournalEvent.GATE_HABIT, habit = habit.id, app = app, source = source, detail = if (isSwitch) "switched" else "first")
  }

  fun stepped() {
    if (firstStepAt == null) firstStepAt = clock.now()
  }

  suspend fun counterDone(habit: Habit) {
    val seconds = firstStepAt?.let { (clock.now() - it) / MILLIS_PER_SECOND }
    journal.log(JournalEvent.COUNTER_DONE, habit = habit.id, app = app, value = seconds, source = source)
  }

  // Earning time ahead unlocks nothing.
  suspend fun unlocked(minutes: Int, how: String) {
    if (app.isNotEmpty()) journal.log(JournalEvent.GATE_UNLOCKED, app = app, value = minutes.toLong(), source = source, detail = how)
  }

  suspend fun left() {
    if (app.isNotEmpty()) journal.log(JournalEvent.GATE_LEFT, app = app, source = source)
  }

  private companion object {
    const val MILLIS_PER_SECOND = 1_000L
  }
}
