package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val STOPPED_TOLD_KEY = longPreferencesKey("blocking_stopped_told")

/** The half day the last notice that blocking stopped was shown in, or null before any. */
fun DataStore<Preferences>.getStoppedToldIn(): Flow<Long?> = data.map { it[STOPPED_TOLD_KEY] }

suspend fun DataStore<Preferences>.setStoppedToldIn(halfDay: Long) {
  edit { it[STOPPED_TOLD_KEY] = halfDay }
}
