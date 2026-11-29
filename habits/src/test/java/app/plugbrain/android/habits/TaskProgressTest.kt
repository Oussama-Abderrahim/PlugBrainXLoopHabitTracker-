package app.plugbrain.android.habits

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskProgressTest {
    @Test
    fun stepsCountUpToTheTargetAndStop() {
        var progress = TaskProgress(count = 0, target = 3)
        repeat(5) { progress = progress.step(now = it * 1_000L) }

        assertEquals(3, progress.count)
        assertTrue(progress.isComplete)
        assertEquals(1f, progress.fraction)
    }

    @Test
    fun stepsTooCloseTogetherDontCount() {
        val first = TaskProgress(count = 0, target = 100).step(now = 1_000, minMillisBetween = 400)

        assertEquals(1, first.step(now = 1_399, minMillisBetween = 400).count)
        assertEquals(2, first.step(now = 1_400, minMillisBetween = 400).count)
    }

    @Test
    fun aClockThatWentBackDoesntBlockTheNextStep() {
        val progress = TaskProgress(count = 1, target = 100, lastStepAt = 5_000)

        assertEquals(2, progress.step(now = 1_000, minMillisBetween = 400).count)
    }

    @Test
    fun fractionIsTheShareDone() {
        val progress = TaskProgress(count = 25, target = 100)

        assertEquals(0.25f, progress.fraction)
        assertFalse(progress.isComplete)
    }
}
