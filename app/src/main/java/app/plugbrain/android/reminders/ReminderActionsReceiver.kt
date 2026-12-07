package app.plugbrain.android.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.ui.today.gameMessage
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

  override fun onReceive(context: Context, intent: Intent) {
    val habitId = intent.getStringExtra(EXTRA_HABIT_ID)
    val app = context.applicationContext
    when (intent.action) {
      ACTION_CHECK -> runAsync { reminders.check() }
      ACTION_DONE -> habitId?.let { runAsync { toastWon(app, reminders.done(it)) } }
      ACTION_MUTE -> habitId?.let { runAsync { reminders.mute(it) } }
    }
  }

  companion object {
    private const val ACTION_CHECK = "app.plugbrain.android.reminders.CHECK"
    private const val ACTION_DONE = "app.plugbrain.android.reminders.DONE"
    private const val ACTION_MUTE = "app.plugbrain.android.reminders.MUTE"
    private const val EXTRA_HABIT_ID = "app.plugbrain.android.reminders.HABIT_ID"

    fun check(context: Context): Intent = Intent(context, ReminderActionsReceiver::class.java).setAction(ACTION_CHECK)

    fun done(context: Context, habitId: String): Intent =
      Intent(context, ReminderActionsReceiver::class.java).setAction(ACTION_DONE).putExtra(EXTRA_HABIT_ID, habitId)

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
