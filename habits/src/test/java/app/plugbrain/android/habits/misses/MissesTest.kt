package app.plugbrain.android.habits.misses

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.marked
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MissesTest {
    private val fajr = yesNo("Fajr")
    private val walk = yesNo("Walk")
    private val dawn = TimeWindow(LocalTime.of(5, 0), LocalTime.of(6, 30))
    private val misses =
        Misses(
            endOf = { window, day -> window.endsOn(day, zone = ZoneOffset.UTC) },
            dayEnd = { day -> at(day + 1, "00:00") },
        )

    private fun timed(
        reward: Int = 10,
        isBonus: Boolean = false,
        weekdays: Set<DayOfWeek> = emptySet(),
    ) = HabitSetup(HabitTask.Confirm("Fajr"), window = dawn, rewardMinutes = reward, isBonus = isBonus, weekdays = weekdays)

    private val tracker = Tracker(listOf(fajr, walk)).withHabit(fajr, timed())

    private fun at(
        day: Long,
        time: String,
    ): Long =
        LocalDate.ofEpochDay(
            day,
        ).atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC).toEpochMilli()

    // A ledger last looked at just after the day started.
    private val looked = MissLedger(checkedAt = at(TODAY, "00:10"))

    @Test
    fun `the first look only starts the count, nothing before it is missed`() {
        val first = misses.settle(tracker, MissLedger(), TODAY, at(TODAY, "09:00"))

        assertEquals(MissLedger(checkedAt = at(TODAY, "09:00")), first.ledger)
        assertEquals(0, first.bankChange)
        assertTrue(first.toMark.isEmpty())
    }

    @Test
    fun `a timed must not done when its time ends is missed, marked and costs its reward`() {
        val before = misses.settle(tracker, looked, TODAY, at(TODAY, "06:29"))
        assertEquals(0, before.bankChange)
        assertTrue(before.ledger.days.isEmpty())

        val after = misses.settle(tracker, before.ledger, TODAY, at(TODAY, "06:30"))

        assertEquals(-10, after.bankChange)
        assertEquals(listOf(TimedDay(fajr.id, TODAY, 10, isCharged = true, inTime = false)), after.missed)
        assertEquals(after.missed, after.toMark)
        assertEquals(10, after.ledger.lost(fajr.id, TODAY))
        assertEquals(10, after.ledger.lostOn(TODAY))

        // Settled once: the next look changes nothing.
        val again = misses.settle(tracker, after.ledger, TODAY, at(TODAY, "07:00"))
        assertEquals(0, again.bankChange)
        assertTrue(again.changes.isEmpty())
    }

    @Test
    fun `done in time costs nothing, until it's unticked`() {
        val done = tracker.marked(fajr, TODAY, Checkmark.YES_MANUAL)
        val kept = misses.settle(done, looked, TODAY, at(TODAY, "07:00"))

        assertEquals(0, kept.bankChange)
        assertEquals(TimedDay(fajr.id, TODAY, 10, isCharged = false, inTime = true), kept.ledger.of(fajr.id, TODAY))

        val unticked = misses.settle(tracker, kept.ledger, TODAY, at(TODAY, "08:00"))

        assertEquals(-10, unticked.bankChange)
        assertEquals(
            listOf(MissChange.Missed(TimedDay(fajr.id, TODAY, 10, isCharged = true, inTime = false), 10, isLater = true)),
            unticked.changes,
        )
        assertTrue(unticked.missed.isEmpty())
        assertTrue(unticked.toMark.isEmpty())
    }

    @Test
    fun `ticked after its time ended, it counts as done in time, and its minutes come back`() {
        val missed = misses.settle(tracker, looked, TODAY, at(TODAY, "07:00")).ledger
        val ticked = tracker.marked(fajr, TODAY, Checkmark.YES_MANUAL)

        val inTime = misses.settle(ticked, missed, TODAY, at(TODAY, "08:00"))

        assertEquals(10, inTime.bankChange)
        assertEquals(
            listOf(MissChange.Excused(TimedDay(fajr.id, TODAY, 10, isCharged = false, inTime = true), 10, isSkipped = false)),
            inTime.changes,
        )
        assertEquals(0, inTime.ledger.lost(fajr.id, TODAY))
    }

    @Test
    fun `a miss ticked by mistake and unticked is missed again`() {
        val missed = misses.settle(tracker, looked, TODAY, at(TODAY, "07:00")).ledger
        val ticked = misses.settle(tracker.marked(fajr, TODAY, Checkmark.YES_MANUAL), missed, TODAY, at(TODAY, "08:00")).ledger

        val unticked = misses.settle(tracker.marked(fajr, TODAY, Checkmark.NO), ticked, TODAY, at(TODAY, "08:01"))

        assertEquals(-10, unticked.bankChange)
        assertEquals(TimedDay(fajr.id, TODAY, 10, isCharged = true, inTime = false), unticked.ledger.of(fajr.id, TODAY))
    }

    @Test
    fun `a day skipped is excused, and missed again once it isn't`() {
        val missed = misses.settle(tracker, looked, TODAY, at(TODAY, "07:00")).ledger

        val skipped = misses.settle(tracker.marked(fajr, TODAY, Checkmark.SKIP), missed, TODAY, at(TODAY, "08:00"))
        assertEquals(10, skipped.bankChange)
        assertEquals(
            listOf(MissChange.Excused(TimedDay(fajr.id, TODAY, 10, isCharged = false, inTime = false), 10, isSkipped = true)),
            skipped.changes,
        )

        val unskipped = misses.settle(tracker.marked(fajr, TODAY, Checkmark.NO), skipped.ledger, TODAY, at(TODAY, "09:00"))
        assertEquals(-10, unskipped.bankChange)
    }

    @Test
    fun `skipped before its time ends, nothing is missed`() {
        val settled = misses.settle(tracker.marked(fajr, TODAY, Checkmark.SKIP), looked, TODAY, at(TODAY, "07:00"))

        assertEquals(0, settled.bankChange)
        assertTrue(settled.toMark.isEmpty())
    }

    @Test
    fun `marked not done by hand, it's missed without a new mark`() {
        val settled = misses.settle(tracker.marked(fajr, TODAY, Checkmark.NO), looked, TODAY, at(TODAY, "07:00"))

        assertEquals(-10, settled.bankChange)
        assertTrue(settled.toMark.isEmpty())
    }

    @Test
    fun `bonus habits, days off and Loop's rolling frequencies are never missed`() {
        val rolling = yesNo("Run", times = 3, perDays = 10)
        val habits =
            Tracker(listOf(fajr, rolling))
                .withHabit(fajr, timed(isBonus = true))
        // TODAY is a Wednesday.
        val offToday = Tracker(listOf(fajr)).withHabit(fajr, timed(weekdays = setOf(DayOfWeek.MONDAY)))

        assertEquals(0, misses.settle(habits, looked, TODAY + 1, at(TODAY + 1, "08:00")).bankChange)
        assertEquals(0, misses.settle(offToday, looked, TODAY, at(TODAY, "23:00")).bankChange)
        assertNull(Misses.windowOf(habits, walk.id, TODAY))
        assertNull(misses.nextEnd(habits, TODAY, at(TODAY, "00:00")))
        assertEquals(0, Misses.stakeOf(habits, rolling.id, TODAY))
        assertEquals(0, Misses.stakeOf(habits, fajr.id, TODAY))
    }

    @Test
    fun `a must without a time of day is missed as its day ends, and saved by a tick in the past days`() {
        val untimed = Tracker(listOf(walk))
        val evening = misses.settle(untimed, looked, TODAY, at(TODAY, "23:59"))
        assertEquals(0, evening.bankChange)

        val morning = misses.settle(untimed, evening.ledger, TODAY + 1, at(TODAY + 1, "00:00"))

        assertEquals(-10, morning.bankChange)
        assertEquals(listOf(TimedDay(walk.id, TODAY, 10, isCharged = true, inTime = false)), morning.toMark)
        assertEquals(Misses.Settles.AT_DAY_END, Misses.settlesOf(untimed, walk.id, TODAY))
        assertEquals(at(TODAY + 1, "00:00"), misses.nextEnd(untimed, TODAY, at(TODAY, "12:00")))
        assertEquals(10, Misses.stakeOf(untimed, walk.id, TODAY))

        val ticked = misses.settle(untimed.marked(walk, TODAY, Checkmark.YES_MANUAL), morning.ledger, TODAY + 1, at(TODAY + 1, "09:00"))
        assertEquals(10, ticked.bankChange)
    }

    @Test
    fun `a weekly must is charged for each time short as its week ends, and a skip counts as a time`() {
        val gym = yesNo("Gym", times = 3, perDays = 7)
        // Weeks from Monday: TODAY, a Wednesday, is in the week of 7 December, which ends on Sunday 13.
        val sunday = TODAY + 4
        val habits = Tracker(listOf(gym)).withHabit(gym, HabitSetup(HabitTask.Confirm("Gym"), rewardMinutes = 20)).done(gym, listOf(TODAY))
        val lookedSunday = MissLedger(checkedAt = at(sunday, "12:00"))

        assertNull(Misses.settlesOf(habits, gym.id, TODAY))
        assertEquals(Misses.Settles.AT_PERIOD_END, Misses.settlesOf(habits, gym.id, sunday))

        val ended = misses.settle(habits, lookedSunday, sunday + 1, at(sunday + 1, "07:00"))

        assertEquals(-40, ended.bankChange)
        val charged = TimedDay(gym.id, sunday, 20, isCharged = true, inTime = false, short = 2, isPeriod = true)
        assertEquals(listOf(charged), ended.missed)
        assertEquals(40, ended.ledger.lost(gym.id, sunday))
        // No day of the week is marked not done: it's the week that fell short.
        assertTrue(ended.toMark.isEmpty())

        val skipped = misses.settle(habits.marked(gym, sunday, Checkmark.SKIP), ended.ledger, sunday + 1, at(sunday + 1, "08:00"))
        assertEquals(20, skipped.bankChange)
        assertEquals(listOf(MissChange.Excused(charged.copy(short = 1), 20, isSkipped = true)), skipped.changes)
        assertEquals(20, skipped.ledger.lost(gym.id, sunday))
    }

    @Test
    fun `a monthly must met by the end of its month costs nothing`() {
        val call = yesNo("Call", times = 2, perDays = 30)
        val lastDay = LocalDate.parse("2026-12-31").toEpochDay()
        val habits = Tracker(listOf(call)).done(call, listOf(TODAY, TODAY + 1))

        val ended = misses.settle(habits, MissLedger(checkedAt = at(lastDay, "12:00")), lastDay + 1, at(lastDay + 1, "07:00"))

        assertEquals(0, ended.bankChange)
        assertEquals(
            TimedDay(call.id, lastDay, 10, isCharged = false, inTime = true, short = 0, isPeriod = true),
            ended.ledger.of(call.id, lastDay),
        )
    }

    @Test
    fun `a time of day that ended before the last look isn't missed, as one just moved there`() {
        val settled = misses.settle(tracker, MissLedger(checkedAt = at(TODAY, "06:45")), TODAY, at(TODAY, "07:00"))

        assertEquals(0, settled.bankChange)
    }

    @Test
    fun `yesterday's time of day is settled the morning after, older days are dropped`() {
        val night = TimeWindow(LocalTime.of(21, 0), LocalTime.of(1, 0))
        val habits = Tracker(listOf(fajr)).withHabit(fajr, HabitSetup(HabitTask.Confirm("Qiyam"), window = night, rewardMinutes = 5))
        val old = TimedDay(fajr.id, TODAY - 3, 5, isCharged = true, inTime = false)

        val settled = misses.settle(habits, MissLedger(at(TODAY - 1, "20:00"), listOf(old)), TODAY, at(TODAY, "02:00"))

        assertEquals(-5, settled.bankChange)
        assertEquals(listOf(TimedDay(fajr.id, TODAY - 1, 5, isCharged = true, inTime = false)), settled.ledger.days)
    }

    @Test
    fun `the next look is when the next time of day ends`() {
        assertEquals(at(TODAY, "06:30"), misses.nextEnd(tracker, TODAY, at(TODAY, "06:00")))
        // Then the walk's day ends, at midnight.
        assertEquals(at(TODAY + 1, "00:00"), misses.nextEnd(tracker, TODAY, at(TODAY, "06:30")))
        assertEquals(at(TODAY + 1, "06:30"), misses.nextEnd(Tracker(listOf(fajr)).withHabit(fajr, timed()), TODAY, at(TODAY, "06:30")))
    }

    @Test
    fun `the ledger is saved as text and read back, ids with commas too`() {
        val ledger =
            MissLedger(
                checkedAt = 1_700_000_000_000,
                days =
                    listOf(
                        TimedDay("loop:a,b", TODAY, 10, isCharged = true, inTime = false),
                        TimedDay("loop:c", TODAY - 1, 0, isCharged = false, inTime = true),
                        TimedDay("loop:d,1", TODAY - 1, 20, isCharged = true, inTime = false, short = 2, isPeriod = true),
                    ),
            )

        assertEquals(ledger, MissLedger.decode(ledger.encode()))
        assertEquals(MissLedger(), MissLedger.decode(null))
        assertEquals(MissLedger(), MissLedger.decode("day,x,1,1,0,\nnonsense"))
    }
}
