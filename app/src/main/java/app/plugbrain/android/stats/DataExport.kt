package app.plugbrain.android.stats

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getAppLimits
import app.plugbrain.android.datastore.getDayStart
import app.plugbrain.android.datastore.getTimeBank
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.TrackerCodec
import app.plugbrain.android.habits.tracker.TrackerTables
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Everything the app knows, as a zip of CSV files a spreadsheet or a script can read: the journal,
 * the habits and every check mark, the settings and the apps, with a README that explains them.
 */
class DataExport(
  private val tracker: TrackerRepository,
  private val journal: JournalRepository,
  private val dataStore: DataStore<Preferences>,
  private val appLabels: suspend () -> Map<String, String>,
  private val clock: Clock,
  private val versionName: String,
) {
  /** A name for today's export, such as brain-enforcer-2026-12-07.zip. */
  fun fileName(): String = "brain-enforcer-${LocalDate.ofEpochDay(clock.today())}.zip"

  suspend fun write(out: OutputStream) {
    val today = clock.today()
    val checks = tracker.current()
    val files = linkedMapOf(
      "README.txt" to readme(),
      "journal.csv" to journal.text(),
      "habits.csv" to TrackerTables.habits(checks, today),
      "checkmarks.csv" to TrackerTables.checkmarks(checks),
      "settings.csv" to settings(today),
      "apps.csv" to apps(today),
      "tracker.csv" to TrackerCodec.encode(checks),
    )
    withContext(Dispatchers.IO) {
      ZipOutputStream(out).use { zip ->
        files.forEach { (name, text) ->
          zip.putNextEntry(ZipEntry(name))
          zip.write(text.toByteArray(Charsets.UTF_8))
          zip.closeEntry()
        }
      }
    }
  }

  private suspend fun settings(today: Long): String {
    val user = dataStore.getUserSettings().first()
    val dayStart = dataStore.getDayStart().first()
    val rows = listOf(
      "exported_at" to Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault()).toOffsetDateTime().toString(),
      "app_version" to versionName,
      "today" to LocalDate.ofEpochDay(today).toString(),
      "day_start" to dayStart.on(today).toString(),
      "day_start_tomorrow" to dayStart.on(today + 1).toString(),
      "gate_difficulty" to user.currentDifficultyLevel.toString(),
      "min_difficulty" to user.selectedMinimalDifficulty.toString(),
      "time_bank_today" to (dataStore.getTimeBank().first()?.balance(today) ?: 0).toString(),
      "blocked_apps" to user.distractiveApps.size.toString(),
    )
    return csv(listOf("key", "value"), rows.map { listOf(it.first, it.second) })
  }

  private suspend fun apps(today: Long): String {
    val blocked = dataStore.getUserSettings().first().distractiveApps
    val limits = dataStore.getAppLimits().first()
    val labels = appLabels()
    val rows = (blocked + limits.keys).sorted().map { app ->
      val limit = limits[app]
      listOf(
        app,
        labels[app].orEmpty(),
        (app in blocked).toString(),
        limit?.on(today)?.dailyLimitMinutes?.toString().orEmpty(),
        limit?.on(today + 1)?.dailyLimitMinutes?.toString().orEmpty(),
      )
    }
    val others = labels.keys.filterNot { it in blocked || it in limits }.sorted().map { listOf(it, labels[it].orEmpty(), "false", "", "") }
    return csv(listOf("package", "label", "blocked", "daily_limit_today", "daily_limit_tomorrow"), rows + others)
  }

  private fun readme(): String = buildString {
    appendLine("Brain Enforcer export")
    appendLine()
    appendLine("journal.csv     Everything the app wrote down, one entry a line, from the day it started.")
    appendLine("                Columns: time (local, with its UTC offset), day (the app's day, which starts at")
    appendLine("                the day start), event, habit (id), app (package), value, source, detail.")
    appendLine("habits.csv      Each habit and how it's set up, with its score (0 to 1, as Loop computes it).")
    appendLine("checkmarks.csv  Every check mark: date, habit id, and done, done_auto, not_done or skipped.")
    appendLine("settings.csv    The settings when exported.")
    appendLine("apps.csv        Installed apps with their names, and the limits of blocked ones.")
    appendLine("tracker.csv     The app's own save file of habits and check marks.")
    appendLine()
    appendLine("Journal events:")
    JournalEvent.entries.forEach { appendLine("  ${it.code.padEnd(EVENT_COLUMN)}${it.meaning}") }
  }

  private fun csv(header: List<String>, rows: List<List<String>>): String =
    (listOf(header) + rows).joinToString("") { row -> row.joinToString(",") { quoted(it) } + "\n" }

  private fun quoted(field: String): String = if (field.any { it in "\",\n\r" }) "\"${field.replace("\"", "\"\"")}\"" else field

  private companion object {
    const val EVENT_COLUMN = 22
  }
}
