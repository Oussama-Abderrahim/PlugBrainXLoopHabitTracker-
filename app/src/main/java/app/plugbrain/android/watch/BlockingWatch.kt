package app.plugbrain.android.watch

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.R
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getReminderSettings
import app.plugbrain.android.datastore.getStoppedToldIn
import app.plugbrain.android.datastore.setStoppedToldIn
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.reminders.ReminderNotifications
import app.plugbrain.android.reminders.ReminderTimes
import app.plugbrain.android.reminders.notificationsAllowed
import app.plugbrain.android.repository.PermissionsRepository
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.ui.main.MainActivity
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val CHANNEL = "blocking_stopped"
private const val NOTIFICATION_ID = 10
private const val LOOK_REQUEST = 0
private const val SOON_REQUEST = 1
private const val INTENT_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

/**
 * Watches that blocking keeps running, as Android, and Xiaomi most of all, can stop it: the service
 * turned off, or on but no longer run. Then it says so in a notification, with the way to fix it,
 * once in the morning and once in the afternoon at most ([StoppedAlerts]), and takes it away once
 * blocking is back. Only once there are apps to block.
 *
 * It looks each time the app is opened, at 09:00 and 15:00, with the reminders' alarm, and a moment
 * after the service lets go or the phone or the app restarts. A process Android stopped for good
 * (force stopped) runs nothing until it's opened: Autostart is what keeps that from happening.
 */
class BlockingWatch(
  private val context: Context,
  private val permissions: PermissionsRepository,
  private val dataStore: DataStore<Preferences>,
  private val clock: Clock,
  private val journal: Journal,
) {
  private val alerts = StoppedAlerts()
  private val manager = NotificationManagerCompat.from(context)
  private val mutex = Mutex()

  /** Looks whether blocking runs: tells it stopped, or takes the notice away. Then sets the next look. */
  suspend fun look() = mutex.withLock {
    val stopped = stoppedNow()
    if (stopped == null) back() else tellIfDue(stopped)
    alarm(LOOK_REQUEST, alerts.nextLook(clock.now()))
  }

  /** Sets the next look, without looking now. */
  fun keepLooking() = alarm(LOOK_REQUEST, alerts.nextLook(clock.now()))

  /** Looks in a moment, once Android had the time to start the service again by itself. */
  fun lookSoon() = alarm(SOON_REQUEST, clock.now() + StoppedAlerts.SETTLE.toMillis())

  /** Blocking runs: the notice goes. */
  fun back() = manager.cancel(NOTIFICATION_ID)

  private suspend fun stoppedNow(): Stopped? {
    val state = permissions.getPermissions().first()
    val stopped = when {
      !state.accessibilityPermission -> Stopped.OFF
      !state.accessibilityRunning -> Stopped.NOT_RUNNING
      else -> null
    }
    return stopped?.takeIf { dataStore.getAppLimits().first().isNotEmpty() }
  }

  private suspend fun tellIfDue(stopped: Stopped) {
    val now = clock.now()
    val isQuiet = ReminderTimes(dataStore.getReminderSettings().first(), clock.dayStart(now)).isQuiet(now)
    if (notificationsAllowed(context) && alerts.shouldTell(now, dataStore.getStoppedToldIn().first(), isQuiet)) {
      tell(stopped)
      dataStore.setStoppedToldIn(alerts.halfDayOf(now))
      journal.log(JournalEvent.BLOCKING_STOPPED, detail = stopped.code)
    }
  }

  // Only once notificationsAllowed().
  @SuppressLint("MissingPermission")
  private fun tell(stopped: Stopped) {
    manager.createNotificationChannel(
      NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_HIGH)
        .setName(context.getString(R.string.watch_channel))
        .setDescription(context.getString(R.string.watch_channel_description))
        .build(),
    )
    val text = context.getString(if (stopped == Stopped.OFF) R.string.watch_off_text else R.string.watch_not_running_text)
    val accessibility = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(R.drawable.ic_notification)
      .setColor(ContextCompat.getColor(context, R.color.widget_primary))
      .setCategory(NotificationCompat.CATEGORY_ERROR)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setContentTitle(context.getString(R.string.watch_stopped_title))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setContentIntent(PendingIntent.getActivity(context, CHANNEL.hashCode(), openApp(), INTENT_FLAGS))
      .addAction(0, context.getString(R.string.watch_open_accessibility), PendingIntent.getActivity(context, 0, accessibility, INTENT_FLAGS))
      .setAutoCancel(true)
      .build()
    manager.notify(NOTIFICATION_ID, notification)
  }

  // The app, where the status card says the same and leads to the fix; the journal writes the tap.
  private fun openApp(): Intent = Intent(context, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    .putExtra(ReminderNotifications.EXTRA_OPENED, CHANNEL)

  // Inexact, so it needs no permission, and allowed while idle: a look can come a few minutes late.
  private fun alarm(request: Int, at: Long) {
    val alarms = context.getSystemService(AlarmManager::class.java) ?: return
    val look = PendingIntent.getBroadcast(context, request, BlockingWatchReceiver.look(context), INTENT_FLAGS)
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, look)
  }
}
