package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val CLOSED_DAY_KEY = longPreferencesKey("journal_closed_day")
private val BACKUP_FOLDER_KEY = stringPreferencesKey("backup_folder")
private val LAST_BACKUP_KEY = longPreferencesKey("last_backup_at")

/** The last day whose numbers the journal has, as an epoch day; null before the first. */
fun DataStore<Preferences>.getClosedDay(): Flow<Long?> = data.map { it[CLOSED_DAY_KEY] }

suspend fun DataStore<Preferences>.setClosedDay(day: Long) {
  edit { it[CLOSED_DAY_KEY] = day }
}

/** The folder a backup is written to every day, as a document tree uri; null when off. */
fun DataStore<Preferences>.getBackupFolder(): Flow<String?> = data.map { it[BACKUP_FOLDER_KEY] }

suspend fun DataStore<Preferences>.setBackupFolder(uri: String?) {
  edit { prefs -> if (uri == null) prefs.remove(BACKUP_FOLDER_KEY) else prefs[BACKUP_FOLDER_KEY] = uri }
}

/** When the last backup was written, in epoch milliseconds; null before the first. */
fun DataStore<Preferences>.getLastBackup(): Flow<Long?> = data.map { it[LAST_BACKUP_KEY] }

suspend fun DataStore<Preferences>.setLastBackup(at: Long) {
  edit { it[LAST_BACKUP_KEY] = at }
}
