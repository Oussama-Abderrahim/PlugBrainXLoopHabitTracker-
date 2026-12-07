package app.plugbrain.android.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.removeWidgetHabits
import app.plugbrain.android.habits.journal.JournalSource
import app.plugbrain.android.reminders.toastWon
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

/** The home-screen widget that ticks one habit. */
class HabitWidgetProvider :
  AppWidgetProvider(),
  KoinComponent {
  private val widgets: HomeWidgets by inject()
  private val dataStore: DataStore<Preferences> by inject()

  override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = runAsync { widgets.updateHabits(ids) }

  override fun onDeleted(context: Context, ids: IntArray) = runAsync { dataStore.removeWidgetHabits(ids.toList()) }
}

/** The home-screen widget with today's musts done, the habits that need you and the Brain's level. */
class HealthWidgetProvider :
  AppWidgetProvider(),
  KoinComponent {
  private val widgets: HomeWidgets by inject()

  override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = runAsync { widgets.updateHealth(ids) }
}

/** The home-screen widget with today's time bank. */
class TimeBankWidgetProvider :
  AppWidgetProvider(),
  KoinComponent {
  private val widgets: HomeWidgets by inject()

  override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = runAsync { widgets.updateTimeBank(ids) }
}

/** The widgets' own broadcasts, which other apps can't send: a habit tapped, and a new day. */
class WidgetActionsReceiver :
  BroadcastReceiver(),
  KoinComponent {
  private val widgets: HomeWidgets by inject()
  private val ticks: HabitTicks by inject()
  private val clock: Clock by inject()

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ACTION_FLIP -> intent.getStringExtra(EXTRA_HABIT_ID)?.let { habitId ->
        runAsync {
          val won = ticks.flip(habitId, clock.today(), JournalSource.WIDGET)
          widgets.updateAll()
          toastWon(context.applicationContext, won)
        }
      }
      ACTION_NEW_DAY -> runAsync { widgets.updateAll() }
    }
  }

  companion object {
    private const val ACTION_FLIP = "app.plugbrain.android.widgets.FLIP"
    private const val ACTION_NEW_DAY = "app.plugbrain.android.widgets.NEW_DAY"
    private const val EXTRA_HABIT_ID = "app.plugbrain.android.widgets.HABIT_ID"

    fun flip(context: Context, habitId: String): Intent =
      Intent(context, WidgetActionsReceiver::class.java).setAction(ACTION_FLIP).putExtra(EXTRA_HABIT_ID, habitId)

    fun newDay(context: Context): Intent = Intent(context, WidgetActionsReceiver::class.java).setAction(ACTION_NEW_DAY)
  }
}

/**
 * Runs [block] off the main thread, keeping the broadcast alive until done. A failure is logged and
 * never crashes the process, which also runs the blocking service.
 */
internal fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
  val pending = goAsync()
  val logged = CoroutineExceptionHandler { _, error -> Timber.e(error, "Broadcast failed") }
  CoroutineScope(Dispatchers.Default + logged).launch {
    try {
      block()
    } finally {
      pending.finish()
    }
  }
}
