package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.habits.game.HabitHealth

/** A reminder to show, as a notification. */
sealed interface Reminder {
  /** What it's handled as on its day, so it comes once. */
  val key: String

  /** Its kind, for the journal. */
  val kind: String

  /**
   * The evening check-in: the musts [left] today, the ones that need a push first, and the longest
   * [streak] a day missed would cost, when one is long enough to keep.
   */
  data class CheckIn(
    val left: List<ReminderHabit>,
    val streak: StreakAtStake? = null,
  ) : Reminder {
    override val key: String get() = CHECK_IN
    override val kind: String get() = CHECK_IN
  }

  /**
   * A habit not done yet whose time of day ends in [minutesLeft]; missing it then costs
   * [stakeMinutes] from the time bank, 0 for a habit it costs nothing.
   */
  data class WindowEnding(
    val habit: ReminderHabit,
    val minutesLeft: Int,
    val stakeMinutes: Int = 0,
  ) : Reminder {
    override val key: String get() = WINDOW_PREFIX + habit.id
    override val kind: String get() = "window_ending"
  }

  /** A must missed as its time of day ended, on [day]: it took [minutes] from the time bank. */
  data class Missed(
    val habit: ReminderHabit,
    val minutes: Int,
    val day: Long,
  ) : Reminder {
    override val key: String get() = MISSED_PREFIX + habit.id
    override val kind: String get() = "missed"
  }

  /** A habit slipping, or falling behind ([HabitHealth.BEHIND]). */
  data class Slipping(
    val habit: ReminderHabit,
    val health: HabitHealth,
  ) : Reminder {
    override val key: String get() = SLIPPING
    override val kind: String get() = if (health == HabitHealth.BEHIND) "behind" else "slipping"
  }

  companion object {
    const val CHECK_IN = "check_in"
    const val SLIPPING = "slipping"
    const val WINDOW_PREFIX = "window:"
    const val MISSED_PREFIX = "missed:"
  }
}

/** The habit a reminder is about. */
data class ReminderHabit(
  val id: String,
  val name: String,
)

/** A streak of [days] in a row that a day missed would cost. */
data class StreakAtStake(
  val habit: ReminderHabit,
  val days: Int,
)

/** Why a reminder due wasn't shown. */
enum class HeldReason(val code: String) {
  /** The most reminders a day were shown already. */
  CAP("cap"),

  /** It came in the quiet hours. */
  QUIET("quiet"),
}

/** A reminder due but not shown: its [kind], and why. */
data class Held(
  val kind: String,
  val reason: HeldReason,
)

/** What a look at the reminders gives: the ones to [show], the ones [held] back, and the [log] after it. */
data class ReminderPlan(
  val show: List<Reminder>,
  val held: List<Held>,
  val log: ReminderLog,
)
