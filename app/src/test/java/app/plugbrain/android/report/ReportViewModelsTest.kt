package app.plugbrain.android.report

import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withoutHabit
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.habitpage.HabitPage
import app.plugbrain.android.ui.habitpage.HabitPageViewModel
import app.plugbrain.android.ui.report.BrainReportViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

class ReportViewModelsTest {
    @get:Rule
    val rule = ViewModelTestRule()

    // Noon, so the day is the same in any time zone the tests run in.
    private val today = LocalDate.parse("2026-12-09").toEpochDay()
    private val now = LocalDate.ofEpochDay(today).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private val walk = LoopHabit(name = "Walk", type = LoopHabit.Type.YES_NO)
    private val journal =
        listOf(
            JournalEntry(0, today, JournalEvent.TICK.code, habit = walk.id, value = 10),
            JournalEntry(0, today, JournalEvent.BANK_DEPOSIT.code, value = 10),
            JournalEntry(0, today, JournalEvent.APP_TIME.code, app = "com.video", value = 1200),
        )

    private suspend fun walkedSince(days: Int) {
        tracker.update {
            (today - days..today).fold(Tracker(listOf(walk))) { checks, day -> checks.withValue(walk.id, day, Checkmark.YES_MANUAL) }
        }
    }

    @Test
    fun `the page shows the habit, and nothing once it's deleted`() {
        runBlocking {
            assertEquals(today, epochDay(now))
            walkedSince(days = 20)
            val viewModel = rule.cleared(HabitPageViewModel(tracker, { journal }, { now }))

            viewModel.load(walk.id)

            val page = viewModel.page.awaitMatching { it is HabitPage.Shown } as HabitPage.Shown
            assertEquals(21, page.report.streak.current)
            assertEquals(10, page.report.minutesEarned)

            tracker.update { it.withoutHabit(walk.id) }

            viewModel.page.awaitMatching { it == HabitPage.Gone }
        }
    }

    @Test
    fun `the report goes back a period and forward again, not past today's`() {
        runBlocking {
            walkedSince(days = 40)
            val viewModel = rule.cleared(BrainReportViewModel(tracker, { journal }, MutableStateFlow(setOf("com.video")), { now }))

            val thisWeek = viewModel.state.awaitMatching { it != null }!!
            assertTrue(thisWeek.report.isCurrent)
            assertTrue(thisWeek.hasPrevious)
            assertFalse(thisWeek.hasNext)
            assertEquals(1200, thisWeek.report.blockedSeconds)

            viewModel.previous()
            val lastWeek = viewModel.state.awaitMatching { it?.report?.isCurrent == false }!!
            assertEquals(thisWeek.report.days.first - 7, lastWeek.report.days.first)
            assertTrue(lastWeek.hasNext)

            viewModel.next()
            viewModel.next()
            assertTrue(viewModel.state.awaitMatching { it?.report?.isCurrent == true }!!.report.isCurrent)

            viewModel.show(ReportSpan.MONTH)
            val month = viewModel.state.awaitMatching { it?.report?.span == ReportSpan.MONTH }!!
            assertEquals(LocalDate.parse("2026-12-01").toEpochDay(), month.report.days.first)
        }
    }

    @Test
    fun `no report before the first check mark`() {
        runBlocking {
            walkedSince(days = 0)
            val viewModel = rule.cleared(BrainReportViewModel(tracker, { emptyList() }, MutableStateFlow(emptySet()), { now }))

            assertFalse(viewModel.state.awaitMatching { it != null }!!.hasPrevious)
        }
    }
}
