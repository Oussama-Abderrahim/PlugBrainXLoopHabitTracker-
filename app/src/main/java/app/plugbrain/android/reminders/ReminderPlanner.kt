package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.model.ReminderAlert
import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId

/**
 * Which reminders are due and when to look again, without Android, so every rule is tested:
 *
 * - **The check-in** comes at its time with the musts left today ([ReminderPicks]), once a day.
 * - **Before a time of day ends**: a habit with one gets a reminder [ReminderTimes.WINDOW_LEAD]
 *   before it ends, while it's left today.
 * - **Slipping**: once the quiet hours are over, the worst habit slipping or falling behind, one a
 *   day.
 *
 * At most [ReminderSettings.perDay] a day, one of them kept for the check-in until it has come, and
 * none but the check-in in the quiet hours. A reminder due late, after the phone slept through its
 * time, still comes while it stands: the check-in until the day ends, the other before its time of
 * day ends.
 */
class ReminderPlanner(
  private val settings: ReminderSettings,
  dayStart: LocalTime,
  zone: ZoneId = ZoneId.systemDefault(),
  firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
  private val times = ReminderTimes(settings, dayStart, zone)
  private val picks = ReminderPicks(settings, firstDayOfWeek)

  /** The reminders to show at [now], on [today], after the ones in [log]. */
  fun plan(now: Long, today: Long, tracker: Tracker, log: ReminderLog): ReminderPlan {
    var state = log.on(today)
    val show = mutableListOf<Reminder>()
    val held = mutableListOf<Held>()
    dueAt(now, today, tracker).filter { it.key !in state.handled }.forEach { due ->
      val reminder = due.pick(state)
      state = state.copy(handled = state.handled + due.key)
      val reason = reminder?.let { heldFor(it, now, state) }
      when {
        reminder == null -> Unit
        reason != null -> held += Held(reminder.kind, reason)
        else -> {
          show += reminder
          state = state.shown(reminder, today)
        }
      }
    }
    return ReminderPlan(show, held, state)
  }

  /** When to look again after [now]: the next time a reminder could be due, or null when they're off. */
  fun next(now: Long, today: Long, tracker: Tracker): Long? {
    if (!settings.isOn) return null
    return (today..today + 1).flatMap { day ->
      buildList {
        times.checkIn(day)?.let(::add)
        if (settings.whenSlipping) add(times.slipping(day))
        if (settings.beforeWindowEnds) windows(tracker).forEach { (_, window) -> times.endings(window, day).forEach { add(it.at) } }
      }
    }.filter { it > now }.minOrNull()
  }

  // Every reminder whose time has come on today, the check-in first, then the times of day soonest to end.
  private fun dueAt(now: Long, today: Long, tracker: Tracker): List<Due> = buildList {
    times.checkIn(today)?.takeIf { it <= now }?.let { add(Due(Reminder.CHECK_IN) { log -> picks.checkIn(tracker, today, log) }) }
    if (settings.beforeWindowEnds) {
      windows(tracker)
        .flatMap { (habitId, window) -> times.endings(window, today).filter { now in it.at until it.ends }.map { habitId to it } }
        .sortedBy { (_, ending) -> ending.ends }
        .forEach { (habitId, ending) ->
          val minutesLeft = ((ending.ends - now + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE).toInt()
          add(Due(Reminder.WINDOW_PREFIX + habitId) { log -> picks.windowEnding(tracker, habitId, today, log, minutesLeft) })
        }
    }
    if (settings.whenSlipping && times.slipping(today) <= now) add(Due(Reminder.SLIPPING) { log -> picks.slipping(tracker, today, log) })
  }

  private fun heldFor(reminder: Reminder, now: Long, log: ReminderLog): HeldReason? {
    val isCheckIn = reminder is Reminder.CheckIn
    val kept = if (!isCheckIn && settings.checkIn != null && Reminder.CHECK_IN !in log.handled) 1 else 0
    return when {
      !isCheckIn && times.isQuiet(now) -> HeldReason.QUIET
      log.posted >= settings.perDay - kept -> HeldReason.CAP
      else -> null
    }
  }

  private fun ReminderLog.shown(reminder: Reminder, today: Long): ReminderLog {
    val alert = (reminder as? Reminder.Slipping)?.let { it.habit.id to ReminderAlert(today, it.health.name) }
    return copy(posted = posted + 1, alerts = alert?.let { alerts + it } ?: alerts)
  }

  // The yes/no habits with a time of day, by id.
  private fun windows(tracker: Tracker): List<Pair<String, TimeWindow>> =
    tracker.activeHabits.filterNot { it.isNumerical }.mapNotNull { habit -> tracker.setup(habit.id)?.window?.let { habit.id to it } }

  // A reminder whose time has come, and what it says given the log so far, if anything.
  private class Due(
    val key: String,
    val pick: (ReminderLog) -> Reminder?,
  )

  private companion object {
    const val MILLIS_PER_MINUTE = 60_000L
  }
}
