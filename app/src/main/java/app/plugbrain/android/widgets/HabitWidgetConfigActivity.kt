package app.plugbrain.android.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.lifecycleScope
import app.plugbrain.android.datastore.setWidgetHabit
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.ui.theme.PlugBrainTheme
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** Opens when a habit widget is added, or tapped once its habit is gone: picks the habit it ticks. */
class HabitWidgetConfigActivity : ComponentActivity() {
  private val tracker: TrackerRepository by inject()
  private val habitRepository: HabitRepository by inject()
  private val dataStore: DataStore<Preferences> by inject()
  private val widgets: HomeWidgets by inject()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    // Until a habit is picked: backing out of adding a widget then leaves none behind.
    setResult(RESULT_CANCELED, result(widgetId))
    if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      finish()
      return
    }
    enableEdgeToEdge()
    setContent {
      PlugBrainTheme {
        val choices by produceState<List<HabitChoice>?>(initialValue = null) {
          value = habitChoices(tracker.current(), habitRepository.habits())
        }
        HabitWidgetPicker(choices = choices, onPick = { pick(widgetId, it) }, onClose = ::finish)
      }
    }
  }

  private fun pick(widgetId: Int, habitId: String) {
    lifecycleScope.launch {
      dataStore.setWidgetHabit(widgetId, habitId)
      widgets.updateHabits(intArrayOf(widgetId))
      setResult(RESULT_OK, result(widgetId))
      finish()
    }
  }

  private fun result(widgetId: Int) = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
}
