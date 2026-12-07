package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.datastore.model.UserSettings
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val BLOCKED_APPS_KEY = stringSetPreferencesKey("blocked_apps")
private val DAY_START_KEY = stringPreferencesKey("day_start")

/**
 * When each day starts, midnight unless the user moved it: app limits, the time bank and today's
 * habits start over then. A change waits for tomorrow, so it can't start a fresh day on the spot.
 */
fun DataStore<Preferences>.getDayStart(): Flow<DayLocked<LocalTime>> = data.map(::savedDayStart)

/** Moves the day start on [today]: today keeps the start it has, [time] applies from tomorrow. */
suspend fun DataStore<Preferences>.setDayStart(time: LocalTime, today: Long) {
  edit { prefs ->
    val changed = savedDayStart(prefs).changedTo(time, today)
    prefs[DAY_START_KEY] = encodeDayLocked(changed.map { it.toSecondOfDay() / SECONDS_PER_MINUTE })
  }
}

// Saved as minutes after midnight.
private fun savedDayStart(prefs: Preferences): DayLocked<LocalTime> =
  prefs[DAY_START_KEY]
    ?.let { saved -> decodeDayLocked(saved) { it.toIntOrNull() } }
    ?.takeIf { it.current in MINUTES_PER_DAY_RANGE && (it.next ?: 0) in MINUTES_PER_DAY_RANGE }
    ?.map { LocalTime.ofSecondOfDay(it * SECONDS_PER_MINUTE.toLong()) }
    ?: DayLocked(LocalTime.MIDNIGHT)

private const val SECONDS_PER_MINUTE = 60
private val MINUTES_PER_DAY_RANGE = 0 until 24 * 60

fun DataStore<Preferences>.getUserSettings(): Flow<UserSettings> =
  data.map {
    UserSettings(distractiveApps = it[BLOCKED_APPS_KEY] ?: emptySet())
  }

suspend fun DataStore<Preferences>.addDistractiveApp(packageName: String) {
  edit { preferences ->
    preferences[BLOCKED_APPS_KEY] = (preferences[BLOCKED_APPS_KEY] ?: emptySet()) + packageName
  }
}

suspend fun DataStore<Preferences>.removeDistractiveApp(packageName: String) {
  edit { preferences ->
    preferences[BLOCKED_APPS_KEY] = (preferences[BLOCKED_APPS_KEY] ?: emptySet()) - packageName
  }
}
