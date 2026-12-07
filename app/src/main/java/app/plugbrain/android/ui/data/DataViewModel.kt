package app.plugbrain.android.ui.data

import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.datastore.getLastBackup
import app.plugbrain.android.stats.BackupFolder
import app.plugbrain.android.stats.DataExport
import app.plugbrain.android.stats.JournalRepository
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * What the journal holds and where it's backed up.
 *
 * @param firstDay the epoch day the journal starts on; null while it's empty.
 * @param backupFolder the daily backup's folder name; null when it's off.
 * @param lastBackup when the backup was last written, in epoch milliseconds.
 */
data class DataState(
  val firstDay: Long? = null,
  val entries: Int = 0,
  val backupFolder: String? = null,
  val lastBackup: Long? = null,
)

/** The "Your data" sheet: the journal's size, an export now, and the daily backup's folder. */
class DataViewModel(
  private val journal: JournalRepository,
  private val export: DataExport,
  private val backup: BackupFolder,
  private val dataStore: DataStore<Preferences>,
) : ViewModel() {
  private val _state = MutableStateFlow<DataState?>(null)
  val state: StateFlow<DataState?> = _state

  fun refresh() {
    viewModelScope.launch {
      val summary = journal.summary()
      _state.value = DataState(
        firstDay = summary?.firstDay,
        entries = summary?.entries ?: 0,
        backupFolder = backup.folderName(),
        lastBackup = dataStore.getLastBackup().first(),
      )
    }
  }

  /** The name to suggest for an export file. */
  fun exportName(): String = export.fileName()

  /** Writes an export to the file [open] opens, then calls [onDone] with whether it worked. */
  fun export(open: () -> OutputStream, onDone: (Boolean) -> Unit) {
    viewModelScope.launch {
      val written = try {
        open().use { export.write(it) }
        true
      } catch (e: IOException) {
        Timber.w(e, "Couldn't write the export")
        false
      }
      onDone(written)
    }
  }

  /** Backs up to [folder] every day from now on, starting now; [onDone] says whether the first one worked. */
  fun chooseBackupFolder(folder: Uri, onDone: (Boolean) -> Unit) {
    viewModelScope.launch {
      val written = try {
        backup.choose(folder)
      } catch (e: SecurityException) {
        Timber.w(e, "No lasting access to %s", folder)
        false
      }
      refresh()
      onDone(written)
    }
  }

  fun turnOffBackup() {
    viewModelScope.launch {
      backup.turnOff()
      refresh()
    }
  }
}
