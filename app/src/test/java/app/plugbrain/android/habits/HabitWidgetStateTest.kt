package app.plugbrain.android.habits

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.widgets.HabitChoice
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
    fun `a habit gone from the tracker, or archived, leaves the widget to pick another`() {
        val tracker = Tracker(listOf(dhuhr, old))

        assertNull(habitWidgetState(tracker, istighfar.id, TODAY))
        assertNull(habitWidgetState(tracker, old.id, TODAY))
    }

    @Test
    fun `widgets offer the yes or no habits in Loop's order, with the gate's rewards`() {
        val gate = listOf(Habit(istighfar.id, istighfar.name, 1, HabitTask.Counter("أستغفر الله", 100), rewardMinutes = 15))

        val choices = habitChoices(Tracker(listOf(pages, istighfar, old, dhuhr)), gate)

        assertEquals(listOf(HabitChoice(dhuhr.id, dhuhr.name, null), HabitChoice(istighfar.id, istighfar.name, 15)), choices)
    }
}
