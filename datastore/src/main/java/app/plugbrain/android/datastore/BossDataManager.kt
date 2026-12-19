package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val FIGHT_KEY = stringPreferencesKey("boss_fight")
private val FIGHT_END_KEY = longPreferencesKey("boss_fight_end")
private val FIGHT_RESULTS_KEY = stringPreferencesKey("boss_results")

/** The boss fight on, as the text the habits module writes, or null between fights. */
fun DataStore<Preferences>.getFight(): Flow<String?> = data.map { it[FIGHT_KEY] }.distinctUntilChanged()

/** The last day of the fight on, or null between fights: blocking reads only this. */
fun DataStore<Preferences>.getFightEnd(): Flow<Long?> = data.map { it[FIGHT_END_KEY] }.distinctUntilChanged()

/** Every fight settled, as the text the habits module writes, or null before the first. */
fun DataStore<Preferences>.getFightResults(): Flow<String?> = data.map { it[FIGHT_RESULTS_KEY] }.distinctUntilChanged()

/** Starts the fight [fight], which ends after [end]. */
suspend fun DataStore<Preferences>.startFight(fight: String, end: Long) {
  edit { prefs ->
    prefs[FIGHT_KEY] = fight
    prefs[FIGHT_END_KEY] = end
  }
}

/** Ends the fight on, with every fight settled now [results], in one go. */
suspend fun DataStore<Preferences>.settleFight(results: String) {
  edit { prefs ->
    prefs.remove(FIGHT_KEY)
    prefs.remove(FIGHT_END_KEY)
    prefs[FIGHT_RESULTS_KEY] = results
  }
}
