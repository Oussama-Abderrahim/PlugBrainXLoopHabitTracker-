package app.plugbrain.android.repository

import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

private const val DAY = 24 * 60 * 60_000L

/** Days away: set ahead or after the fact, cut short, taken off, and the welcome back told once. */
class AwayRepositoryTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private var now = 20_000L * DAY + 9 * 60 * 60_000L
    private val today get() = epochDay(now)
    private val journal = RecordingJournal()
    private val fajr = LoopHabit(name = "Fajr", type = LoopHabit.Type.YES_NO)

    private val tracker by lazy {
        val done =
            (20_000L - 30 until 20_000L).fold(
                Tracker(listOf(fajr)),
            ) { checks, day -> checks.withValue(fajr.id, day, Checkmark.YES_MANUAL) }
        TrackerRepository(File(rule.root, "tracker.csv"), starter = done)
    }
    private val away by lazy { AwayRepository(tracker, rule.dataStore, { now }, journal) }

    @Test
    fun daysAwayCanBeSetTwoWeeksBackNotMore() {
        runBlocking {
            assertTrue(away.set(today - 14..today - 10))
            assertFalse(away.set(today - 20..today - 15))

            assertEquals(listOf(today - 14..today - 10), away.stretches.first())
            assertEquals(5L, journal.entries.single { it.event == JournalEvent.AWAY_SET.code }.value)
        }
    }

    @Test
    fun backEarlyEndsTheStretchYesterdayAndTheWelcomeIsToldOnce() {
        runBlocking {
            away.set(today - 3..today + 4)
            assertNull(away.takeToTell())

            away.back()
            assertEquals(listOf(today - 3..today - 1), away.stretches.first())
            val welcome = away.takeToTell()
            assertEquals(3, welcome?.daysAway)
            assertNull(away.takeToTell())

            away.remove(today - 3..today - 1)
            assertTrue(away.stretches.first().isEmpty())
        }
    }

    @Test
    fun daysAwaySetLateInTheComebackWeekAreNotWelcomed() {
        runBlocking {
            away.set(today - 8..today - 4)

            assertNull(away.takeToTell())
        }
    }
}
