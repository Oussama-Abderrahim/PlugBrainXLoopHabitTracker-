package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val BRAIN_FROM_KEY = longPreferencesKey("brain_counts_from")
private val MISSES_KEY = stringPreferencesKey("missed_habits")

/** The epoch day the Brain's XP counts from, or null before it was set. */
fun DataStore<Preferences>.getBrainCountsFrom(): Flow<Long?> = data.map { it[BRAIN_FROM_KEY] }

suspend fun DataStore<Preferences>.setBrainCountsFrom(day: Long) {
  edit { it[BRAIN_FROM_KEY] = day }
}

/** The missed habits settled lately, as the text the habits module writes, or null before any look. */
fun DataStore<Preferences>.getMissedHabits(): Flow<String?> = data.map { it[MISSES_KEY] }

suspend fun DataStore<Preferences>.setMissedHabits(text: String) {
  edit { it[MISSES_KEY] = text }
}
