package app.plugbrain.android.habits.stats

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BrainReportTest {
    private val fajr = yesNo("Fajr", category = "Prayers")
    private val dhuhr = yesNo("Dhuhr", category = "Prayers")
    private val duha = yesNo("Duha")
    private val walk = yesNo("Walk", times = 1, perDays = 7)
    private val habits =
        Tracker(listOf(fajr, dhuhr, duha, walk)).withHabit(duha, HabitSetup(HabitTask.Confirm("Duha"), isBonus = true))

    // TODAY is a Wednesday: this week is Monday to Sunday.
    private val monday = TODAY - 2

    private fun day(date: String) = LocalDate.parse(date).toEpochDay()

    @Test
    fun `a week starts on the first day of the week, a month on its first`() {
        assertEquals(monday..monday + 6, reportPeriod(ReportSpan.WEEK, TODAY))
        assertEquals(TODAY - 3..TODAY + 3, reportPeriod(ReportSpan.WEEK, TODAY, DayOfWeek.SUNDAY))
        assertEquals(day("2026-12-01")..day("2026-12-31"), reportPeriod(ReportSpan.MONTH, TODAY))
        assertEquals(day("2026-02-01")..day("2026-02-28"), reportPeriod(ReportSpan.MONTH, day("2026-02-14")))
    }

    @Test
    fun `this week counts up to today, the musts kept of due`() {
        // Fajr every day; Dhuhr missed on Tuesday and not done yet today.
        val tracker =
            habits
                .done(fajr, monday - 10..TODAY)
                .done(dhuhr, (monday - 10..monday))
                .done(duha, listOf(monday, TODAY))

        val report = BrainReport.of(tracker, ReportSpan.WEEK, TODAY, TODAY)!!

        assertTrue(report.isCurrent)
        assertEquals(monday..TODAY, report.counted)
        assertEquals(3 + 1 + 2, report.habitsDone)
        // Fajr 3 days, Dhuhr Monday; Dhuhr's Tuesday missed, today not over.
        assertEquals(4, report.mustsKept)
        assertEquals(1, report.mustsMissed)
        assertEquals(0.8f, report.mustRate)
        assertEquals(2, report.bonusDone)
        assertEquals(1, report.perfectDays)
        val game = BrainGame(tracker)
        assertEquals((monday..TODAY).sumOf { game.day(it).xp.toLong() }, report.xp)
    }

    @Test
    fun `a weekly habit counts in the week it ends`() {
        val lastWeek = BrainReport.of(habits.done(walk, listOf(monday - 3)), ReportSpan.WEEK, monday - 1, TODAY)!!
        val thisWeek = BrainReport.of(habits.done(walk, listOf(monday - 3, monday)), ReportSpan.WEEK, TODAY, TODAY)!!

        assertEquals(1, lastWeek.habits.single { it.habitId == walk.id }.kept)
        assertFalse(lastWeek.isCurrent)
        assertEquals(1, thisWeek.habits.single { it.habitId == walk.id }.kept)
    }

    @Test
    fun `the time bank, the gate and the phone come from the journal`() {
        val journal =
            listOf(
                JournalEntry(0, monday - 1, JournalEvent.BANK_DEPOSIT.code, value = 99),
                JournalEntry(0, monday, JournalEvent.BANK_DEPOSIT.code, value = 30),
                JournalEntry(0, monday, JournalEvent.BANK_TAKE_BACK.code, value = 10),
                JournalEntry(0, TODAY, JournalEvent.BANK_SPENT.code, value = 15),
                JournalEntry(0, monday, JournalEvent.GATE_SHOWN.code, value = 2),
                JournalEntry(0, monday, JournalEvent.GATE_SHOWN.code, value = 3),
                JournalEntry(0, monday, JournalEvent.GATE_LEFT.code),
                JournalEntry(0, monday, JournalEvent.GATE_UNLOCKED.code, value = 10),
                JournalEntry(0, monday, JournalEvent.APP_TIME.code, app = "com.video", value = 600),
                JournalEntry(0, monday, JournalEvent.APP_TIME.code, app = "com.notes", value = 300),
                JournalEntry(0, monday, JournalEvent.SCREEN_TIME.code, value = 7200),
                JournalEntry(0, TODAY - 1, JournalEvent.SCREEN_TIME.code, value = 3600),
            )

        val report = BrainReport.of(habits, ReportSpan.WEEK, TODAY, TODAY, journal, blockedApps = setOf("com.video"))!!

        assertEquals(20, report.minutesEarned)
        assertEquals(15, report.minutesSpent)
        assertEquals(2, report.gatesShown)
        assertEquals(1, report.gatesLeft)
        assertEquals(1, report.gatesUnlocked)
        assertEquals(600, report.blockedSeconds)
        assertEquals(10_800, report.screenSeconds)
        assertEquals(2, report.screenDays)
        assertNull(report.journalSince)
    }

    @Test
    fun `a journal begun inside the period says from when`() {
        val journal = listOf(JournalEntry(0, TODAY - 1, JournalEvent.JOURNAL_STARTED.code))

        assertEquals(TODAY - 1, BrainReport.of(habits, ReportSpan.WEEK, TODAY, TODAY, journal)!!.journalSince)
    }

    @Test
    fun `the habits that grew stronger and weaker`() {
        val tracker = habits.done(fajr, TODAY - 10..TODAY).done(dhuhr, TODAY - 60..monday - 1)

        val report = BrainReport.of(tracker, ReportSpan.WEEK, TODAY, TODAY)!!

        assertEquals(listOf(fajr.id), report.stronger.map { it.habitId })
        assertEquals(listOf(dhuhr.id), report.weaker.map { it.habitId })
    }

    @Test
    fun `no report for a period after today`() {
        assertNull(BrainReport.of(habits, ReportSpan.WEEK, TODAY + 7, TODAY))
    }
}
