package app.plugbrain.android.habits.game

import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class HabitHealthTest {
    private val wird = yesNo("Wird")

    private fun health(
        tracker: Tracker,
        habit: LoopHabit = wird,
    ) = HabitHealth.of(tracker, HabitHistory(tracker, habit.id), TODAY)

    @Test
    fun `done every day for months, it thrives`() {
        assertEquals(HabitHealth.THRIVING, health(Tracker(listOf(wird)).done(wird, TODAY - 120 until TODAY)))
    }

    @Test
    fun `two of the last three days missed, it slips`() {
        val tracker =
            Tracker(
                listOf(wird),
            ).done(wird, TODAY - 120 until TODAY - 3).marked(wird, TODAY - 3, Checkmark.NO).done(wird, listOf(TODAY - 2))

        assertEquals(HabitHealth.SLIPPING, health(tracker))
    }

    @Test
    fun `a week without it, it falls behind`() {
        val tracker = Tracker(listOf(wird)).done(wird, TODAY - 60 until TODAY - 8)

        assertEquals(HabitHealth.BEHIND, health(tracker))
    }

    @Test
    fun `a habit not marked yet is steady`() {
        assertEquals(HabitHealth.STEADY, health(Tracker(listOf(wird))))
    }

    @Test
    fun `a weekly habit done once a week isn't behind between two times`() {
        val walk = yesNo("Long walk", times = 1, perDays = 7)
        val tracker = Tracker(listOf(walk)).done(walk, (1..10).map { TODAY - 2 - it * 7L })

        assertNotEquals(HabitHealth.BEHIND, health(tracker, walk))
    }
}
