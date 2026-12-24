package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val COMEBACK_TOLD_KEY = longPreferencesKey("comeback_told")

/** The last day away, as an epoch day, of the last stretch whose welcome back was told; null before the first. */
fun DataStore<Preferences>.getComebackTold(): Flow<Long?> = data.map { it[COMEBACK_TOLD_KEY] }

suspend fun DataStore<Preferences>.setComebackTold(lastDayAway: Long) {
  edit { it[COMEBACK_TOLD_KEY] = lastDayAway }
}
