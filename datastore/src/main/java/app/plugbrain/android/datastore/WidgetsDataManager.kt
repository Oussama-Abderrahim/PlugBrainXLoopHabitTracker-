package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val WIDGET_HABIT_PREFIX = "widget_habit_"

private fun widgetHabitKey(widgetId: Int) = stringPreferencesKey(WIDGET_HABIT_PREFIX + widgetId)

/** The habit each home-screen habit widget shows, by widget id. */
fun DataStore<Preferences>.getWidgetHabits(): Flow<Map<Int, String>> =
  data.map { prefs ->
    prefs.asMap().entries.mapNotNull { (key, value) ->
      val widgetId = key.name.takeIf { it.startsWith(WIDGET_HABIT_PREFIX) }?.removePrefix(WIDGET_HABIT_PREFIX)?.toIntOrNull()
      val habitId = value as? String
      if (widgetId != null && habitId != null) widgetId to habitId else null
    }.toMap()
  }

suspend fun DataStore<Preferences>.setWidgetHabit(widgetId: Int, habitId: String) {
  edit { prefs -> prefs[widgetHabitKey(widgetId)] = habitId }
}

/** Forgets the habits of widgets removed from the home screen. */
suspend fun DataStore<Preferences>.removeWidgetHabits(widgetIds: Collection<Int>) {
  edit { prefs -> widgetIds.forEach { prefs.remove(widgetHabitKey(it)) } }
}
