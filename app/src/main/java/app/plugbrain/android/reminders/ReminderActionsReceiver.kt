package app.plugbrain.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.ui.today.gameMessage
import app.plugbrain.android.watch.BlockingWatch
import app.plugbrain.android.widgets.runAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** The reminders' own broadcasts, which other apps can't send: the alarm to look again, and the buttons. */
class ReminderActionsReceiver :
  BroadcastReceiver(),
  KoinComponent {
  private val reminders: Reminders by inject()
  private val watch: BlockingWatch by inject()

  override fun onReceive(context: Context, intent: Intent) {
    val habitId = intent.getStringExtra(EXTRA_HABIT_ID)
    // A miss of last night's time of day is ticked on its own day; any other button ticks today.
    val day = intent.getLongExtra(EXTRA_DAY, NO_DAY).takeIf { it != NO_DAY }
    val app = context.applicationContext
    when (intent.action) {
      // Awake for the alarm anyway: a look whether blocking still runs costs nothing more.
      ACTION_CHECK -> runAsync {
        reminders.check()
        watch.look()
      }
      ACTION_DONE -> habitId?.let { runAsync { toastWon(app, reminders.done(it, day)) } }
      ACTION_IN_TIME -> habitId?.let { runAsync { toastWon(app, reminders.done(it, day, inTime = true)) } }
      ACTION_MUTE -> habitId?.let { runAsync { reminders.mute(it) } }
    }
  }

  companion object {
    private const val ACTION_CHECK = "app.plugbrain.android.reminders.CHECK"
    private const val ACTION_DONE = "app.plugbrain.android.reminders.DONE"
    private const val ACTION_MUTE = "app.plugbrain.android.reminders.MUTE"
    private const val ACTION_IN_TIME = "app.plugbrain.android.reminders.IN_TIME"
    private const val EXTRA_HABIT_ID = "app.plugbrain.android.reminders.HABIT_ID"
    private const val EXTRA_DAY = "app.plugbrain.android.reminders.DAY"
    private const val NO_DAY = Long.MIN_VALUE

    fun check(context: Context): Intent = Intent(context, ReminderActionsReceiver::class.java).setAction(ACTION_CHECK)

    /** Done, on [day], or today when null. */
    fun done(context: Context, habitId: String, day: Long? = null): Intent =
      Intent(context, ReminderActionsReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_HABIT_ID, habitId)
        .apply { day?.let { putExtra(EXTRA_DAY, it) } }

    /** Done in time on [day], ticked late: the miss's minutes come back. */
    fun doneInTime(context: Context, habitId: String, day: Long): Intent =
      Intent(context, ReminderActionsReceiver::class.java).setAction(ACTION_IN_TIME).putExtra(EXTRA_HABIT_ID, habitId).putExtra(EXTRA_DAY, day)

    fun mute(context: Context, habitId: String): Intent =
      Intent(context, ReminderActionsReceiver::class.java).setAction(ACTION_MUTE).putExtra(EXTRA_HABIT_ID, habitId)
  }
}

/** What a tick away from the app won (a full row, a perfect day, a level), as a toast. */
internal suspend fun toastWon(context: Context, won: List<GameEvent>) {
  if (won.isEmpty()) return
  val message = won.joinToString("\n") { gameMessage(context.resources, it) }
  withContext(Dispatchers.Main) { Toast.makeText(context, message, Toast.LENGTH_LONG).show() }
}
