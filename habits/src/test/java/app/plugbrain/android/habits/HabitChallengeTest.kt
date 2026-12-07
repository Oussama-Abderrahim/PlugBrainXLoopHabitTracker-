package app.plugbrain.android.habits

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HabitChallengeTest {
    private val istighfar =
        Habit(
            id = "istighfar",
            name = "استغفار",
            task = HabitTask.Counter(text = "أستغفر الله", target = 100),
        )

    @Test
    fun anUnfinishedCounterResumesWhereItWasLeft() {
        assertEquals(60, HabitChallenge(istighfar, doneToday = 60).startProgress().count)
    }

    @Test
    fun aCounterStartsAtZeroWhenNotStarted() {
        assertEquals(0, HabitChallenge(istighfar).startProgress().count)
        assertEquals(100, HabitChallenge(istighfar).startProgress().target)
    }

    @Test
    fun aCounterNeedsATarget() {
        assertFailsWith<IllegalArgumentException> { HabitTask.Counter(text = "x", target = 0) }
    }

    @Test
    fun aHabitIsPendingUntilItsTargetIsReached() {
        val dhuhr = Habit(id = "dhuhr", name = "الظهر", task = HabitTask.Confirm(text = "الظهر"))

        assertTrue(dhuhr.isPending(doneToday = 0))
        assertFalse(dhuhr.isPending(doneToday = 1))
        assertTrue(istighfar.isPending(doneToday = 99))
        assertFalse(istighfar.isPending(doneToday = 100))
    }
}
