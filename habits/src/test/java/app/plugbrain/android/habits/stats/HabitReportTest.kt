package app.plugbrain.android.habits.stats

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.marked
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HabitReportTest {
    private val wird = yesNo("Wird ")

    private fun report(
        tracker: Tracker,
        journal: List<JournalEntry> = emptyList(),
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ) = HabitReport.of(tracker, wird.id, TODAY, journal, firstDayOfWeek)!!

    @Test
    fun `the calendar is thirteen whole weeks, from the first day of the week, today in the last`() {
        val report = report(Tracker(listOf(wird)).done(wird, listOf(TODAY)))

        assertEquals(HabitReport.DAYS, report.calendar.size)
        assertEquals(DayOfWeek.MONDAY, LocalDate.ofEpochDay(report.calendarStart).dayOfWeek)
        assertTrue(TODAY - report.calendarStart in (HabitReport.DAYS - 7L until HabitReport.DAYS.toLong()))

        val sunday = report(Tracker(listOf(wird)), firstDayOfWeek = DayOfWeek.SUNDAY)
        assertEquals(DayOfWeek.SUNDAY, LocalDate.ofEpochDay(sunday.calendarStart).dayOfWeek)
    }

    @Test
    fun `each day is marked as it went`() {
        val tracker =
            Tracker(listOf(wird))
                .done(wird, listOf(TODAY - 5, TODAY - 3))
                .marked(wird, TODAY - 2, Checkmark.SKIP)
                .marked(wird, TODAY - 1, Checkmark.NO)

        val report = report(tracker)

        fun mark(day: Long) = report.calendar[(day - report.calendarStart).toInt()]

        assertEquals(DayMark.UNTRACKED, mark(TODAY - 6))
        assertEquals(DayMark.DONE, mark(TODAY - 5))
        assertEquals(DayMark.MISSED, mark(TODAY - 4))
        assertEquals(DayMark.DONE, mark(TODAY - 3))
        assertEquals(DayMark.SKIPPED, mark(TODAY - 2))
        assertEquals(DayMark.MISSED, mark(TODAY - 1))
        assertEquals(DayMark.LEFT, mark(TODAY))
        assertEquals(DayMark.FUTURE, mark(TODAY + 1))
    }

    @Test
    fun `a weekly habit met rests the rest of its week`() {
        val walk = yesNo("Walk", times = 1, perDays = 7)
        // TODAY is a Wednesday: done on Monday.
        val report = HabitReport.of(Tracker(listOf(walk)).done(walk, listOf(TODAY - 2)), walk.id, TODAY)!!

        assertEquals(DayMark.REST, report.calendar[(TODAY - report.calendarStart).toInt()])
    }

    @Test
    fun `a weekly habit's week still running isn't missed yet, a week gone by is`() {
        val walk = yesNo("Walk", times = 1, perDays = 7)
        // Done two weeks ago; TODAY is a Wednesday.
        val report = HabitReport.of(Tracker(listOf(walk)).done(walk, listOf(TODAY - 16)), walk.id, TODAY)!!

        fun mark(day: Long) = report.calendar[(day - report.calendarStart).toInt()]

        assertEquals(DayMark.REST, mark(TODAY - 1))
        assertEquals(DayMark.LEFT, mark(TODAY))
        assertEquals(DayMark.MISSED, mark(TODAY - 3))
    }

    @Test
    fun `the strength is Loop's score, day by day`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 120..TODAY)

        val report = report(tracker)

        assertEquals(HabitReport.DAYS, report.strengths.size)
        assertEquals(tracker.score(wird.id, TODAY).toFloat(), report.strength)
        assertEquals(tracker.score(wird.id, TODAY - 30).toFloat(), report.strengths[report.strengths.size - 31])
        assertEquals(HabitHealth.THRIVING, report.health)
    }

    @Test
    fun `the streak, the counts and the minutes it earned`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 40..TODAY)
        val journal =
            listOf(
                JournalEntry(0, TODAY - 1, JournalEvent.TICK.code, habit = wird.id, value = 10),
                JournalEntry(0, TODAY, JournalEvent.TICK.code, habit = wird.id, value = 10),
                JournalEntry(0, TODAY, JournalEvent.UNTICK.code, habit = wird.id, value = 10),
                JournalEntry(0, TODAY, JournalEvent.TICK.code, habit = wird.id, value = 10),
                JournalEntry(0, TODAY, JournalEvent.TICK.code, habit = "loop:other", value = 5),
            )

        val report = report(tracker, journal)

        assertEquals(41, report.streak.current)
        assertEquals(41, report.timesDone)
        assertEquals(30, report.doneLastMonth)
        assertEquals(20, report.minutesEarned)
        assertEquals(TODAY - 40, report.since)
        assertEquals("Wird", report.name)
    }

    @Test
    fun `the weekday it slips on, when one stands out`() {
        // Done every day but Fridays for thirteen weeks.
        val days = (TODAY - 90 until TODAY).filter { LocalDate.ofEpochDay(it).dayOfWeek != DayOfWeek.FRIDAY }
        val report = report(Tracker(listOf(wird)).done(wird, days))

        assertEquals(DayOfWeek.FRIDAY, report.slipsOn)
        assertEquals(0f, report.weekdays.single { it.day == DayOfWeek.FRIDAY }.keptRate)
        assertEquals(DayOfWeek.MONDAY, report.weekdays.first().day)
    }

    @Test
    fun `no weekday stands out when the misses are spread`() {
        val days = (TODAY - 90 until TODAY).filter { it % 5 != 0L }

        assertNull(report(Tracker(listOf(wird)).done(wird, days)).slipsOn)
        assertNull(report(Tracker(listOf(wird))).slipsOn)
    }

    @Test
    fun `a bonus habit says so, and an unknown habit has no report`() {
        val tracker = Tracker(listOf(wird)).withHabit(wird, HabitSetup(HabitTask.Confirm("Wird"), isBonus = true))

        assertTrue(report(tracker).isBonus)
        assertNull(HabitReport.of(tracker, "loop:gone", TODAY))
    }
}
