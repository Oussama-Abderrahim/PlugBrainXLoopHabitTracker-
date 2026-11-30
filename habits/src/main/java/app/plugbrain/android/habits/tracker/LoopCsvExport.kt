package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.loop.LoopHabitsCsv
import app.plugbrain.android.habits.loop.parseCsvRows
import java.io.InputStream
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.zip.ZipInputStream

/**
 * Reads the zip of Loop Habit Tracker's "Export as CSV": the habits from Habits.csv, and every
 * day's check marks from Checkmarks.csv, one row per day and one column per habit.
 */
object LoopCsvExport {
  private const val HABITS_FILE = "Habits.csv"
  private const val CHECKMARKS_FILE = "Checkmarks.csv"

  /** @throws IllegalArgumentException when the zip has no Habits.csv, so it isn't Loop's export. */
  fun read(zip: InputStream): Tracker {
    val files = mutableMapOf<String, String>()
    ZipInputStream(zip).use { stream ->
      generateSequence { stream.nextEntry }.forEach { entry ->
        // The files at the root; the per-habit folders hold the same check marks again.
        if (entry.name == HABITS_FILE || entry.name == CHECKMARKS_FILE) {
          files[entry.name] = stream.readBytes().toString(Charsets.UTF_8)
        }
      }
    }
    val habitsCsv = requireNotNull(files[HABITS_FILE]) { "Not a Loop export: no $HABITS_FILE in the zip" }
    return fromCsv(habitsCsv, files[CHECKMARKS_FILE])
  }

  fun fromCsv(habitsCsv: String, checkmarksCsv: String?): Tracker {
    val habits = LoopHabitsCsv.parse(habitsCsv)
    val idsByName = habits.associate { it.name to it.id }
    return Tracker(habits = habits, entries = checkmarksCsv?.let { readCheckmarks(it, idsByName) }.orEmpty())
  }

  // Columns are named after the habits; a day a habit didn't exist yet, or wasn't marked, is UNKNOWN.
  private fun readCheckmarks(csv: String, idsByName: Map<String, String>): Map<String, Map<Long, Int>> {
    val rows = parseCsvRows(csv.removePrefix("\uFEFF"))
    val header = rows.firstOrNull() ?: return emptyMap()
    val columns = header.withIndex().drop(1).mapNotNull { (index, name) -> idsByName[name.trim()]?.let { index to it } }
    val entries = mutableMapOf<String, MutableMap<Long, Int>>()
    rows.drop(1).forEach { row ->
      val day = row.firstOrNull()?.let(::epochDayOf) ?: return@forEach
      columns.forEach { (index, id) ->
        checkmarkValue(row.getOrNull(index))?.let { entries.getOrPut(id) { mutableMapOf() }[day] = it }
      }
    }
    return entries
  }

  private fun epochDayOf(text: String): Long? =
    try {
      LocalDate.parse(text.trim()).toEpochDay()
    } catch (e: DateTimeParseException) {
      null
    }

  /** A Checkmarks.csv cell as Loop's value: yes, no and skip by name, a numerical habit's amount as a number. */
  internal fun checkmarkValue(text: String?): Int? = when (text?.trim()) {
    "YES_MANUAL" -> Checkmark.YES_MANUAL
    "YES_AUTO" -> Checkmark.YES_AUTO
    "NO" -> Checkmark.NO
    "SKIP" -> Checkmark.SKIP
    else -> text?.trim()?.toIntOrNull()
  }
}
