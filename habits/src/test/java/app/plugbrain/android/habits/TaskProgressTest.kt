package app.plugbrain.android.habits

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TaskProgressTest {
    @Test
    fun stepsCountUpToTheTargetAndStop() {
        var progress = TaskProgress(count = 0, target = 3)
        repeat(5) { progress = progress.step() }

        assertEquals(3, progress.count)
        assertTrue(progress.isComplete)
        assertEquals(1f, progress.fraction)
    }

    @Test
    fun fractionIsTheShareDone() {
        val progress = TaskProgress(count = 25, target = 100)

        assertEquals(0.25f, progress.fraction)
        assertFalse(progress.isComplete)
    }
}
