package app.plugbrain.android.stats

import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.journal.JournalEvent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val NOW = 1_000 * 60_000L

class JournalRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "journal.csv") }
    private val journal by lazy { JournalRepository(file, { NOW }) }

    @Test
    fun `the first entry starts the file with its header and a start line`() {
        runBlocking {
            journal.log(JournalEvent.TICK, habit = "habit:a", value = 10, source = "today")

            val lines = file.readLines()
            assertEquals("time,day,event,habit,app,value,source,detail", lines[0])
            assertEquals(listOf("journal_started", "tick"), journal.entries().map { it.event })
            assertEquals(epochDay(NOW), journal.entries().last().day)
        }
    }

    @Test
    fun `entries only ever add up, each on its own day`() {
        runBlocking {
            journal.log(JournalEvent.GATE_SHOWN, app = "com.feed", value = 2)
            journal.log(JournalEvent.TICK, habit = "habit:a", day = epochDay(NOW) - 1)

            val entries = journal.entries()
            assertEquals(listOf("journal_started", "gate_shown", "tick"), entries.map { it.event })
            assertEquals(epochDay(NOW) - 1, entries.last().day)
            assertEquals(JournalSummary(firstDay = epochDay(NOW), entries = 3), journal.summary())
        }
    }

    @Test
    fun `an empty journal has no summary and no text`() {
        runBlocking {
            assertNull(journal.summary())
            assertTrue(journal.text().isEmpty())
        }
    }
}
