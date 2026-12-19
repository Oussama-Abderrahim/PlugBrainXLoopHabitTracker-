package app.plugbrain.android.habits

import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.Fight
import app.plugbrain.android.habits.boss.FightOutcome
import app.plugbrain.android.habits.boss.FightState
import app.plugbrain.android.habits.boss.Ladder
import app.plugbrain.android.habits.game.Brain
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.today.presentation.HabitTile
import app.plugbrain.android.ui.today.presentation.TodayHabits
import app.plugbrain.android.widgets.HabitChoice
import app.plugbrain.android.widgets.HealthWidgetState
import app.plugbrain.android.widgets.WidgetBoss
import app.plugbrain.android.widgets.habitChoices
import app.plugbrain.android.widgets.habitWidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val TODAY = 20_000L

class HabitWidgetStateTest {
    private val istighfar = LoopHabit(name = "📿 أستغفر الله العظيم", type = LoopHabit.Type.YES_NO, position = 1, color = "#00897B")
    private val dhuhr = LoopHabit(name = "الظهر", type = LoopHabit.Type.YES_NO, position = 0)
    private val pages = LoopHabit(name = "Pages", type = LoopHabit.Type.NUMERICAL, position = 2)
    private val old = LoopHabit(name = "Old", type = LoopHabit.Type.YES_NO, position = 3, isArchived = true)

    @Test
    fun `a widget shows its habit's color, score and today's tick`() {
        val tracker = Tracker(listOf(istighfar)).withValue(istighfar.id, TODAY, Checkmark.YES_MANUAL)

        val state = habitWidgetState(tracker, istighfar.id, TODAY)

        assertEquals(istighfar.name, state?.name)
        assertEquals("#00897B", state?.color)
        assertTrue(state?.isDone == true)
        assertTrue((state?.score ?: 0f) > 0f)
        assertFalse(habitWidgetState(tracker, istighfar.id, TODAY + 1)?.isDone == true)
    }

    @Test
    fun `a widget shows its habit's health`() {
        // Done for two months, then not for a week.
        val tracker =
            (TODAY - 60..TODAY - 8).fold(
                Tracker(listOf(istighfar)),
            ) { checks, day -> checks.withValue(istighfar.id, day, Checkmark.YES_MANUAL) }

        assertEquals(HabitHealth.BEHIND, habitWidgetState(tracker, istighfar.id, TODAY)?.health)
        assertEquals(HabitHealth.STEADY, habitWidgetState(Tracker(listOf(dhuhr)), dhuhr.id, TODAY)?.health)
    }

    @Test
    fun `the health widget counts today's musts and bonuses, names three that need you, and the level`() {
        val needs =
            (1..5).map {
                HabitTile("loop:$it", " Habit $it ", "#00897B", 0.3f, isDone = false, rewardMinutes = 0, health = HabitHealth.SLIPPING)
            }
        val today =
            TodayHabits(
                emptyList(),
                doneCount = 7,
                totalCount = 16,
                earnedMinutes = 0,
                strength = 0.5f,
                needsYou = needs,
                brain = Brain(xp = 600, perfectDays = 0),
                bonusDone = 2,
            )

        val fight = Fight("walter", Difficulty.CHAMPION, start = 0, days = 7, health = 10_000, prize = 210)
        val fighting = BossStatus.Fighting(FightState(fight, emptyList(), 4_960, null, FightOutcome.ONGOING, 0), Ladder(), 0)

        val state = HealthWidgetState.of(today, fighting)

        assertEquals(7f / 16, state.progress)
        assertEquals(listOf(" Habit 1 ", " Habit 2 ", " Habit 3 "), state.needsYou.map { it.name })
        // 49.6% left, rounded up: a boss standing never shows 0%.
        assertEquals(WidgetBoss("Walter", 50), state.boss)
        assertEquals(2, state.bonusDone)
        assertTrue(HealthWidgetState.of(today, BossStatus.Between(null, Ladder(), 0)).needsBoss)
        assertNull(HealthWidgetState.of(today).boss)
        assertEquals(0f, HealthWidgetState.of(today.copy(doneCount = 0, totalCount = 0)).progress)
    }

    @Test
    fun `a habit gone from the tracker, or archived, leaves the widget to pick another`() {
        val tracker = Tracker(listOf(dhuhr, old))

        assertNull(habitWidgetState(tracker, istighfar.id, TODAY))
        assertNull(habitWidgetState(tracker, old.id, TODAY))
    }

    @Test
    fun `widgets offer the yes or no habits in Loop's order, with the gate's rewards`() {
        val gate = listOf(Habit(istighfar.id, istighfar.name, HabitTask.Counter("أستغفر الله", 100), rewardMinutes = 15))

        val choices = habitChoices(Tracker(listOf(pages, istighfar, old, dhuhr)), gate)

        assertEquals(listOf(HabitChoice(dhuhr.id, dhuhr.name, null), HabitChoice(istighfar.id, istighfar.name, 15)), choices)
    }
}
