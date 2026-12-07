package app.plugbrain.android.habits.journal

import app.plugbrain.android.habits.loop.parseCsvRows
import app.plugbrain.android.habits.tracker.csvLine
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * The journal as a CSV file, one entry a line, readable in a spreadsheet as it is:
 *
 * ```
 * time,day,event,habit,app,value,source,detail
 * 2026-12-07T21:30:05+01:00,2026-12-07,tick,loop:الورد الأول,,10,today,
 * ```
 *
 * The time carries its UTC offset, so it stays right across time zones and clock changes.
 */
object JournalCodec {
  const val HEADER = "time,day,event,habit,app,value,source,detail\n"

  fun line(entry: JournalEntry, zone: ZoneId = ZoneId.systemDefault()): String = csvLine(
    listOf(
      OffsetDateTime.ofInstant(Instant.ofEpochMilli(entry.at), zone).truncatedTo(ChronoUnit.SECONDS).toString(),
      LocalDate.ofEpochDay(entry.day).toString(),
      entry.event,
      entry.habit,
      entry.app,
      entry.value?.toString().orEmpty(),
      entry.source,
      entry.detail,
    ),
  )

  /** The entries of a journal file; the header and lines that don't read are skipped. */
  fun decode(text: String): List<JournalEntry> = parseCsvRows(text).mapNotNull(::entryOf)

  @Suppress("MagicNumber") // The column order of a line.
  private fun entryOf(row: List<String>): JournalEntry? {
    if (row.size < COLUMNS) return null
    return try {
      JournalEntry(
        at = OffsetDateTime.parse(row[0]).toInstant().toEpochMilli(),
        day = LocalDate.parse(row[1]).toEpochDay(),
        event = row[2],
        habit = row[3],
        app = row[4],
        value = row[5].toLongOrNull(),
        source = row[6],
        detail = row[7],
      )
    } catch (_: DateTimeParseException) {
      null
    }
  }

  private const val COLUMNS = 8
}
