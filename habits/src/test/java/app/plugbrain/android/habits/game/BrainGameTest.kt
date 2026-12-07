package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BrainGameTest {
    private val fajr = yesNo("Fajr", category = "Prayers")
    private val dhuhr = yesNo("Dhuhr", category = "Prayers")
    private val duha = yesNo("Duha", category = "Nawafil")
    private val prayers = Tracker(listOf(fajr, dhuhr, duha)).withHabit(duha, HabitSetup(HabitTask.Confirm("Duha"), isBonus = true))

    @Test
    fun `a habit gives ten XP and ten for each minute of its reward, a counter a fifth more`() {
        assertEquals(110, BrainGame.xpOf(HabitSetup(HabitTask.Confirm("Read"))))
        assertEquals(132, BrainGame.xpOf(HabitSetup(HabitTask.Counter("Tasbih", 100))))
        assertEquals(10, BrainGame.xpOf(HabitSetup(HabitTask.Confirm("Read"), rewardMinutes = 0)))
    }

    @Test
    fun `a row of musts all done is a full row, and every must done a perfect day`() {
        val day = BrainGame(prayers.done(fajr, listOf(TODAY)).done(dhuhr, listOf(TODAY))).day(TODAY)

        assertEquals(listOf(FullRow("Prayers", "Prayers", 2)), day.fullRows)
        assertTrue(day.isPerfect)
        // Two ticks, the row, the perfect day; the bonus habit wasn't needed.
        assertEquals(2 * 110 + 2 * BrainGame.FULL_ROW_XP_PER_HABIT + BrainGame.PERFECT_DAY_XP, day.xp)
    }

    @Test
    fun `a must left undone means no row and no perfect day`() {
        val day = BrainGame(prayers.done(fajr, listOf(TODAY)).done(duha, listOf(TODAY))).day(TODAY)

        assertEquals(emptyList(), day.fullRows)
        assertFalse(day.isPerfect)
        assertEquals(220, day.xp)
    }

    @Test
    fun `the brain adds up every day, and counts the perfect days in a row`() {
        val tracker = prayers.done(fajr, TODAY - 3..TODAY).done(dhuhr, TODAY - 2 until TODAY)

        val brain = BrainGame(tracker).brain(TODAY)

        // Four Fajr, two Dhuhr, two full rows and perfect days; today isn't over, so it doesn't break the run.
        assertEquals(6L * 110 + 2 * (40 + 200), brain.xp)
        assertEquals(2, brain.perfectDays)
    }

    @Test
    fun `the tick that fills a row and the day tells it`() {
        val before = prayers.done(fajr, listOf(TODAY))
        val after = before.done(dhuhr, listOf(TODAY))

        val events = BrainGame.events(before, after, TODAY, TODAY)

        assertEquals(listOf(FullRow("Prayers", "Prayers", 2), GameEvent.PerfectDay), events)
    }

    @Test
    fun `crossing a level is an event too`() {
        // Four days of 110 XP, then a fifth crosses 500.
        val before = Tracker(listOf(fajr)).done(fajr, TODAY - 4 until TODAY)
        val after = before.done(fajr, listOf(TODAY))

        assertEquals(listOf(GameEvent.LevelUp(2)), BrainGame.events(before, after, TODAY, TODAY))
    }

    @Test
    fun `levels take a little longer each time`() {
        assertEquals(1, BrainLevel.of(0).level)
        assertEquals(1, BrainLevel.of(499).level)
        assertEquals(2, BrainLevel.of(500).level)
        assertEquals(3, BrainLevel.of(2_000).level)
        assertEquals(0.5f, BrainLevel.of(1_250).progress)
        assertEquals(2, BrainLevel.of(500L * 10 * 10).titleIndex)
    }

    @Test
    fun `the brain counts from a day, leaving out the history before it`() {
        val tracker = Tracker(listOf(fajr)).done(fajr, TODAY - 9..TODAY)

        assertEquals(10L * 110, BrainGame(tracker).brain(TODAY).xp)
        assertEquals(3L * 110, BrainGame(tracker).brain(TODAY, from = TODAY - 2).xp)
        // A start before the history is the history's start.
        assertEquals(10L * 110, BrainGame(tracker).brain(TODAY, from = TODAY - 400).xp)
    }

    @Test
    fun `the day to count from puts the brain at a level, but not before the earliest day`() {
        // 110 XP a day: level 3 starts at 2,000 XP, which takes 19 days.
        val tracker = Tracker(listOf(fajr)).done(fajr, TODAY - 99..TODAY)

        val from = BrainGame.countFrom(tracker, TODAY, level = 3, earliest = TODAY - 365)

        assertEquals(TODAY - 18, from)
        assertEquals(3, BrainGame(tracker).brain(TODAY, from).level.level)
        assertEquals(TODAY - 10, BrainGame.countFrom(tracker, TODAY, level = 3, earliest = TODAY - 10))
        assertEquals(TODAY - 10, BrainGame.countFrom(Tracker(listOf(fajr)), TODAY, level = 3, earliest = TODAY - 10))
    }

    @Test
    fun `a level crossed counts from the brain's start`() {
        val before = Tracker(listOf(fajr)).done(fajr, TODAY - 30 until TODAY)
        val after = before.done(fajr, listOf(TODAY))

        // From four days back, today's tick crosses 500 XP.
        assertEquals(listOf(GameEvent.LevelUp(2)), BrainGame.events(before, after, TODAY, TODAY, from = TODAY - 4))
        assertEquals(emptyList(), BrainGame.events(before, after, TODAY, TODAY, from = TODAY - 10))
    }
}
