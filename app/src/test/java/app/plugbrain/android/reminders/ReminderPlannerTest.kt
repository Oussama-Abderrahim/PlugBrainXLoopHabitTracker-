package app.plugbrain.android.reminders

import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

// A Wednesday; weeks start on Monday.
private val TODAY = LocalDate.parse("2026-12-09").toEpochDay()

private fun at(
    hour: Int,
    minute: Int = 0,
    day: Long = TODAY,
): Long = LocalDate.ofEpochDay(day).atTime(hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

private fun habit(
    name: String,
    category: String = "",
    times: Int = 1,
    perDays: Int = 1,
) = LoopHabit(name = name, type = LoopHabit.Type.YES_NO, category = category, frequencyNumerator = times, frequencyDenominator = perDays)

private fun setup(
    name: String,
    window: TimeWindow? = null,
    isBonus: Boolean = false,
) = HabitSetup(HabitTask.Confirm(name), window = window, isBonus = isBonus)

private fun Tracker.done(
    habit: LoopHabit,
    days: Iterable<Long>,
): Tracker = days.fold(this) { tracker, day -> tracker.withValue(habit.id, day, Checkmark.YES_MANUAL) }

/** The reminders' rules: what's due when, the most a day, quiet hours and mutes. */
class ReminderPlannerTest {
    private val fajr = habit("الفجر", category = "Prayers")
    private val wird = habit("الورد الأول")
    private val duha = habit("الضحى")
    private val qiyam = habit("قيام الليل")
    private val walk = habit("Walk")
    private val weekly = habit("Call family", times = 1, perDays = 7)

    private val settings = ReminderSettings(isOn = true)

    private fun planner(
        settings: ReminderSettings = this.settings,
        dayStart: LocalTime = LocalTime.MIDNIGHT,
    ) = ReminderPlanner(settings, dayStart, ZoneOffset.UTC)

    private fun tracker(
        vararg habits: LoopHabit,
        setups: Map<String, HabitSetup> = emptyMap(),
    ) = Tracker(habits.toList(), setups = setups)

    private val windows =
        mapOf(
            duha.id to setup("الضحى", window = TimeWindow(LocalTime.of(8, 0), LocalTime.of(11, 0))),
            qiyam.id to setup("قيام الليل", window = TimeWindow(LocalTime.of(23, 0), LocalTime.of(5, 0))),
        )

    @Test
    fun `the check-in comes at its time with the musts left today, not bonus, done or muted ones`() {
        val checks = tracker(fajr, wird, duha, walk, setups = mapOf(walk.id to setup("Walk", isBonus = true))).done(wird, listOf(TODAY))
        val log = ReminderLog(mutedUntil = mapOf(duha.id to TODAY + 6))

        assertEquals(emptyList<Reminder>(), planner().plan(at(20, 59), TODAY, checks, log).show)
        val plan = planner().plan(at(21), TODAY, checks, log)

        // Missed, fajr costs its reward.
        assertEquals(
            listOf(Reminder.CheckIn(listOf(ReminderHabit(fajr.id, "الفجر")), stakeMinutes = checks.setup(fajr.id)!!.rewardMinutes)),
            plan.show,
        )
        assertEquals(1, plan.log.posted)
        assertTrue(Reminder.CHECK_IN in plan.log.handled)
    }

    @Test
    fun `a reminder comes once, and a new day starts over`() {
        val checks = tracker(fajr)
        val first = planner().plan(at(21), TODAY, checks, ReminderLog())

        assertEquals(emptyList<Reminder>(), planner().plan(at(22), TODAY, checks, first.log).show)
        assertEquals(1, planner().plan(at(21, day = TODAY + 1), TODAY + 1, checks, first.log).show.size)
    }

    @Test
    fun `nothing left means no check-in`() {
        val checks = tracker(fajr).done(fajr, listOf(TODAY))

        val plan = planner().plan(at(21), TODAY, checks, ReminderLog())

        assertEquals(emptyList<Reminder>(), plan.show)
        assertEquals(0, plan.log.posted)
    }

    @Test
    fun `the check-in puts the habits falling behind first, and names the longest streak at stake`() {
        // Wird done for 10 days in a row up to yesterday; Fajr last done 10 days ago.
        val checks = tracker(wird, fajr).done(wird, TODAY - 10 until TODAY).done(fajr, listOf(TODAY - 10))

        // Fajr's morning alert comes with it, as the check-in has had its place kept.
        val checkIn = planner().plan(at(21), TODAY, checks, ReminderLog()).show.filterIsInstance<Reminder.CheckIn>().single()

        assertEquals(listOf(fajr.id, wird.id), checkIn.left.map { it.id })
        assertEquals(StreakAtStake(ReminderHabit(wird.id, "الورد الأول"), 10), checkIn.streak)
    }

    @Test
    fun `a short streak isn't called out`() {
        val checks = tracker(wird).done(wird, TODAY - 3 until TODAY)

        val checkIn = planner().plan(at(21), TODAY, checks, ReminderLog()).show.single() as Reminder.CheckIn

        assertNull(checkIn.streak)
    }

    @Test
    fun `a weekly habit is left today only once its week needs today`() {
        val checks = tracker(weekly)
        val sunday = TODAY + 4

        assertEquals(emptyList<Reminder>(), planner().plan(at(21), TODAY, checks, ReminderLog()).show)
        assertEquals(
            listOf(
                Reminder.CheckIn(listOf(ReminderHabit(weekly.id, "Call family")), stakeMinutes = checks.setup(weekly.id)!!.rewardMinutes),
            ),
            planner().plan(at(21, day = sunday), sunday, checks, ReminderLog()).show,
        )
    }

    @Test
    fun `a time of day gets a reminder half an hour before it ends, with what missing it costs, while it's left`() {
        val checks = tracker(duha, setups = windows)
        val stake = windows.getValue(duha.id).rewardMinutes

        assertEquals(emptyList<Reminder>(), planner().plan(at(10, 29), TODAY, checks, ReminderLog()).show)
        assertEquals(
            listOf(Reminder.WindowEnding(ReminderHabit(duha.id, "الضحى"), 30, stake)),
            planner().plan(at(10, 30), TODAY, checks, ReminderLog()).show,
        )
        // The phone slept through it: it comes late, with the minutes really left.
        assertEquals(
            listOf(Reminder.WindowEnding(ReminderHabit(duha.id, "الضحى"), 15, stake)),
            planner().plan(at(10, 45), TODAY, checks, ReminderLog()).show,
        )
        assertEquals(emptyList<Reminder>(), planner().plan(at(11), TODAY, checks, ReminderLog()).show)
        assertEquals(emptyList<Reminder>(), planner().plan(at(10, 30), TODAY, checks.done(duha, listOf(TODAY)), ReminderLog()).show)
        // Marked not done, it's missed already: no reminder can help.
        assertEquals(
            emptyList<Reminder>(),
            planner().plan(at(10, 30), TODAY, checks.withValue(duha.id, TODAY, Checkmark.NO), ReminderLog()).show,
        )
    }

    @Test
    fun `quiet hours hold every reminder but the check-in`() {
        val checks = tracker(qiyam, setups = windows)
        val late = settings.copy(checkIn = LocalTime.of(23, 30))

        // قيام الليل ends at 05:00, in the quiet hours from 23:00 to 07:00.
        val night = planner(late).plan(at(4, 30), TODAY, checks, ReminderLog())
        val evening = planner(late).plan(at(23, 30), TODAY, checks, night.log)

        assertEquals(emptyList<Reminder>(), night.show)
        assertEquals(listOf(Held("window_ending", HeldReason.QUIET)), night.held)
        assertEquals(1, evening.show.size)
        assertTrue(evening.show.single() is Reminder.CheckIn)
    }

    @Test
    fun `the most a day keeps one for the check-in`() {
        val dhuhaSoon = TimeWindow(LocalTime.of(12, 0), LocalTime.of(13, 0))
        val checks = tracker(duha, wird, setups = windows + (wird.id to setup("الورد الأول", window = dhuhaSoon)))

        val morning = planner().plan(at(10, 30), TODAY, checks, ReminderLog())
        val noon = planner().plan(at(12, 30), TODAY, checks, morning.log)
        val evening = planner().plan(at(21), TODAY, checks, noon.log)

        assertEquals(1, morning.show.size)
        assertEquals(listOf(Held("window_ending", HeldReason.CAP)), noon.held)
        assertTrue(evening.show.single() is Reminder.CheckIn)
        assertEquals(2, evening.log.posted)
    }

    @Test
    fun `without a check-in, the others share the day`() {
        val dhuhaSoon = TimeWindow(LocalTime.of(12, 0), LocalTime.of(13, 0))
        val checks = tracker(duha, wird, setups = windows + (wird.id to setup("الورد الأول", window = dhuhaSoon)))
        val noCheckIn = settings.copy(checkIn = null)

        val morning = planner(noCheckIn).plan(at(10, 30), TODAY, checks, ReminderLog())
        val noon = planner(noCheckIn).plan(at(12, 30), TODAY, checks, morning.log)

        assertEquals(1, noon.show.size)
        assertEquals(2, noon.log.posted)
    }

    @Test
    fun `a slipping habit comes up once quiet hours end, and again only a week later unless it got worse`() {
        val checks = tracker(fajr, wird).done(fajr, listOf(TODAY - 10)).done(wird, TODAY - 20 until TODAY)
        val behind = Reminder.Slipping(ReminderHabit(fajr.id, "الفجر"), HabitHealth.BEHIND)

        assertEquals(emptyList<Reminder>(), planner().plan(at(6, 59), TODAY, checks, ReminderLog()).show)
        val first = planner().plan(at(7), TODAY, checks, ReminderLog())
        val tomorrow = planner().plan(at(7, day = TODAY + 1), TODAY + 1, checks, first.log)
        val nextWeek = planner().plan(at(7, day = TODAY + 7), TODAY + 7, checks, tomorrow.log)

        assertEquals(listOf(behind), first.show)
        assertEquals("behind", first.show.single().kind)
        assertEquals(emptyList<Reminder>(), tomorrow.show)
        assertEquals(listOf(behind), nextWeek.show)
    }

    @Test
    fun `a muted tag gets no reminder`() {
        val checks = tracker(fajr, wird)

        val checkIn = planner(settings.copy(mutedTags = setOf("Prayers"))).plan(at(21), TODAY, checks, ReminderLog()).show.single()

        assertEquals(listOf(wird.id), (checkIn as Reminder.CheckIn).left.map { it.id })
    }

    @Test
    fun `the next look is the soonest time a reminder could be due`() {
        val checks = tracker(duha, qiyam, setups = windows)

        assertEquals(at(4, 30), planner().next(at(0, 10), TODAY, checks))
        assertEquals(at(7), planner().next(at(4, 30), TODAY, checks))
        assertEquals(at(10, 30), planner().next(at(7), TODAY, checks))
        assertEquals(at(21), planner().next(at(10, 30), TODAY, checks))
        assertEquals(at(4, 30, day = TODAY + 1), planner().next(at(21), TODAY, checks))
        assertNull(planner(settings.copy(isOn = false)).next(at(21), TODAY, checks))
    }

    @Test
    fun `a window crossing midnight ends the day after it starts`() {
        val times = ReminderTimes(settings, LocalTime.of(4, 0), ZoneOffset.UTC)

        // Days start at 04:00: the night's قيام الليل ends at 05:00, in the day that started at 04:00.
        assertEquals(
            listOf(Ending(at(4, 30, day = TODAY), at(5, day = TODAY))),
            times.endings(TimeWindow(LocalTime.of(23, 0), LocalTime.of(5, 0)), TODAY),
        )
        // A window shorter than the lead gets its reminder as it opens.
        assertEquals(
            listOf(Ending(at(12, 0), at(12, 20))),
            times.endings(TimeWindow(LocalTime.of(12, 0), LocalTime.of(12, 20)), TODAY),
        )
    }
}
