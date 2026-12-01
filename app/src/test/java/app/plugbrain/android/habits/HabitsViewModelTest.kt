package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.habits.presentation.HabitsViewModel
import app.plugbrain.android.ui.habits.presentation.VISIBLE_DAYS
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val NOW = 1_000 * 60_000L

class HabitsViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val today = epochDay(NOW)
    private val repository by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private val ticks by lazy { HabitTicks(repository, HabitRepository { emptyList() }, rule.dataStore, FakeTimeBank(), { NOW }) }
    private val viewModel by lazy { rule.cleared(HabitsViewModel(ticks, repository, { NOW })) }

    private val fajr = LoopHabit(name = "الفجر 🕌", type = LoopHabit.Type.YES_NO, position = 2, color = "#388E3C")
    private val wird = LoopHabit(name = "📖 الورد الأول", type = LoopHabit.Type.YES_NO, position = 1)
    private val old = LoopHabit(name = "Old", type = LoopHabit.Type.YES_NO, position = 3, isArchived = true)

    @Test
    fun `shows each habit's last days, today last, in Loop's order without archived ones`() {
        runBlocking {
            repository.update { Tracker(listOf(fajr, old, wird)).withValue(fajr.id, today - 1, Checkmark.YES_MANUAL) }

            val state = viewModel.state.awaitMatching { it != null && it.rows.isNotEmpty() }!!

            assertEquals((today - VISIBLE_DAYS + 1..today).toList(), state.days)
            assertEquals(listOf(wird.id, fajr.id), state.rows.map { it.id })
            assertEquals(listOf(null, null, Checkmark.YES_MANUAL, null), state.rows[1].values)
            assertEquals("#388E3C", state.rows[1].color)
        }
    }

    @Test
    fun `a tap on a day marks it and is saved`() {
        runBlocking {
            repository.update { Tracker(listOf(fajr)) }
            viewModel.state.awaitMatching { it != null && it.rows.isNotEmpty() }

            viewModel.toggle(fajr.id, today)

            viewModel.state.awaitMatching { it?.rows?.firstOrNull()?.values?.last() == Checkmark.YES_MANUAL }
            assertEquals(Checkmark.YES_MANUAL, TrackerRepository(File(rule.root, "tracker.csv")).current().value(fajr.id, today))
        }
    }

    @Test
    fun `a tap on a habit's tile ticks today, and a second one unticks it`() {
        runBlocking {
            repository.update { Tracker(listOf(fajr, wird)) }
            viewModel.today.awaitMatching { it?.totalCount == 2 }

            viewModel.flipToday(fajr.id)
            viewModel.today.awaitMatching { it?.doneCount == 1 }
            viewModel.flipToday(fajr.id)

            viewModel.today.awaitMatching { it?.doneCount == 0 }
            assertEquals(Checkmark.NO, repository.current().value(fajr.id, today))
        }
    }

    @Test
    fun `importing Loop's export adds its habits, keeps the ones made here, and says how many came in`() {
        runBlocking {
            val mine = LoopHabit(name = "Mine", type = LoopHabit.Type.YES_NO, position = 1, id = "habit:mine")
            repository.update { Tracker(listOf(mine)) }
            val habits =
                "Position,Name,Type,Question,Description,FrequencyNumerator,FrequencyDenominator," +
                    "Color,Unit,Target Type,Target Value,Archived?\n" +
                    "001,الفجر 🕌,YES_NO,,,1,1,#388E3C,,,,false\n" +
                    "002,Old,YES_NO,,,1,1,#D32F2F,,,,true\n"
            val result = CompletableDeferred<Int?>()

            viewModel.import(open = { zip("Habits.csv" to habits).inputStream() }, onResult = { result.complete(it) })

            assertEquals(1, withTimeout(5_000) { result.await() })
            viewModel.state.awaitMatching { it?.rows?.map { row -> row.id } == listOf(mine.id, fajr.id) }
        }
    }

    @Test
    fun `a file that isn't Loop's export changes nothing`() {
        runBlocking {
            repository.update { Tracker(listOf(fajr)) }
            val result = CompletableDeferred<Int?>()

            viewModel.import(open = { "not a zip".byteInputStream() }, onResult = { result.complete(it) })

            assertNull(withTimeout(5_000) { result.await() })
            assertEquals(listOf(fajr), repository.current().habits)
        }
    }

    private fun zip(vararg files: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            files.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }
}
