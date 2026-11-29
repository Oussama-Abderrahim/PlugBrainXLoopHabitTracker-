package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val HABIT_PROGRESS_PREFIX = "habit_progress_"
private const val DAY_SEPARATOR = ':'
private val LAST_HABIT_KEY = stringPreferencesKey("last_habit_id")

private fun habitProgressKey(habitId: String) = stringPreferencesKey(HABIT_PROGRESS_PREFIX + habitId)

/**
 * Steps done on [day] (an epoch day) by habit id, such as 60 تسبيح of 100. Each habit keeps only its
 * latest day, saved as "day:count", so the map starts empty every day without clearing anything.
 */
fun DataStore<Preferences>.getHabitProgress(day: Long): Flow<Map<String, Int>> =
  data.map { prefs ->
    prefs.asMap().entries.mapNotNull { (key, value) ->
      val habitId = key.name.takeIf { it.startsWith(HABIT_PROGRESS_PREFIX) }?.removePrefix(HABIT_PROGRESS_PREFIX)
      val count = (value as? String)?.let { decodeProgress(it, day) }
      if (habitId != null && count != null) habitId to count else null
    }.toMap()
  }

suspend fun DataStore<Preferences>.setHabitProgress(habitId: String, day: Long, count: Int) {
  edit { prefs -> prefs[habitProgressKey(habitId)] = "$day$DAY_SEPARATOR$count" }
}

/** The habit asked last, so the next block asks another one when it can. */
fun DataStore<Preferences>.getLastHabitId(): Flow<String?> = data.map { it[LAST_HABIT_KEY] }

suspend fun DataStore<Preferences>.setLastHabitId(habitId: String) {
  edit { prefs -> prefs[LAST_HABIT_KEY] = habitId }
}

private fun decodeProgress(saved: String, day: Long): Int? {
  val savedDay = saved.substringBefore(DAY_SEPARATOR).toLongOrNull()
  return saved.substringAfter(DAY_SEPARATOR, missingDelimiterValue = "").toIntOrNull()?.takeIf { savedDay == day }
}
