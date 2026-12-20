package app.plugbrain.android.reminders

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.ui.main.MainActivity

private const val INTENT_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

// Android shows three buttons at most.
private const val MAX_ACTIONS = 3

/**
 * The reminders as notifications, in two channels the user can tune in Android's settings: the
 * check-in, and the nudges. Each has buttons: Done for a habit, through the same path as a widget's
 * tick, and Mute for a week; a miss has Done in time and Done late.
 */
class ReminderNotifications(private val context: Context) {
  private val resources get() = context.resources

  fun createChannels() {
    NotificationManagerCompat.from(context).createNotificationChannelsCompat(
      listOf(
        NotificationChannelCompat.Builder(CHECK_IN_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
          .setName(resources.getString(R.string.reminder_channel_check_in))
          .setDescription(resources.getString(R.string.reminder_channel_check_in_description))
          .build(),
        NotificationChannelCompat.Builder(NUDGES_CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
          .setName(resources.getString(R.string.reminder_channel_nudges))
          .setDescription(resources.getString(R.string.reminder_channel_nudges_description))
          .build(),
      ),
    )
  }

  /** [reminder] as a notification; [silently] for one brought up to date, which shouldn't ring again. */
  fun build(reminder: Reminder, silently: Boolean = false): Notification = when (reminder) {
    is Reminder.CheckIn -> checkIn(reminder)
    is Reminder.WindowEnding -> nudge(
      reminder,
      resources.getQuantityString(R.plurals.reminder_window_ending, reminder.minutesLeft, reminder.minutesLeft, reminder.habit.name),
      if (reminder.stakeMinutes > 0) {
        resources.getQuantityString(R.plurals.reminder_window_ending_stake, reminder.stakeMinutes, reminder.stakeMinutes)
      } else {
        resources.getString(R.string.reminder_window_ending_text)
      },
    )
    is Reminder.Missed -> missed(reminder)
    is Reminder.Slipping -> nudge(
      reminder,
      resources.getString(
        if (reminder.health == HabitHealth.BEHIND) R.string.reminder_behind else R.string.reminder_slipping,
        reminder.habit.name,
      ),
      resources.getString(R.string.reminder_slipping_text),
    )
  }.setOnlyAlertOnce(silently).build()

  private fun checkIn(reminder: Reminder.CheckIn): NotificationCompat.Builder {
    val count = reminder.left.size
    val left = resources.getQuantityString(R.plurals.reminder_check_in_left, count, count)
    val names = reminder.left.joinToString(resources.getString(R.string.reminder_names_separator)) { it.name }
    val streak = reminder.streak
    val title = streak?.let { resources.getQuantityString(R.plurals.reminder_check_in_streak, it.days, it.days, it.habit.name) } ?: left
    val text = if (streak != null) resources.getString(R.string.reminder_left_names, left, names) else names
    val builder = builder(CHECK_IN_CHANNEL, reminder.kind)
      .setContentTitle(title)
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
    reminder.left.take(MAX_ACTIONS).forEach { habit ->
      builder.addAction(0, resources.getString(R.string.reminder_tick, habit.name), action(ReminderActionsReceiver.done(context, habit.id), "done", habit.id))
    }
    return builder
  }

  // "Fajr missed: -10 min", with Done: done but not ticked, which gives them back; and the quick
  // shop's skip pass, which gives them back too and keeps the streak.
  private fun missed(reminder: Reminder.Missed): NotificationCompat.Builder {
    val habit = reminder.habit
    val text = resources.getQuantityString(R.plurals.reminder_missed_text, reminder.minutes, reminder.minutes)
    return builder(NUDGES_CHANNEL, reminder.kind)
      .setContentTitle(resources.getString(R.string.reminder_missed, habit.name, reminder.minutes))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .addAction(0, resources.getString(R.string.reminder_done), action(ReminderActionsReceiver.done(context, habit.id, reminder.day), "done", habit.id))
      .addAction(
        0,
        resources.getString(R.string.quick_shop_skip, Pass.SKIP.price.toString()),
        action(ReminderActionsReceiver.skipPass(context, habit.id, reminder.day), "skip", habit.id),
      )
  }

  private fun nudge(reminder: Reminder, title: String, text: String): NotificationCompat.Builder {
    val habit = when (reminder) {
      is Reminder.WindowEnding -> reminder.habit
      is Reminder.Slipping -> reminder.habit
      is Reminder.CheckIn, is Reminder.Missed -> null
    }
    val builder = builder(NUDGES_CHANNEL, reminder.kind).setContentTitle(title).setContentText(text)
    habit?.let {
      builder.addAction(0, resources.getString(R.string.reminder_done), action(ReminderActionsReceiver.done(context, it.id), "done", it.id))
      builder.addAction(0, resources.getString(R.string.reminder_mute), action(ReminderActionsReceiver.mute(context, it.id), "mute", it.id))
    }
    return builder
  }

  private fun builder(channel: String, kind: String): NotificationCompat.Builder =
    NotificationCompat.Builder(context, channel)
      .setSmallIcon(R.drawable.ic_notification)
      .setColor(ContextCompat.getColor(context, R.color.widget_primary))
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setContentIntent(open(kind))
      .setAutoCancel(true)

  // The app, on Today; the kind goes with it, so the journal knows which reminder was tapped.
  private fun open(kind: String): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
      .putExtra(EXTRA_OPENED, kind)
    return PendingIntent.getActivity(context, kind.hashCode(), intent, INTENT_FLAGS)
  }

  // One per button and habit: the request code keeps them apart, as their intents differ by extras.
  private fun action(intent: Intent, button: String, habitId: String): PendingIntent =
    PendingIntent.getBroadcast(context, (button + habitId).hashCode(), intent, INTENT_FLAGS)

  companion object {
    const val CHECK_IN_CHANNEL = "check_in"
    const val NUDGES_CHANNEL = "nudges"

    /** The kind of reminder tapped to open the app. */
    const val EXTRA_OPENED = "app.plugbrain.android.reminders.OPENED"
  }
}
