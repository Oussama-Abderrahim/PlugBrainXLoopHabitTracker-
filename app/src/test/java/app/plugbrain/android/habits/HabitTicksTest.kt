package app.plugbrain.android.habits

import app.plugbrain.android.datastore.getHabitProgress
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

private const val NOW = 1_000 * 60_000L

/** Ticks by hand: a gate habit ticked today earns its reward, and unticking it gives it back. */
class HabitTicksTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val today = epochDay(NOW)
    private val bank = FakeTimeBank()
    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private val journal = RecordingJournal()
    private val ticks by lazy { HabitTicks(tracker, HabitRepository { listOf(istighfar) }, rule.dataStore, bank, { NOW }, journal) }

    private val istighfarInLoop = LoopHabit(name = "📿 أستغفر الله العظيم", type = LoopHabit.Type.YES_NO)
    private val dhuhr = LoopHabit(name = "الظهر", type = LoopHabit.Type.YES_NO)
    private val istighfar =
        Habit(
            id = istighfarInLoop.id,
            name = istighfarInLoop.name,
            task = HabitTask.Counter(text = "أستغفر الله العظيم", target = 100),
            rewardMinutes = 15,
        )

    @Test
    fun `ticking a gate habit today banks its reward`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)) }

            ticks.toggle(istighfar.id, today, "test")

            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(istighfar.id, today))
            assertEquals(listOf(15), bank.deposits)
        }
    }

    @Test
    fun `a tap past done, to skipped, takes the reward back and starts the gate count over`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)).withValue(istighfar.id, today, Checkmark.YES_MANUAL) }
            bank.deposit(15)
            rule.dataStore.setHabitProgress(istighfar.id, today, 100)

            ticks.toggle(istighfar.id, today, "test")

            assertEquals(Checkmark.SKIP, tracker.current().value(istighfar.id, today))
            assertEquals(listOf(15), bank.takenBack)
            assertEquals(0, bank.balance().first())
            assertEquals(mapOf(istighfar.id to 0), rule.dataStore.getHabitProgress(today).first())
        }
    }

    @Test
    fun `other days and habits that aren't at the gate earn nothing`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop, dhuhr)) }

            ticks.toggle(istighfar.id, today - 1, "test")
            ticks.toggle(dhuhr.id, today, "test")

            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(istighfar.id, today - 1))
            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(dhuhr.id, today))
            assertEquals(emptyList<Int>(), bank.deposits)
        }
    }

    @Test
    fun `a timed habit ticked after its time still counts and earns`() {
        runBlocking {
            val now = timeOfDay(NOW)
            val over = TimeWindow(now.minusHours(3), now.minusHours(2))
            val timed = Habit(dhuhr.id, dhuhr.name, HabitTask.Confirm("الظهر"), window = over, rewardMinutes = 5)
            val ticks = HabitTicks(tracker, HabitRepository { listOf(timed) }, rule.dataStore, bank, { NOW })
            tracker.update { Tracker(listOf(dhuhr)) }

            ticks.toggle(dhuhr.id, today, "test")

            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(dhuhr.id, today))
            assertEquals(listOf(5), bank.deposits)
        }
    }

    @Test
    fun `unticking a mistake takes the whole reward back, even once it was spent`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)) }
            ticks.toggle(istighfar.id, today, "test")
            assertTrue(bank.spendOn("com.example.video", 10))

            ticks.flip(istighfar.id, today, "test")

            assertEquals(null, tracker.current().value(istighfar.id, today))
            assertEquals(listOf(15), bank.takenBack)
            assertEquals(-10, bank.balance().first())
        }
    }

    @Test
    fun `a widget tap goes straight to done, and back to unknown`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)).withValue(istighfar.id, today, Checkmark.NO) }

            ticks.flip(istighfar.id, today, "test")
            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(istighfar.id, today))
            ticks.flip(istighfar.id, today, "test")

            assertEquals(null, tracker.current().value(istighfar.id, today))
            assertEquals(listOf(15), bank.deposits)
            assertEquals(listOf(15), bank.takenBack)
        }
    }

    @Test
    fun `a reminder's Done ticks a habit once, and never unticks it`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)) }

            ticks.done(istighfar.id, today, "notification")
            ticks.done(istighfar.id, today, "notification")

            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(istighfar.id, today))
            assertEquals(listOf(15), bank.deposits)
            assertEquals(listOf("tick"), journal.events)
            assertEquals("notification", journal.entries.single().source)
        }
    }

    @Test
    fun `a third tap, from skipped back to unknown, changes nothing in the bank`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)).withValue(istighfar.id, today, Checkmark.SKIP) }

            ticks.toggle(istighfar.id, today, "test")

            assertEquals(null, tracker.current().value(istighfar.id, today))
            assertEquals(emptyList<Int>(), bank.deposits)
            assertEquals(emptyList<Int>(), bank.takenBack)
        }
    }

    @Test
    fun `a no from Loop is not done, so a tap ticks it and earns its minutes`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)).withValue(istighfar.id, today, Checkmark.NO) }

            ticks.toggle(istighfar.id, today, "test")

            assertEquals(Checkmark.YES_MANUAL, tracker.current().value(istighfar.id, today))
            assertEquals(listOf(15), bank.deposits)
        }
    }

    @Test
    fun `every tick, untick and other mark is written down with its day, minutes and source`() {
        runBlocking {
            tracker.update { Tracker(listOf(istighfarInLoop)) }

            // Done, skipped, cleared.
            repeat(3) { ticks.toggle(istighfar.id, today, "habits") }
            ticks.flip(istighfar.id, today - 1, "widget")

            assertEquals(listOf("tick", "untick", "mark", "tick"), journal.events)
            assertEquals(listOf(15L, 15L, 0L, 0L), journal.entries.map { it.value })
            assertEquals("cleared", journal.entries[2].detail)
            assertEquals(today - 1, journal.entries[3].day)
            assertEquals("widget", journal.entries[3].source)
        }
    }

    @Test
    fun `a tick that fills a row says so, and writes it down`() {
        runBlocking {
            val fajr = LoopHabit(name = "Fajr", type = LoopHabit.Type.YES_NO, category = "Prayers")
            tracker.update { Tracker(listOf(fajr, dhuhr.copy(category = "Prayers"))).withValue(fajr.id, today, Checkmark.YES_MANUAL) }

            val won = ticks.flip(dhuhr.id, today, "test")

            assertEquals(listOf(FullRow("Prayers", "Prayers", 2), GameEvent.PerfectDay), won)
            assertEquals(
                listOf("full_row", "perfect_day"),
                journal.entries.map { it.event }.filter { it == "full_row" || it == "perfect_day" },
            )
        }
    }
}
