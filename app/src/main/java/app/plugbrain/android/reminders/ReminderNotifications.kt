package app.plugbrain.android.reminders

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.misses.Misses
import app.plugbrain.android.ui.main.MainActivity
import app.plugbrain.android.ui.review.ReviewActivity
import app.plugbrain.android.ui.today.isolated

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
    is Reminder.MissedDay -> plain(reminder, missedDayMessage(resources, reminder), toHabits = true)
    is Reminder.Review -> review(reminder)
    is Reminder.Welcome -> plain(reminder, welcomeMessage(resources, reminder))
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
    val listed = if (streak != null) resources.getString(R.string.reminder_left_names, left, names) else names
    val stake = reminder.stakeMinutes
    val text = if (stake > 0) resources.getQuantityString(R.plurals.reminder_check_in_stake, stake, listed, stake) else listed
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
  // shop's skip pass, which gives them back too and keeps the streak. A week or month short has no
  // Done: which day was done isn't known.
  private fun missed(reminder: Reminder.Missed): NotificationCompat.Builder {
    val habit = reminder.habit
    val texts = when (reminder.ended) {
      Misses.Settles.AT_TIME_END -> R.plurals.reminder_missed_text
      Misses.Settles.AT_DAY_END -> R.plurals.reminder_missed_day_end_text
      Misses.Settles.AT_PERIOD_END -> R.plurals.reminder_missed_period_text
    }
    val text = resources.getQuantityString(texts, reminder.minutes, reminder.minutes)
    val builder = builder(NUDGES_CHANNEL, reminder.kind, toHabits = true)
      .setContentTitle(resources.getString(R.string.reminder_missed, habit.name, reminder.minutes))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
    if (reminder.ended != Misses.Settles.AT_PERIOD_END) {
      builder.addAction(0, resources.getString(R.string.reminder_done), action(ReminderActionsReceiver.done(context, habit.id, reminder.day), "done", habit.id))
    }
    return builder.addAction(
      0,
      resources.getString(R.string.quick_shop_skip, Pass.SKIP.price.toString()),
      action(ReminderActionsReceiver.skipPass(context, habit.id, reminder.day), "skip", habit.id),
    )
  }

  // "Your week in review": the musts kept, against the week before, and the one to rescue; it opens
  // the review.
  private fun review(reminder: Reminder.Review): NotificationCompat.Builder {
    val kept = reminder.keptPercent
    val before = reminder.beforePercent
    val musts = when {
      kept == null -> null
      before == null || before == kept -> resources.getString(R.string.review_notification_kept, kept)
      kept > before -> resources.getString(R.string.review_notification_up, kept, before)
      else -> resources.getString(R.string.review_notification_down, kept, before)
    }
    val rescue = reminder.rescue?.let { resources.getString(R.string.review_notification_rescue, it) }
    val text = listOfNotNull(musts, rescue).joinToString(" ").ifEmpty { resources.getString(R.string.review_notification_text) }
    val intent = ReviewActivity.intent(context, reminder.thursday).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return builder(CHECK_IN_CHANNEL, reminder.kind)
      .setContentTitle(resources.getString(R.string.review_notification_title))
      .setContentText(text)
      .setStyle(NotificationCompat.BigTextStyle().bigText(text))
      .setContentIntent(PendingIntent.getActivity(context, reminder.kind.hashCode(), intent, INTENT_FLAGS))
  }

  // A title and a text, opening the app, on the Habits tab [toHabits].
  private fun plain(reminder: Reminder, message: Pair<String, String>, toHabits: Boolean = false): NotificationCompat.Builder =
    builder(CHECK_IN_CHANNEL.takeIf { reminder is Reminder.Welcome } ?: NUDGES_CHANNEL, reminder.kind, toHabits)
      .setContentTitle(message.first)
      .setContentText(message.second)
      .setStyle(NotificationCompat.BigTextStyle().bigText(message.second))

  private fun nudge(reminder: Reminder, title: String, text: String): NotificationCompat.Builder {
    val habit = when (reminder) {
      is Reminder.WindowEnding -> reminder.habit
      is Reminder.Slipping -> reminder.habit
      is Reminder.CheckIn, is Reminder.Missed, is Reminder.MissedDay, is Reminder.Review, is Reminder.Welcome -> null
    }
    val builder = builder(NUDGES_CHANNEL, reminder.kind).setContentTitle(title).setContentText(text)
    habit?.let {
      builder.addAction(0, resources.getString(R.string.reminder_done), action(ReminderActionsReceiver.done(context, it.id), "done", it.id))
      builder.addAction(0, resources.getString(R.string.reminder_mute), action(ReminderActionsReceiver.mute(context, it.id), "mute", it.id))
    }
    return builder
  }

  private fun builder(channel: String, kind: String, toHabits: Boolean = false): NotificationCompat.Builder =
    NotificationCompat.Builder(context, channel)
      .setSmallIcon(R.drawable.ic_notification)
      .setColor(ContextCompat.getColor(context, R.color.widget_primary))
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .setContentIntent(open(kind, toHabits))
      .setAutoCancel(true)

  // The app, on Today, or on the Habits tab for a miss, to save it; the kind goes with it, so the
  // journal knows which reminder was tapped.
  private fun open(kind: String, toHabits: Boolean): PendingIntent {
    val intent = Intent(context, MainActivity::class.java)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
      .putExtra(EXTRA_OPENED, kind)
    if (toHabits) intent.putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_HABITS)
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

// "3 musts missed yesterday: −30 min", with their names; it opens the Habits tab, where each can be
// saved.
private fun missedDayMessage(resources: Resources, reminder: Reminder.MissedDay): Pair<String, String> {
  val count = reminder.habits.size
  val names = reminder.habits.joinToString(resources.getString(R.string.reminder_names_separator)) { it.name }
  return resources.getQuantityString(R.plurals.reminder_missed_day, count, count, reminder.minutes) to
    resources.getString(R.string.reminder_missed_day_text, names)
}

// "Welcome back": the streaks that waited, the missed day each has to spare, and the pace to get
// back to.
private fun welcomeMessage(resources: Resources, reminder: Reminder.Welcome): Pair<String, String> {
  val held = reminder.held.joinToString(resources.getString(R.string.reminder_names_separator)) {
    resources.getQuantityString(R.plurals.welcome_streak, it.days, isolated(it.name), it.days)
  }
  val text = if (held.isEmpty()) resources.getString(R.string.welcome_text) else resources.getString(R.string.welcome_text_held, held)
  return resources.getQuantityString(R.plurals.welcome_title, reminder.daysAway, reminder.daysAway) to text
}
