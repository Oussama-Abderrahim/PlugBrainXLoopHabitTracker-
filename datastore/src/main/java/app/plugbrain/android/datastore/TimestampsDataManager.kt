package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import app.plugbrain.android.datastore.model.Timestamps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val LAST_USAGE_TIME_KEY = longPreferencesKey("last_usage_time")

fun DataStore<Preferences>.getTimestamps(): Flow<Timestamps> =
  data.map {
    Timestamps(
      lastUsage = it[LAST_USAGE_TIME_KEY],
    )
  }

suspend fun DataStore<Preferences>.setLastUsageTime(millis: Long) =
  setTimestamp(LAST_USAGE_TIME_KEY, millis)

private suspend fun DataStore<Preferences>.setTimestamp(key: Preferences.Key<Long>, millis: Long) {
  edit { prefs -> prefs[key] = millis }
}
