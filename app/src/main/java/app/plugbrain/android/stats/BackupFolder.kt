package app.plugbrain.android.stats

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getBackupFolder
import app.plugbrain.android.datastore.getLastBackup
import app.plugbrain.android.datastore.setBackupFolder
import app.plugbrain.android.datastore.setLastBackup
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.dayOf
import app.plugbrain.android.util.today
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * A folder the user picked, outside the app, where an export is written every day: the data
 * survives the app being uninstalled or the phone reset. One file, replaced each day.
 */
class BackupFolder(
  private val resolver: ContentResolver,
  private val dataStore: DataStore<Preferences>,
  private val export: DataExport,
  private val clock: Clock,
) {
  /** Keeps [folder], picked with the system's folder picker, and writes a first backup there. */
  suspend fun choose(folder: Uri): Boolean {
    resolver.takePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    dataStore.setBackupFolder(folder.toString())
    return backUp()
  }

  suspend fun turnOff() {
    dataStore.getBackupFolder().first()?.let { saved ->
      try {
        resolver.releasePersistableUriPermission(saved.toUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
      } catch (e: SecurityException) {
        Timber.w(e, "The backup folder's permission was already gone")
      }
    }
    dataStore.setBackupFolder(null)
  }

  /** Writes today's backup, unless one was written today already. */
  suspend fun backUpIfDue() {
    val last = dataStore.getLastBackup().first()
    if (last == null || clock.dayOf(last) < clock.today()) backUp()
  }

  /** Writes the backup now. @return false when there's no folder, or it can't be written to any more. */
  suspend fun backUp(): Boolean {
    val folder = dataStore.getBackupFolder().first()?.toUri() ?: return false
    val written = withContext(Dispatchers.IO) {
      try {
        val file = backupFile(folder)
        file?.let { resolver.openOutputStream(it, "wt") }?.use { export.write(it) } != null
      } catch (e: IOException) {
        Timber.w(e, "Couldn't write the backup")
        false
      } catch (e: SecurityException) {
        Timber.w(e, "The backup folder can't be written to any more")
        false
      } catch (e: IllegalArgumentException) {
        Timber.w(e, "The backup folder is gone")
        false
      }
    }
    if (written) dataStore.setLastBackup(clock.now())
    return written
  }

  /** The picked folder's name, as the system shows it; null when there's none or it's gone. */
  suspend fun folderName(): String? {
    val folder = dataStore.getBackupFolder().first()?.toUri() ?: return null
    return withContext(Dispatchers.IO) {
      try {
        val document = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val cursor = resolver.query(document, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
        cursor?.use { if (it.moveToFirst()) it.getString(0) else null }
      } catch (e: SecurityException) {
        Timber.w(e, "The backup folder can't be read any more")
        null
      } catch (e: IllegalArgumentException) {
        Timber.w(e, "The backup folder is gone")
        null
      }
    }
  }

  // The backup file in the folder: the one written before, or a new one.
  private fun backupFile(folder: Uri): Uri? {
    val folderId = DocumentsContract.getTreeDocumentId(folder)
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, folderId)
    val existing = resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
      generateSequence { if (cursor.moveToNext()) cursor.getString(0) to cursor.getString(1) else null }
        .firstOrNull { it.second == BACKUP_NAME }?.first
    }
    return existing?.let { DocumentsContract.buildDocumentUriUsingTree(folder, it) }
      ?: DocumentsContract.createDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(folder, folderId), ZIP_TYPE, BACKUP_NAME)
  }

  private companion object {
    const val BACKUP_NAME = "brain-enforcer-backup.zip"
    const val ZIP_TYPE = "application/zip"
  }
}
