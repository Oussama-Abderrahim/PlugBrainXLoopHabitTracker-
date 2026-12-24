package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.habits.away.HeldStreak
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.misses.Misses

/** A reminder to show, as a notification. */
sealed interface Reminder {
  /** What it's handled as on its day, so it comes once. */
  val key: String

  /** Its kind, for the journal. */
  val kind: String

  /**
   * The evening check-in: the musts [left] today, the ones that need a push first, the longest
   * [streak] a day missed would cost, when one is long enough to keep, and the minutes missing them
   * would cost, [stakeMinutes].
   */
  data class CheckIn(
    val left: List<ReminderHabit>,
    val streak: StreakAtStake? = null,
    val stakeMinutes: Int = 0,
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

  /**
   * A must missed on [day], as it [ended]: its time of day, its day, or its week or month. It took
   * [minutes] from the time bank.
   */
  data class Missed(
    val habit: ReminderHabit,
    val minutes: Int,
    val day: Long,
    val ended: Misses.Settles = Misses.Settles.AT_TIME_END,
  ) : Reminder {
    override val key: String get() = MISSED_PREFIX + habit.id
    override val kind: String get() = "missed"
  }

  /** Several musts missed as [day] ended, or their week or month: together they took [minutes]. */
  data class MissedDay(
    val habits: List<ReminderHabit>,
    val minutes: Int,
    val day: Long,
  ) : Reminder {
    override val key: String get() = MISSED_DAY
    override val kind: String get() = MISSED_DAY
  }

  /**
   * The weekly review of the week up to [thursday]: the share of musts kept, [keptPercent], and the
   * week before's, [beforePercent], null without musts, and the must to [rescue], if one is.
   */
  data class Review(
    val thursday: Long,
    val keptPercent: Int?,
    val beforePercent: Int?,
    val rescue: String?,
  ) : Reminder {
    override val key: String get() = REVIEW
    override val kind: String get() = REVIEW
  }

  /** Back from [daysAway] away: the streaks [held] through them, the longest first. */
  data class Welcome(
    val daysAway: Int,
    val held: List<HeldStreak>,
  ) : Reminder {
    override val key: String get() = WELCOME
    override val kind: String get() = WELCOME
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
    const val MISSED_DAY = "missed_day"
    const val REVIEW = "review"
    const val WELCOME = "welcome"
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
