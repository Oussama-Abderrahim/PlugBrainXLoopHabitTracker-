package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.TrackerRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TrackerRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val fajr = LoopHabit(name = "الفجر 🕌", type = LoopHabit.Type.YES_NO, position = 1)

    private fun file() = File(folder.root, "tracker.csv")

    @Test
    fun `a fresh install starts with the starter habits`() {
        runBlocking {
            assertEquals(MyHabits.starter, TrackerRepository(file(), starter = MyHabits.starter).current())
        }
    }

    @Test
    fun `changes are saved and read back after a restart`() {
        runBlocking {
            TrackerRepository(file()).update { Tracker(listOf(fajr)).withValue(fajr.id, 20_000, Checkmark.YES_MANUAL) }

            val reopened = TrackerRepository(file()).current()

            assertEquals(Checkmark.YES_MANUAL, reopened.value(fajr.id, 20_000))
        }
    }

    @Test
    fun `the tracker flow shows each change`() {
        runBlocking {
            val repository = TrackerRepository(file())
            repository.update { Tracker(listOf(fajr)) }
            repository.update { it.toggled(fajr.id, 20_000) }

            assertEquals(Checkmark.YES_MANUAL, repository.tracker.first().value(fajr.id, 20_000))
        }
    }

    @Test
    fun `an unreadable file is kept aside instead of overwritten`() {
        runBlocking {
            file().writeText("not a tracker")

            assertEquals(Tracker(), TrackerRepository(file()).current())
            assertTrue(File(folder.root, "tracker.csv.broken").exists())
        }
    }
}
