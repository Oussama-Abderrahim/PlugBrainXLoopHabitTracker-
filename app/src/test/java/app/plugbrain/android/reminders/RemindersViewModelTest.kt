package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.getReminderLog
import app.plugbrain.android.datastore.getReminderSettings
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.datastore.updateReminderLog
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.reminders.MutedHabit
import app.plugbrain.android.ui.reminders.RemindersViewModel
import app.plugbrain.android.ui.reminders.describe
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalTime

private const val NOW = 20_000 * 86_400_000L

class RemindersViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val today = epochDay(NOW)
    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private val journal = RecordingJournal()
    private var allowed = false
    private var checks = 0
    private val viewModel by lazy {
        rule.cleared(RemindersViewModel(rule.dataStore, tracker, { NOW }, journal, canNotify = { allowed }, check = { checks++ }))
    }

    private val fajr = LoopHabit(name = "الفجر ", type = LoopHabit.Type.YES_NO, category = "Prayers")
    private val wird = LoopHabit(name = "الورد الأول", type = LoopHabit.Type.YES_NO, category = " Quran ")
    private val walk = LoopHabit(name = "Walk", type = LoopHabit.Type.YES_NO, category = "Prayers")

    @Test
    fun `the sheet shows the tags and the habits muted until today or later`() {
        runBlocking {
            tracker.update { Tracker(listOf(fajr, wird, walk)) }
            rule.dataStore.updateReminderLog {
                it.copy(
                    mutedUntil = mapOf(fajr.id to today + 3, wird.id to today - 1, "loop:gone" to today + 5),
                )
            }

            val state = viewModel.state.awaitMatching { it != null && it.muted.isNotEmpty() }!!

            assertEquals(listOf("Prayers", "Quran"), state.tags)
            assertEquals(listOf(MutedHabit(fajr.id, "الفجر", today + 3)), state.muted)
            assertFalse(state.canNotify)
        }
    }

    @Test
    fun `saving writes the settings and unmutes, and the journal says how`() {
        runBlocking {
            tracker.update { Tracker(listOf(fajr)) }
            rule.dataStore.updateReminderLog { it.copy(mutedUntil = mapOf(fajr.id to today + 3)) }
            viewModel.state.awaitMatching { it != null }
            val settings = ReminderSettings(isOn = true, perDay = 3)

            viewModel.save(settings, unmuted = setOf(fajr.id))

            rule.dataStore.getReminderSettings().awaitMatching { it == settings }
            rule.dataStore.getReminderLog().awaitMatching { it.mutedUntil.isEmpty() }
            withTimeout(10_000) { while (journal.entries.size < 2) delay(10) }
            assertEquals(listOf("reminders_set", "reminder_unmuted"), journal.events)
            assertEquals(describe(settings), journal.entries.first().detail)
        }
    }

    @Test
    fun `once allowed, the reminders already due are looked at`() {
        runBlocking {
            viewModel.state.awaitMatching { it != null }
            allowed = true

            viewModel.allowed()

            assertTrue(viewModel.state.awaitMatching { it?.canNotify == true }!!.canNotify)
            assertEquals(1, checks)
        }
    }

    @Test
    fun `the settings in a line`() {
        assertEquals("off", describe(ReminderSettings()))
        assertEquals(
            "on check_in=21:30 slipping quiet=23:00-07:00 per_day=2 muted_tags=Adhkar|Prayers",
            describe(
                ReminderSettings(
                    isOn = true,
                    checkIn = LocalTime.of(21, 30),
                    beforeWindowEnds = false,
                    mutedTags = setOf("Prayers", "Adhkar"),
                ),
            ),
        )
    }
}
