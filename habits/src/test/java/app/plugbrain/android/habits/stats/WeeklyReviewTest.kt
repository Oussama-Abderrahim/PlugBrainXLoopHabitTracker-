package app.plugbrain.android.habits.stats

import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WeeklyReviewTest {
    // TODAY is a Wednesday: the review's Thursday is tomorrow, its week from Friday 4 December.
    private val thursday = TODAY + 1
    private val week = thursday - 6..thursday
    private val fajr = yesNo("Fajr")
    private val walk = yesNo("Walk")

    @Test
    fun `the review comes on Thursday evening, and the last one stands until then`() {
        assertEquals(thursday, WeeklyReview.latest(thursday, LocalTime.of(20, 0)))
        assertEquals(thursday - 7, WeeklyReview.latest(thursday, LocalTime.of(19, 59)))
        assertEquals(thursday, WeeklyReview.latest(thursday + 1, LocalTime.of(8, 0)))
        assertEquals(thursday - 7, WeeklyReview.latest(TODAY, LocalTime.of(23, 0)))
    }

    @Test
    fun `a better week has its wins, and the must missed most is the one to rescue`() {
        val tracker =
            Tracker(listOf(fajr, walk))
                .done(fajr, (thursday - 20..thursday).toList())
                .done(walk, (thursday - 13..thursday - 7).toList() + listOf(thursday - 5, thursday - 2, thursday))
        val beaten = FightResult("walter", Difficulty.CHAMPION, won = true, day = thursday - 3, coins = 210)

        val review = WeeklyReview.of(tracker, thursday, thursday, results = listOf(beaten, beaten.copy(day = thursday - 8)))!!

        assertEquals(week, review.days)
        assertEquals(listOf(beaten), review.fights)
        assertEquals(
            listOf(Win.BossBeaten("walter", isRaid = false), Win.PerfectDays(3), Win.LongStreak("Fajr", 21)),
            review.wins,
        )
        assertEquals(Rescue(walk.id, "Walk", walk.color, missed = 4, due = 7, fix = Fix.FewerDays(5)), review.rescue)
    }

    @Test
    fun `a week without a must missed twice has none to rescue`() {
        val tracker = Tracker(listOf(fajr)).done(fajr, week.toList() - (thursday - 1))

        assertNull(WeeklyReview.of(tracker, thursday, thursday)!!.rescue)
    }

    @Test
    fun `the fix is an hour more for a timed must, then a shorter count, never a dhikr's`() {
        val dawn = TimeWindow(LocalTime.of(5, 0), LocalTime.of(6, 30))
        val pushUps = yesNo("Push-ups")
        val tasbih = yesNo("Tasbih")
        val gym = yesNo("Gym", times = 3, perDays = 7)
        val tracker =
            Tracker(listOf(fajr, pushUps, tasbih, gym))
                .withHabit(fajr, HabitSetup(HabitTask.Confirm("Fajr"), window = dawn))
                .withHabit(pushUps, HabitSetup(HabitTask.Counter("Push-up", 30)))
                .withHabit(tasbih, HabitSetup(HabitTask.Counter("سبحان الله", 100)))

        assertEquals(Fix.LongerTime(dawn, TimeWindow(LocalTime.of(5, 0), LocalTime.of(7, 30))), WeeklyReview.fixFor(tracker, fajr.id))
        assertEquals(Fix.LowerCount(30, 20), WeeklyReview.fixFor(tracker, pushUps.id))
        assertEquals(Fix.FewerDays(5), WeeklyReview.fixFor(tracker, tasbih.id))
        assertEquals(Fix.FewerTimes(3, 2), WeeklyReview.fixFor(tracker, gym.id))
    }

    @Test
    fun `a fix applied changes the habit, and nothing else`() {
        val counted = Tracker(listOf(walk)).withHabit(walk, HabitSetup(HabitTask.Counter("Step", 30), rewardMinutes = 15))

        val fewer = Fix.FewerDays(5).applyTo(counted, walk.id)
        assertEquals(HabitSchedule.Kind.WEEKLY, fewer.schedule(walk.id)?.kind)
        assertEquals(5, fewer.schedule(walk.id)?.times)
        assertEquals(15, fewer.setup(walk.id)?.rewardMinutes)

        val lower = Fix.LowerCount(30, 20).applyTo(counted, walk.id)
        assertEquals(HabitTask.Counter("Step", 20), lower.setup(walk.id)?.task)
        assertTrue(Fix.FewerDays(5).applyTo(counted, "nobody") === counted)
    }
}
