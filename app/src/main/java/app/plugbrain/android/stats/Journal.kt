package app.plugbrain.android.stats

import app.plugbrain.android.habits.journal.JournalCodec
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.dayOf
import java.io.File
import java.io.IOException
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Where the app writes down what happens, for stats later: ticks, gates, minutes spent and earned. */
interface Journal {
  /** Writes down [event] now, on [day] or else today. */
  suspend fun log(
    event: JournalEvent,
    habit: String = "",
    app: String = "",
    value: Long? = null,
    source: String = "",
    detail: String = "",
    day: Long? = null,
  )

  /** Writes nothing, for tests and screens that don't need it. */
  object None : Journal {
    override suspend fun log(event: JournalEvent, habit: String, app: String, value: Long?, source: String, detail: String, day: Long?) = Unit
  }
}

/** How much the journal holds: from which day, and how many entries. */
data class JournalSummary(val firstDay: Long, val entries: Int)

/**
 * The journal, a CSV file that only grows: each entry is appended as it happens, so nothing written
 * can be lost by a later write. A failed write is logged and dropped; stats never break a feature.
 */
class JournalRepository(
  private val file: File,
  private val clock: Clock,
  private val zone: () -> ZoneId = ZoneId::systemDefault,
  private val io: CoroutineDispatcher = Dispatchers.IO,
) : Journal {
  private val mutex = Mutex()

  override suspend fun log(event: JournalEvent, habit: String, app: String, value: Long?, source: String, detail: String, day: Long?) {
    val now = clock.now()
    write(listOf(JournalEntry(now, day ?: clock.dayOf(now), event.code, habit, app, value, source, detail)))
  }

  /** Appends [entries], in their order. */
  suspend fun write(entries: List<JournalEntry>) {
    if (entries.isEmpty()) return
    mutex.withLock {
      withContext(io) {
        try {
          val isNew = !file.exists() || file.length() == 0L
          val text = buildString {
            if (isNew) append(JournalCodec.HEADER).append(line(started(entries.first())))
            entries.forEach { append(line(it)) }
          }
          file.appendText(text)
        } catch (e: IOException) {
          Timber.w(e, "Couldn't write to the journal")
        }
      }
    }
  }

  suspend fun entries(): List<JournalEntry> = mutex.withLock { withContext(io) { JournalCodec.decode(text()) } }

  /** The journal file's text, empty before the first entry. */
  suspend fun text(): String = withContext(io) {
    try {
      if (file.exists()) file.readText() else ""
    } catch (e: IOException) {
      Timber.w(e, "Couldn't read the journal")
      ""
    }
  }

  /** From which day and how many entries; null while the journal is empty. */
  suspend fun summary(): JournalSummary? {
    val entries = entries()
    return entries.firstOrNull()?.let { JournalSummary(firstDay = it.day, entries = entries.size) }
  }

  private fun line(entry: JournalEntry): String = JournalCodec.line(entry, zone())

  private fun started(first: JournalEntry) = JournalEntry(first.at, clock.dayOf(first.at), JournalEvent.JOURNAL_STARTED.code)
}
