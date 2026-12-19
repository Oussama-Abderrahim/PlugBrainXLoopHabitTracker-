package app.plugbrain.android.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.R
import app.plugbrain.android.datastore.getFight
import app.plugbrain.android.datastore.getWidgetHabits
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.ui.challenges.ChallengeActivity
import app.plugbrain.android.ui.main.MainActivity
import app.plugbrain.android.ui.today.presentation.todayHabits
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.startOfNextDay
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val UPDATE_INTENT_FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

// Past midnight by this much, so the new day has surely started.
private const val NEW_DAY_DELAY_MILLIS = 60_000L

/**
 * Draws the home-screen widgets, the habit and health ones from the tracker and the time bank one from the bank,
 * and keeps them up to date: on every change while the app runs, and again after midnight.
 */
class HomeWidgets(
  private val context: Context,
  private val tracker: TrackerRepository,
  private val dataStore: DataStore<Preferences>,
  private val timeBank: TimeBankAccess,
  private val clock: Clock,
  private val boss: BossRepository,
) {
  private val manager: AppWidgetManager get() = AppWidgetManager.getInstance(context)

  /** Redraws the habit widgets [ids], all of them by default. */
  suspend fun updateHabits(ids: IntArray = idsOf(HabitWidgetProvider::class.java)) {
    if (ids.isEmpty()) return
    val checks = tracker.current()
    val habits = dataStore.getWidgetHabits().first()
    val today = clock.today()
    ids.forEach { widgetId ->
      val state = habits[widgetId]?.let { habitWidgetState(checks, it, today, firstDayOfWeek()) }
      val views = habitWidgetViews(context, state)
      val tap = if (state != null) flipIntent(widgetId, state.habitId) else pickIntent(widgetId)
      views.setOnClickPendingIntent(R.id.widget_habit_root, tap)
      manager.updateAppWidget(widgetId, views)
    }
    scheduleNewDay()
  }

  /** Redraws the time bank widgets [ids], all of them by default. */
  suspend fun updateTimeBank(ids: IntArray = idsOf(TimeBankWidgetProvider::class.java)) {
    if (ids.isEmpty()) return
    val views = timeBankWidgetViews(context, timeBank.balance().first())
    views.setOnClickPendingIntent(R.id.widget_bank_info, activityIntent(MainActivity::class.java))
    // The challenge screen without an app earns time ahead.
    views.setOnClickPendingIntent(R.id.widget_bank_earn, activityIntent(ChallengeActivity::class.java))
    ids.forEach { manager.updateAppWidget(it, views) }
    scheduleNewDay()
  }

  /** Redraws the health widgets [ids], all of them by default. */
  suspend fun updateHealth(ids: IntArray = idsOf(HealthWidgetProvider::class.java)) {
    if (ids.isEmpty()) return
    val state = HealthWidgetState.of(todayHabits(tracker.current(), clock.today(), firstDayOfWeek()), boss.status.first())
    val views = healthWidgetViews(context, state)
    views.setOnClickPendingIntent(R.id.widget_health_root, activityIntent(MainActivity::class.java))
    ids.forEach { manager.updateAppWidget(it, views) }
    scheduleNewDay()
  }

  suspend fun updateAll() {
    updateHabits()
    updateHealth()
    updateTimeBank()
  }

  /** Redraws the widgets on every change to the tracker or the time bank, for as long as [scope] lives. */
  fun keepUpdated(scope: CoroutineScope) {
    scope.launch {
      tracker.tracker.collect {
        updateHabits()
        updateHealth()
      }
    }
    scope.launch { timeBank.balance().collect { updateTimeBank() } }
    // A fight picked or settled changes the boss on the health widget.
    scope.launch { dataStore.getFight().collect { updateHealth() } }
  }

  private fun idsOf(provider: Class<*>): IntArray = manager.getAppWidgetIds(ComponentName(context, provider))

  // One per widget: the request code keeps them apart, as their intents differ only by extras.
  private fun flipIntent(widgetId: Int, habitId: String): PendingIntent =
    PendingIntent.getBroadcast(context, widgetId, WidgetActionsReceiver.flip(context, habitId), UPDATE_INTENT_FLAGS)

  private fun pickIntent(widgetId: Int): PendingIntent {
    val intent = Intent(context, HabitWidgetConfigActivity::class.java)
      .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return PendingIntent.getActivity(context, widgetId, intent, UPDATE_INTENT_FLAGS)
  }

  private fun activityIntent(activity: Class<*>): PendingIntent =
    PendingIntent.getActivity(context, 0, Intent(context, activity).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), UPDATE_INTENT_FLAGS)

  // Inexact, so it needs no permission: a widget can show yesterday for a few minutes after midnight.
  private fun scheduleNewDay() {
    val alarms = context.getSystemService(AlarmManager::class.java) ?: return
    val newDay = PendingIntent.getBroadcast(context, 0, WidgetActionsReceiver.newDay(context), UPDATE_INTENT_FLAGS)
    alarms.set(AlarmManager.RTC, clock.startOfNextDay(clock.now()) + NEW_DAY_DELAY_MILLIS, newDay)
  }
}
