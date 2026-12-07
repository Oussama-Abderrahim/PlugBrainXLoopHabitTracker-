package app.plugbrain.android.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getReminderLog
import app.plugbrain.android.datastore.getReminderSettings
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.datastore.updateReminderLog
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.journal.JournalSource
import app.plugbrain.android.habits.misses.TimedDay
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.MissedHabits
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import app.plugbrain.android.watch.BlockingWatchReceiver
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val CHECK_IN_ID = 1
private const val WINDOW_ID = 2
private const val SLIPPING_ID = 3
private const val MISSED_ID = 4
private val REMINDER_IDS = setOf(CHECK_IN_ID, WINDOW_ID, SLIPPING_ID, MISSED_ID)
private const val ALARM_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

/**
 * Shows the reminders when they're due ([ReminderPlanner]), on an alarm set for the next one, and
 * keeps the ones shown up to date: the check-in loses the habits done, and a nudge goes once its
 * habit is done. Their buttons tick through [HabitTicks.done], as a widget does, and mute a habit
 * for [MUTE_DAYS] days.
 *
 * The same alarm comes as each must's time of day ends, reminders on or not, to settle the misses
 * ([MissedHabits]); with reminders on, a miss is told, in place of its nudge, with the two ways to
 * tick it then. It doesn't count in the reminders a day, and makes no sound in the quiet hours.
 *
 * The alarm is inexact, so it needs no permission: a reminder can come a few minutes late, and the
 * minutes left are counted when it's shown. Android drops alarms on a restart; the app starts again
 * after one ([BlockingWatchReceiver] gets the phone's start), which sets it again.
 */
@Suppress("LongParameterList") // Built once, by Koin: each is a part the reminders tie together.
class Reminders(
  private val context: Context,
  private val tracker: TrackerRepository,
  private val dataStore: DataStore<Preferences>,
  private val ticks: HabitTicks,
  private val clock: Clock,
  private val journal: Journal,
  private val misses: MissedHabits,
) {
  private val notifications = ReminderNotifications(context)
  private val manager = NotificationManagerCompat.from(context)
  private val mutex = Mutex()

  /** Whether Android lets the app notify: its permission from Android 13, and notifications not turned off. */
  fun canNotify(): Boolean = notificationsAllowed(context)

  /** Settles the misses, shows the reminders due now, then sets the alarm for the next look. */
  suspend fun check() = mutex.withLock {
    val missed = misses.settle()
    refreshShown()
    val settings = dataStore.getReminderSettings().first()
    if (settings.isOn && canNotify()) {
      val checks = tracker.current()
      val today = clock.today()
      tell(missed, checks, settings)
      var plan: ReminderPlan? = null
      dataStore.updateReminderLog { log -> plannerOf(settings, clock).plan(clock.now(), today, checks, log).also { plan = it }.log }
      plan?.let { show(it, today) }
    }
    schedule(settings)
  }

  /** Keeps the alarm and the reminders shown in step with the settings and the habits, for as long as [scope] lives. */
  fun keepUpdated(scope: CoroutineScope) {
    notifications.createChannels()
    // At start too: a reminder due while the app wasn't running comes now.
    scope.launch { dataStore.getReminderSettings().distinctUntilChanged().collect { check() } }
    scope.launch {
      tracker.tracker.collect {
        mutex.withLock {
          refreshShown()
          schedule(dataStore.getReminderSettings().first())
        }
      }
    }
  }

  /**
   * Done, from a reminder's button, on [day] or today; [inTime] from a miss's button, done in time
   * but ticked late, gives the miss back. @return what the tick won in the game.
   */
  suspend fun done(habitId: String, day: Long? = null, inTime: Boolean = false): List<GameEvent> {
    val on = day ?: clock.today()
    val won = if (inTime) ticks.doneInTime(habitId, on, JournalSource.NOTIFICATION) else ticks.done(habitId, on, JournalSource.NOTIFICATION)
    mutex.withLock { refreshShown() }
    return won
  }

  /** Mutes [habitId]'s reminders for [MUTE_DAYS] days, today included, from a reminder's button. */
  suspend fun mute(habitId: String) {
    val today = clock.today()
    dataStore.updateReminderLog { it.copy(mutedUntil = it.mutedUntil + (habitId to today + MUTE_DAYS - 1)) }
    journal.log(JournalEvent.REMINDER_MUTED, habit = habitId, value = MUTE_DAYS.toLong())
    mutex.withLock { refreshShown() }
  }

  // Each must just missed that cost minutes, in place of its nudge; silent in the quiet hours.
  private suspend fun tell(missed: List<TimedDay>, checks: Tracker, settings: ReminderSettings) {
    val picks = ReminderPicks(settings, firstDayOfWeek())
    val silently = ReminderTimes(settings, clock.dayStart(clock.now())).isQuiet(clock.now())
    missed.filter { it.minutes > 0 }.forEach { day ->
      val reminder = picks.missed(checks, day.habitId, day.minutes, day.day)
      manager.cancel(day.habitId, WINDOW_ID)
      post(reminder, silently)
      journal.log(JournalEvent.REMINDER_SENT, habit = day.habitId, value = day.minutes.toLong(), detail = reminder.kind, day = day.day)
    }
  }

  private suspend fun show(plan: ReminderPlan, today: Long) {
    plan.show.forEach { reminder ->
      post(reminder)
      journal.log(JournalEvent.REMINDER_SENT, habit = habitOf(reminder)?.id.orEmpty(), value = valueOf(reminder), detail = reminder.kind, day = today)
    }
    plan.held.forEach { journal.log(JournalEvent.REMINDER_HELD, detail = "${it.kind} ${it.reason.code}", day = today) }
  }

  // The check-in loses the habits done or muted, and goes once none is left; a nudge goes once its
  // habit is done, a miss once it's ticked or given back. Yesterday's, and all of them once
  // reminders are off, go.
  private suspend fun refreshShown() {
    val shown = context.getSystemService(NotificationManager::class.java)?.activeNotifications.orEmpty().filter { it.id in REMINDER_IDS }
    if (shown.isEmpty()) return
    val settings = dataStore.getReminderSettings().first()
    val log = dataStore.getReminderLog().first()
    val today = clock.today()
    val checks = tracker.current()
    val picks = ReminderPicks(settings, firstDayOfWeek())
    val isStale = !settings.isOn || log.day != today
    val missed = misses.ledger.first().days.filter { it.isCharged && isOpen(checks.value(it.habitId, it.day)) }.map { it.habitId }
    shown.forEach { notification ->
      val habitId = notification.tag
      when {
        isStale -> manager.cancel(habitId, notification.id)
        notification.id == CHECK_IN_ID -> picks.checkIn(checks, today, log)?.let { post(it, silently = true) } ?: manager.cancel(CHECK_IN_ID)
        notification.id == MISSED_ID -> if (habitId !in missed) manager.cancel(habitId, MISSED_ID)
        habitId != null && !picks.isDue(checks, habitId, today, log) -> manager.cancel(habitId, notification.id)
      }
    }
  }

  // Only once canNotify(): a reminder is planned only then, and one shown is only brought up to date.
  @SuppressLint("MissingPermission")
  private fun post(reminder: Reminder, silently: Boolean = false) {
    manager.notify(habitOf(reminder)?.id, idOf(reminder), notifications.build(reminder, silently))
  }

  private suspend fun schedule(settings: ReminderSettings) {
    val alarms = context.getSystemService(AlarmManager::class.java) ?: return
    val look = PendingIntent.getBroadcast(context, 0, ReminderActionsReceiver.check(context), ALARM_FLAGS)
    val checks = tracker.current()
    // The next reminder, or the next miss to settle, reminders on or not.
    val next = listOfNotNull(plannerOf(settings, clock).next(clock.now(), clock.today(), checks), misses.nextEnd(checks)).minOrNull()
    if (next == null) alarms.cancel(look) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, look)
  }

  companion object {
    const val MUTE_DAYS = 7
  }
}

/** Whether Android lets the app notify: its permission from Android 13, and notifications not turned off. */
fun notificationsAllowed(context: Context): Boolean {
  val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
  return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
}

/** Writes down a reminder tapped to open the app, once: the extra is taken off [intent]. */
fun Journal.logReminderOpened(intent: Intent?, scope: CoroutineScope) {
  val kind = intent?.getStringExtra(ReminderNotifications.EXTRA_OPENED) ?: return
  intent.removeExtra(ReminderNotifications.EXTRA_OPENED)
  scope.launch { log(JournalEvent.REMINDER_OPENED, detail = kind) }
}

// A notification per kind; the nudges about a habit are told apart by its id, as their tag.
private fun idOf(reminder: Reminder): Int = when (reminder) {
  is Reminder.CheckIn -> CHECK_IN_ID
  is Reminder.WindowEnding -> WINDOW_ID
  is Reminder.Slipping -> SLIPPING_ID
  is Reminder.Missed -> MISSED_ID
}

private fun habitOf(reminder: Reminder): ReminderHabit? = when (reminder) {
  is Reminder.CheckIn -> null
  is Reminder.WindowEnding -> reminder.habit
  is Reminder.Slipping -> reminder.habit
  is Reminder.Missed -> reminder.habit
}

// For the journal: the habits left for the check-in, the minutes left before a time of day ends,
// the minutes a miss cost.
private fun valueOf(reminder: Reminder): Long? = when (reminder) {
  is Reminder.CheckIn -> reminder.left.size.toLong()
  is Reminder.WindowEnding -> reminder.minutesLeft.toLong()
  is Reminder.Slipping -> null
  is Reminder.Missed -> reminder.minutes.toLong()
}

private fun plannerOf(settings: ReminderSettings, clock: Clock) =
  ReminderPlanner(settings, clock.dayStart(clock.now()), ZoneId.systemDefault(), firstDayOfWeek())

// A miss still to tick: neither done, late or not, nor skipped.
private fun isOpen(value: Int?): Boolean = !Checkmark.isYes(value) && value != Checkmark.SKIP
