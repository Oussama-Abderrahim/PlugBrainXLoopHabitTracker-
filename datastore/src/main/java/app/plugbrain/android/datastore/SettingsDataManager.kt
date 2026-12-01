package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.datastore.model.UserSettings
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val BLOCKED_APPS_KEY = stringSetPreferencesKey("blocked_apps")
val BLOCK_INTERVAL_KEY = intPreferencesKey("block_interval")
val MINIMAL_DIFFICULTY_KEY = intPreferencesKey("minimal_difficulty")
val PROGRESSIVE_DIFFICULTY_KEY = intPreferencesKey("progressive_difficulty")
val BLOCK_APPS_TOGGLE_KEY = booleanPreferencesKey("block_apps_toggle")
val CHALLENGE_ON_APP_OPEN_KEY = booleanPreferencesKey("challenge_on_app_open")
private val DAY_START_KEY = stringPreferencesKey("day_start")

const val DEFAULT_BLOCK_INTERVAL = 5

// Matches the Beginner preset, so onboarding and the min difficulty sheet start on it.
const val DEFAULT_MINIMAL_DIFFICULTY = 0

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
    UserSettings(
      blockInterval = it[BLOCK_INTERVAL_KEY] ?: DEFAULT_BLOCK_INTERVAL,
      distractiveApps = it[BLOCKED_APPS_KEY] ?: emptySet(),
      selectedMinimalDifficulty = it[MINIMAL_DIFFICULTY_KEY] ?: DEFAULT_MINIMAL_DIFFICULTY,
      currentDifficultyLevel = it[PROGRESSIVE_DIFFICULTY_KEY] ?: it[MINIMAL_DIFFICULTY_KEY] ?: DEFAULT_MINIMAL_DIFFICULTY,
      challengeOnAppOpen = it[CHALLENGE_ON_APP_OPEN_KEY] ?: false,
    )
  }

suspend fun DataStore<Preferences>.setBlockInterval(interval: Int) {
  edit { prefs -> prefs[BLOCK_INTERVAL_KEY] = interval }
}

suspend fun DataStore<Preferences>.setChallengeOnAppOpen(enabled: Boolean) {
  edit { prefs -> prefs[CHALLENGE_ON_APP_OPEN_KEY] = enabled }
}

suspend fun DataStore<Preferences>.setSelectedMinimalDifficulty(minDifficulty: Int) {
  edit { prefs -> prefs[MINIMAL_DIFFICULTY_KEY] = minDifficulty }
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

// TODO Extract in a different file
fun DataStore<Preferences>.getBlockAppsToggle() = data
  .map { preferences ->
    preferences[BLOCK_APPS_TOGGLE_KEY]
  }

suspend fun DataStore<Preferences>.updateBlockAppsToggle(isBlocked: Boolean) {
  edit { prefs ->
    prefs[BLOCK_APPS_TOGGLE_KEY] = isBlocked
  }
}

fun DataStore<Preferences>.getProgressiveDifficulty() = data
  .map { preferences ->
    preferences[PROGRESSIVE_DIFFICULTY_KEY] ?: preferences[MINIMAL_DIFFICULTY_KEY] ?: DEFAULT_MINIMAL_DIFFICULTY
  }

suspend fun DataStore<Preferences>.decrementProgressiveDifficulty(steps: Int = 1) {
  edit { prefs ->
    val minDifficulty = prefs[MINIMAL_DIFFICULTY_KEY] ?: DEFAULT_MINIMAL_DIFFICULTY
    val current = prefs[PROGRESSIVE_DIFFICULTY_KEY] ?: minDifficulty

    val newValue = (current - steps).coerceAtLeast(minDifficulty)
    prefs[PROGRESSIVE_DIFFICULTY_KEY] = newValue
  }
}

suspend fun DataStore<Preferences>.incrementProgressiveDifficulty(maxDifficulty: Int) {
  edit { prefs ->
    val current = prefs[PROGRESSIVE_DIFFICULTY_KEY] ?: prefs[MINIMAL_DIFFICULTY_KEY] ?: DEFAULT_MINIMAL_DIFFICULTY
    val newValue = (current + 1).coerceAtMost(maxDifficulty)
    prefs[PROGRESSIVE_DIFFICULTY_KEY] = newValue
  }
}
