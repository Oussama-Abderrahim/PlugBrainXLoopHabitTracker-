package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val MISSES_KEY = stringPreferencesKey("missed_habits")

/** The missed habits settled lately, as the text the habits module writes, or null before any look. */
fun DataStore<Preferences>.getMissedHabits(): Flow<String?> = data.map { it[MISSES_KEY] }

suspend fun DataStore<Preferences>.setMissedHabits(text: String) {
  edit { it[MISSES_KEY] = text }
}
