package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.misses.TimedDay
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.MissedHabits
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** A must with a time of day, missed as it ends: marked not done, and its reward taken from the bank. */
class MissedHabitsTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val date = LocalDate.of(2026, 12, 9)
    private val day = date.toEpochDay()
    private var now = at(6)
    private val bank = FakeTimeBank()
    private val journal = RecordingJournal()
    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private val misses by lazy { MissedHabits(tracker, rule.dataStore, bank, Clock { now }, journal) }

    private val fajr = LoopHabit(name = "الفجر", type = LoopHabit.Type.YES_NO)
    private val fajrSetup =
        HabitSetup(HabitTask.Confirm("الفجر"), window = TimeWindow(LocalTime.of(5, 0), LocalTime.of(7, 0)), rewardMinutes = 10)

    private fun at(
        hour: Int,
        minute: Int = 0,
    ): Long = date.atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    // The first look only starts the count: nothing that ended before it is missed.
    private suspend fun fajrTracked() {
        tracker.update { Tracker(listOf(fajr)).withHabit(fajr, fajrSetup) }
        misses.settle()
    }

    @Test
    fun `a must not done when its time ends is marked missed and costs its reward, once`() {
        runBlocking {
            fajrTracked()
            now = at(7, 5)

            assertEquals(listOf(fajr.id), misses.settle().map { it.habitId })
            assertEquals(Checkmark.NO, tracker.current().value(fajr.id, day))
            assertEquals(listOf(-10), bank.forMisses)
            assertEquals(listOf("habit_missed"), journal.events)

            assertEquals(emptyList<TimedDay>(), misses.settle())
            assertEquals(listOf(-10), bank.forMisses)
        }
    }

    @Test
    fun `done before its time ends costs nothing`() {
        runBlocking {
            fajrTracked()
            tracker.update { it.withValue(fajr.id, day, Checkmark.YES_MANUAL) }
            now = at(7, 5)

            assertEquals(emptyList<TimedDay>(), misses.settle())
            assertEquals(emptyList<Int>(), bank.forMisses)
        }
    }

    @Test
    fun `ticked after its time ended, it counts as done in time, and the minutes come back`() {
        runBlocking {
            fajrTracked()
            now = at(7, 5)
            misses.settle()

            tracker.update { it.withValue(fajr.id, day, Checkmark.YES_MANUAL) }
            misses.settle()

            assertEquals(listOf(-10, 10), bank.forMisses)
            assertEquals(listOf("habit_missed", "miss_excused"), journal.events)
            assertEquals("in_time", journal.entries.last().detail)
        }
    }

    @Test
    fun `missed, then tapped on Today, it counts as done in time, and the miss and the reward both come back`() {
        runBlocking {
            fajrTracked()
            now = at(7, 5)
            misses.settle()
            val ticks =
                HabitTicks(tracker, HabitRepository { tracker.current().toHabits() }, rule.dataStore, bank, { now }, misses = misses)

            now = at(9)
            ticks.flip(fajr.id, day, "today")

            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(fajr.id, day))
            assertEquals(listOf(-10, 10), bank.forMisses)
            assertEquals(listOf(10), bank.deposits)
            assertEquals(10, bank.balance().first())
        }
    }

    @Test
    fun `skipped, it's excused, and unskipped, missed again`() {
        runBlocking {
            fajrTracked()
            now = at(7, 5)
            misses.settle()

            tracker.update { it.withValue(fajr.id, day, Checkmark.SKIP) }
            misses.settle()
            tracker.update { it.withValue(fajr.id, day, null) }
            misses.settle()

            assertEquals(listOf(-10, 10, -10), bank.forMisses)
            assertEquals(listOf("habit_missed", "miss_excused", "habit_missed"), journal.events)
            assertEquals(listOf("", "skipped", "later"), journal.entries.map { it.detail })
        }
    }
}
