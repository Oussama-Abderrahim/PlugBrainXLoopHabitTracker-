package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import app.plugbrain.android.ui.today.presentation.todayHabits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `no habits, no rows`() {
        val today = todayHabits(Tracker(), TODAY)

        assertEquals(emptyList<Any>(), today.groups)
        assertEquals(0f, today.strength)
        assertNull(today.groups.firstOrNull())
    }
}
