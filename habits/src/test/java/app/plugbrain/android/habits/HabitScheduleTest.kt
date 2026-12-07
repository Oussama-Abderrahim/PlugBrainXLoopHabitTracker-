package app.plugbrain.android.habits

import app.plugbrain.android.habits.tracker.Checkmark
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HabitScheduleTest {
    // A Wednesday.
    private val wednesday = LocalDate.parse("2026-12-09").toEpochDay()
    private val monday = wednesday - 2
    private val sunday = wednesday + 4

    @Test
    fun `the kind follows Loop's frequency, or the set days`() {
        assertEquals(HabitSchedule.Kind.DAILY, HabitSchedule.EVERY_DAY.kind)
        assertEquals(HabitSchedule.Kind.DAILY, HabitSchedule(times = 7, perDays = 7).kind)
        assertEquals(HabitSchedule.Kind.WEEKLY, HabitSchedule(times = 3, perDays = 7).kind)
        assertEquals(HabitSchedule.Kind.MONTHLY, HabitSchedule(times = 2, perDays = 30).kind)
        assertEquals(HabitSchedule.Kind.OTHER, HabitSchedule(times = 1, perDays = 2).kind)
        assertEquals(
            HabitSchedule.Kind.WEEKDAYS,
            HabitSchedule(times = 2, perDays = 7, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)).kind,
        )
    }

    @Test
    fun `a daily habit is due until ticked, and off when skipped`() {
        val schedule = HabitSchedule.EVERY_DAY

        assertEquals(Due(DueState.DUE), schedule.on(wednesday, { null }))
        assertEquals(Due(DueState.DONE, done = 1), schedule.on(wednesday, { Checkmark.YES_MANUAL }))
        assertEquals(DueState.OFF, schedule.on(wednesday, { Checkmark.SKIP }).state)
        assertTrue(schedule.on(wednesday, { null }).isUrgent)
    }

    @Test
    fun `a habit on set days is off on the others`() {
        val schedule = HabitSchedule(times = 2, perDays = 7, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY))

        assertEquals(DueState.DUE, schedule.on(wednesday, { null }).state)
        assertEquals(DueState.DUE, schedule.on(monday, { null }).state)
        assertEquals(DueState.OFF, schedule.on(wednesday + 1, { null }).state)
        assertFalse(schedule.isDueOn(sunday))
    }

    @Test
    fun `a weekly habit counts its calendar week, from the week's first day`() {
        val schedule = HabitSchedule(times = 2, perDays = 7)
        val ticks = mapOf(monday to Checkmark.YES_MANUAL)

        val due = schedule.on(wednesday, ticks::get)

        assertEquals(Due(DueState.DUE, done = 1, times = 2, daysLeft = 5), due)
        assertFalse(due.isUrgent)
        assertEquals(monday..sunday, schedule.period(wednesday))
        // Weeks from Saturday: Monday is in the same week as Wednesday, the Saturday before isn't.
        assertEquals(wednesday - 4..wednesday + 2, schedule.period(wednesday, DayOfWeek.SATURDAY))
    }

    @Test
    fun `a weekly habit is met once it has its days, and urgent when every day left is needed`() {
        val schedule = HabitSchedule(times = 2, perDays = 7)
        val met = mapOf(monday to Checkmark.YES_MANUAL, monday + 1 to Checkmark.YES_MANUAL)

        assertEquals(DueState.MET, schedule.on(wednesday, met::get).state)
        assertTrue(schedule.on(sunday, { null }).isUrgent)
        assertTrue(schedule.on(sunday - 1, { null }).isUrgent)
        assertFalse(schedule.on(sunday - 2, { null }).isUrgent)
    }

    @Test
    fun `Loop's automatic ticks don't count towards the period`() {
        val schedule = HabitSchedule(times = 2, perDays = 7)
        val ticks = mapOf(monday to Checkmark.YES_MANUAL, monday + 1 to Checkmark.YES_AUTO)

        assertEquals(1, schedule.on(wednesday, ticks::get).done)
    }

    @Test
    fun `a monthly habit counts its calendar month`() {
        val schedule = HabitSchedule(times = 4, perDays = 30)
        val first = LocalDate.parse("2026-12-01").toEpochDay()

        val due = schedule.on(wednesday, mapOf(first to Checkmark.YES_MANUAL)::get)

        assertEquals(first..LocalDate.parse("2026-12-31").toEpochDay(), schedule.period(wednesday))
        assertEquals(Due(DueState.DUE, done = 1, times = 4, daysLeft = 23), due)
    }

    @Test
    fun `any other frequency counts the last days, and only today is left`() {
        val schedule = HabitSchedule(times = 1, perDays = 2)

        assertEquals(DueState.MET, schedule.on(wednesday, mapOf(wednesday - 1 to Checkmark.YES_MANUAL)::get).state)
        assertEquals(
            Due(DueState.DUE, done = 0, times = 1, daysLeft = 1),
            schedule.on(wednesday, mapOf(wednesday - 2 to Checkmark.YES_MANUAL)::get),
        )
    }
}
