package app.plugbrain.android.habits.editor

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.habits.editor.HabitEditorViewModel
import app.plugbrain.android.ui.habits.editor.HowOften
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class HabitEditorViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private val viewModel by lazy { rule.cleared(HabitEditorViewModel(tracker, newId = { "habit:new" })) }
    private val fajr = LoopHabit(name = "الفجر 🕌", type = LoopHabit.Type.YES_NO, position = 1, color = "#388E3C")

    @Test
    fun `a new habit is added at the end, with its setup`() {
        runBlocking {
            tracker.update { Tracker(listOf(fajr)) }
            viewModel.load(habitId = null)
            val form = checkNotNull(viewModel.form.awaitMatching { it != null })
            viewModel.edit(form.copy(name = "Tasbih", text = "سبحان الله", target = "33", rewardMinutes = 5))

            save()

            val saved = tracker.current()
            assertEquals(listOf(fajr.id, "habit:new"), saved.activeHabits.map { it.id })
            assertEquals(HabitSetup(HabitTask.Counter("سبحان الله", 33), rewardMinutes = 5), saved.setup("habit:new"))
        }
    }

    @Test
    fun `an edited habit keeps its id and check marks`() {
        runBlocking {
            tracker.update { Tracker(listOf(fajr)).withValue(fajr.id, 20_000, Checkmark.YES_MANUAL) }
            viewModel.load(fajr.id)
            val form = checkNotNull(viewModel.form.awaitMatching { it?.id == fajr.id })
            viewModel.edit(
                form.copy(
                    name = "Fajr",
                    tag = " Prayers ",
                    rewardMinutes = 20,
                    howOften = HowOften.WEEKLY,
                    timesPerWeek = 3,
                    isBonus = true,
                ),
            )

            save()

            val saved = tracker.current()
            assertEquals("Fajr", saved.habit(fajr.id)?.name)
            assertEquals("Prayers", saved.habit(fajr.id)?.category)
            assertEquals(20, saved.setup(fajr.id)?.rewardMinutes)
            assertEquals("3/7", saved.habit(fajr.id)?.frequency)
            assertEquals(true, saved.setup(fajr.id)?.isBonus)
            assertEquals(Checkmark.YES_MANUAL, saved.value(fajr.id, 20_000))
        }
    }

    @Test
    fun `saving with something missing shows what, and saves nothing`() {
        runBlocking {
            tracker.update { Tracker(listOf(fajr)) }
            viewModel.load(habitId = null)
            viewModel.form.awaitMatching { it != null }

            viewModel.save {}

            assertTrue(viewModel.form.value?.showErrors == true)
            assertEquals(listOf(fajr), tracker.current().habits)
        }
    }

    @Test
    fun `a deleted habit is gone with its check marks`() {
        runBlocking {
            tracker.update { Tracker(listOf(fajr)).withValue(fajr.id, 20_000, Checkmark.YES_MANUAL) }
            viewModel.load(fajr.id)
            viewModel.form.awaitMatching { it?.id == fajr.id }
            val deleted = CompletableDeferred<Unit>()

            viewModel.delete { deleted.complete(Unit) }

            withTimeout(5_000) { deleted.await() }
            assertEquals(emptyList<LoopHabit>(), tracker.current().habits)
            assertNull(tracker.current().value(fajr.id, 20_000))
        }
    }

    private suspend fun save() {
        val saved = CompletableDeferred<Unit>()
        viewModel.save { saved.complete(Unit) }
        withTimeout(5_000) { saved.await() }
    }
}
