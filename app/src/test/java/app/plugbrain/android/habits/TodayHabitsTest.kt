package app.plugbrain.android.habits

import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import app.plugbrain.android.ui.today.presentation.todayHabits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

private const val TODAY = 20_000L
private const val GREEN = "#388E3C"
private const val ORANGE = "#F57C00"

class TodayHabitsTest {
    private val fajr = LoopHabit(name = "الفجر 🕌", type = LoopHabit.Type.YES_NO, position = 1, color = GREEN, category = "Prayers")
    private val duha = LoopHabit(name = "نافلة الضحى", type = LoopHabit.Type.YES_NO, position = 2, color = ORANGE)
    private val wird = LoopHabit(name = "📖 الورد الأول", type = LoopHabit.Type.YES_NO, position = 3, color = GREEN)
    private val dhuhr = LoopHabit(name = "الظهر 🕌", type = LoopHabit.Type.YES_NO, position = 4, color = GREEN, category = "Prayers")
    private val qiyam = LoopHabit(name = "قيام الليل", type = LoopHabit.Type.YES_NO, position = 5, color = ORANGE)
    private val water = LoopHabit(name = "Water", type = LoopHabit.Type.NUMERICAL, position = 6, color = ORANGE)

    @Test
    fun `habits are in rows by tag, or by color without one, in the order of the list`() {
        val today = todayHabits(Tracker(listOf(qiyam, wird, dhuhr, duha, fajr, water)), TODAY)

        assertEquals(listOf("Prayers", null, null), today.groups.map { it.tag })
        assertEquals(
            listOf(listOf(fajr.id, dhuhr.id), listOf(duha.id, qiyam.id), listOf(wird.id)),
            today.groups.map { group -> group.tiles.map { it.id } },
        )
    }

    @Test
    fun `the day's stats count the habits done and what they earned`() {
        val tracker =
            Tracker(listOf(fajr, duha, wird))
                .withHabit(duha, HabitSetup(HabitTask.Confirm("Duha"), rewardMinutes = 15))
                .withValue(fajr.id, TODAY, Checkmark.YES_MANUAL)
                .withValue(duha.id, TODAY, Checkmark.YES_MANUAL)
                .withValue(wird.id, TODAY, Checkmark.NO)

        val today = todayHabits(tracker, TODAY)

        assertEquals(2, today.doneCount)
        assertEquals(3, today.totalCount)
        assertEquals(Habit.DEFAULT_REWARD_MINUTES + 15, today.earnedMinutes)
        assertTrue(today.strength > 0f)
        assertTrue(today.groups.flatMap { it.tiles }.first { it.id == fajr.id }.isDone)
    }

    @Test
    fun `only the musts due today count, and bonus habits done are counted apart`() {
        val weekly = wird.copy(frequencyNumerator = 1, frequencyDenominator = 7)
        val tracker =
            Tracker(listOf(fajr, duha, weekly, qiyam))
                .withHabit(duha, HabitSetup(HabitTask.Confirm("Duha"), isBonus = true))
                .withHabit(qiyam, HabitSetup(HabitTask.Confirm("Qiyam"), weekdays = setOf(DayOfWeek.SATURDAY)))
                .withValue(duha.id, TODAY, Checkmark.YES_MANUAL)
                .withValue(weekly.id, TODAY - 1, Checkmark.YES_MANUAL)

        // 20000 is a Friday: Qiyam is on Saturdays, and the week from Monday 19996 has its Wird.
        val today = todayHabits(tracker, TODAY)
        val tiles = today.groups.flatMap { it.tiles }.associateBy { it.id }

        assertEquals(0, today.doneCount)
        assertEquals(1, today.totalCount)
        assertEquals(1, today.bonusDone)
        assertEquals(DueState.MET, tiles.getValue(weekly.id).due)
        assertEquals(DueState.OFF, tiles.getValue(qiyam.id).due)
        assertTrue(tiles.getValue(qiyam.id).isResting)
        assertEquals(Habit.DEFAULT_REWARD_MINUTES, today.earnedMinutes)
    }

    @Test
    fun `a habit not due today counts once it's done anyway`() {
        val tracker =
            Tracker(listOf(fajr))
                .withHabit(fajr, HabitSetup(HabitTask.Confirm("Fajr"), weekdays = setOf(DayOfWeek.SATURDAY)))
                .withValue(fajr.id, TODAY, Checkmark.YES_MANUAL)

        val today = todayHabits(tracker, TODAY)

        assertEquals(1, today.doneCount)
        assertEquals(1, today.totalCount)
    }

    @Test
    fun `habits falling behind need you, and the brain counts every habit done`() {
        val tracker =
            Tracker(listOf(fajr, wird))
                .let {
                        start ->
                    (TODAY - 30 until TODAY).fold(start) { checks, day -> checks.withValue(fajr.id, day, Checkmark.YES_MANUAL) }
                }
                .withValue(wird.id, TODAY - 30, Checkmark.YES_MANUAL)

        val today = todayHabits(tracker, TODAY)
        val tiles = today.groups.flatMap { it.tiles }.associateBy { it.id }

        assertEquals(listOf(wird.id), today.needsYou.map { it.id })
        assertEquals(HabitHealth.BEHIND, tiles.getValue(wird.id).health)
        assertEquals(30, tiles.getValue(fajr.id).streak)
        // Both done on the first day, a perfect one.
        assertEquals(31L * BrainGame.xpOf(HabitSetup(HabitTask.Confirm("Fajr"))) + BrainGame.PERFECT_DAY_XP, today.brain?.xp)
    }

    @Test
    fun `a bonus falling behind needs you too, after the musts as far behind`() {
        // The bonus comes first in the list, but a must as far behind goes before it.
        val tracker =
            Tracker(listOf(wird, fajr))
                .withHabit(wird, HabitSetup(HabitTask.Confirm("Wird"), isBonus = true))
                .withValue(wird.id, TODAY - 30, Checkmark.YES_MANUAL)
                .withValue(fajr.id, TODAY - 30, Checkmark.YES_MANUAL)

        val today = todayHabits(tracker, TODAY)

        assertEquals(listOf(fajr.id, wird.id), today.needsYou.map { it.id })
        assertTrue(today.needsYou.last().isBonus)
    }

    @Test
    fun `no habits, no rows`() {
        val today = todayHabits(Tracker(), TODAY)

        assertEquals(emptyList<Any>(), today.groups)
        assertEquals(0f, today.strength)
        assertNull(today.groups.firstOrNull())
    }
}
