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
private val WAGER_KEY = stringPreferencesKey("boss_wager")
private val CLOSED_APP_KEY = stringPreferencesKey("boss_closed_app")
private val CLOSED_DAY_KEY = longPreferencesKey("boss_closed_day")
private val RAID_KEY = stringPreferencesKey("boss_raid")
private val GAME_START_KEY = longPreferencesKey("boss_game_start")

/** The boss fight on, as the text the habits module writes, or null between fights. */
fun DataStore<Preferences>.getFight(): Flow<String?> = data.map { it[FIGHT_KEY] }.distinctUntilChanged()

/** The last day of the fight on, or null between fights: blocking reads only this. */
fun DataStore<Preferences>.getFightEnd(): Flow<Long?> = data.map { it[FIGHT_END_KEY] }.distinctUntilChanged()

/** Every fight settled, as the text the habits module writes, or null before the first. */
fun DataStore<Preferences>.getFightResults(): Flow<String?> = data.map { it[FIGHT_RESULTS_KEY] }.distinctUntilChanged()

/** The app wagered on the fight on: closed all the next day if the fight is lost. */
fun DataStore<Preferences>.getWager(): Flow<String?> = data.map { it[WAGER_KEY] }.distinctUntilChanged()

/** The app closed all day for a wager lost, and that day; null when there's none. */
fun DataStore<Preferences>.getClosedApp(): Flow<Pair<String, Long>?> = data.map { prefs ->
  val app = prefs[CLOSED_APP_KEY]
  val day = prefs[CLOSED_DAY_KEY]
  if (app != null && day != null) app to day else null
}.distinctUntilChanged()

/** Starts the fight [fight], which ends after [end], with [wager] staked on it, or none. */
suspend fun DataStore<Preferences>.startFight(fight: String, end: Long, wager: String? = null) {
  edit { prefs ->
    prefs[FIGHT_KEY] = fight
    prefs[FIGHT_END_KEY] = end
    if (wager != null) prefs[WAGER_KEY] = wager else prefs.remove(WAGER_KEY)
  }
}

/**
 * Ends the fight on, with every fight settled now [results], in one go; [closed], an app and a
 * day, when the fight was lost with an app wagered.
 */
suspend fun DataStore<Preferences>.settleFight(results: String, closed: Pair<String, Long>? = null) {
  edit { prefs ->
    prefs.remove(FIGHT_KEY)
    prefs.remove(FIGHT_END_KEY)
    prefs.remove(WAGER_KEY)
    prefs[FIGHT_RESULTS_KEY] = results
    if (closed != null) {
      prefs[CLOSED_APP_KEY] = closed.first
      prefs[CLOSED_DAY_KEY] = closed.second
    }
  }
}

/** The month's raid on, as the text the habits module writes, or null when there's none. */
fun DataStore<Preferences>.getRaid(): Flow<String?> = data.map { it[RAID_KEY] }.distinctUntilChanged()

/** Starts the month's raid [raid]. */
suspend fun DataStore<Preferences>.startRaid(raid: String) {
  edit { it[RAID_KEY] = raid }
}

/** Ends the raid on, with every fight settled now [results], in one go. */
suspend fun DataStore<Preferences>.settleRaid(results: String) {
  edit { prefs ->
    prefs.remove(RAID_KEY)
    prefs[FIGHT_RESULTS_KEY] = results
  }
}

/** The day the first fight started, from which the records count; null before it's known. */
fun DataStore<Preferences>.getGameStart(): Flow<Long?> = data.map { it[GAME_START_KEY] }.distinctUntilChanged()

/** Keeps [day] as the day the game started. */
suspend fun DataStore<Preferences>.setGameStart(day: Long) {
  edit { it[GAME_START_KEY] = day }
}
