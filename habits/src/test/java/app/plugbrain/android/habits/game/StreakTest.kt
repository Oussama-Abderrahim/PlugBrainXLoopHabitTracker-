package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import app.plugbrain.android.habits.tracker.withShield
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals

class StreakTest {
    private val wird = yesNo("Wird")

    private fun streak(tracker: Tracker) = Streak.of(HabitHistory(tracker, wird.id), TODAY)

    @Test
    fun `days done in a row, and today doesn't break it before it's over`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 5 until TODAY)

        assertEquals(Streak(current = 5, best = 5), streak(tracker))
        assertEquals(6, streak(tracker.done(wird, listOf(TODAY))).current)
    }

    @Test
    fun `a missed day starts it over, and the best stays`() {
        val tracker =
            Tracker(
                listOf(wird),
            ).done(wird, TODAY - 6..TODAY - 4).marked(wird, TODAY - 3, Checkmark.NO).done(wird, listOf(TODAY - 1))

        // TODAY - 2 has no check mark at all: missed too.
        assertEquals(Streak(current = 1, best = 3), streak(tracker))
    }

    @Test
    fun `skipped days neither count nor break it`() {
        val tracker =
            Tracker(
                listOf(wird),
            ).done(wird, TODAY - 4..TODAY - 3).marked(wird, TODAY - 2, Checkmark.SKIP).done(wird, listOf(TODAY - 1))

        assertEquals(3, streak(tracker).current)
    }

    @Test
    fun `a habit on set days only counts its days`() {
        val mondays = HabitSetup(HabitTask.Confirm("Fast"), weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        val fasts = (0..2).flatMap { week -> listOf(TODAY - 9 - week * 7, TODAY - 6 - week * 7) } + (TODAY - 2)
        val tracker = Tracker(listOf(wird)).withHabit(wird, mondays).done(wird, fasts)

        assertEquals(7, streak(tracker).current)
    }

    @Test
    fun `a week in a row earns a shield, spent on the next miss`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 10..TODAY - 4).done(wird, TODAY - 2 until TODAY)

        assertEquals(Streak(current = 9, best = 9, shields = 0), streak(tracker))
        assertEquals(Streak(current = 7, best = 7, shields = 1), streak(Tracker(listOf(wird)).done(wird, TODAY - 7 until TODAY)))
    }

    @Test
    fun `a shield bought takes the next miss, even that day's`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 6..TODAY - 4).done(wird, listOf(TODAY - 2, TODAY - 1))

        // TODAY - 3 missed: the streak started over.
        assertEquals(Streak(current = 2, best = 3), streak(tracker))
        // A shield bought that day, or before, takes it.
        assertEquals(Streak(current = 5, best = 5), streak(tracker.withShield(wird.id, TODAY - 3)))
        // Bought after, it waits for the next miss.
        assertEquals(Streak(current = 2, best = 3, shields = 1), streak(tracker.withShield(wird.id, TODAY - 1)))
        assertEquals(Streak(current = 2, best = 3, shields = 1), streak(tracker.withShield(wird.id, TODAY)))
    }

    @Test
    fun `a shield bought adds to the ones earned, up to the most a streak holds`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 14 until TODAY)

        assertEquals(2, streak(tracker).shields)
        assertEquals(2, streak(tracker.withShield(wird.id, TODAY)).shields)
        assertEquals(2, streak(Tracker(listOf(wird)).done(wird, TODAY - 7 until TODAY).withShield(wird.id, TODAY)).shields)
    }

    @Test
    fun `a weekly habit counts the weeks it met, not the days`() {
        val gym = yesNo("Gym", times = 2, perDays = 7)
        // Weeks from Monday: the one before last and the last met, this one has one of two so far.
        val days = listOf(TODAY - 16, TODAY - 15, TODAY - 9, TODAY - 6, TODAY - 1)
        val tracker = Tracker(listOf(gym)).done(gym, days)

        assertEquals(2, Streak.of(HabitHistory(tracker, gym.id), TODAY).current)
    }

    @Test
    fun `a habit never marked has no streak`() {
        assertEquals(Streak(), streak(Tracker(listOf(wird))))
    }
}
