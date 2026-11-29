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
            level = 2,
            task = HabitTask.Counter(text = "أستغفر الله", target = 100),
        )

    @Test
    fun theChallengeShowsTheHabitAtItsLevel() {
        val challenge = HabitChallenge(istighfar)

        assertEquals(2, challenge.difficultyLevel)
        assertEquals("استغفار", challenge.string())
    }

    @Test
    fun anUnfinishedRoundResumesWhereItWasLeft() {
        assertEquals(60, HabitChallenge(istighfar, doneToday = 60).startProgress().count)
    }

    @Test
    fun aFinishedRoundStartsOver() {
        assertEquals(0, HabitChallenge(istighfar, doneToday = 100).startProgress().count)
        assertEquals(60, HabitChallenge(istighfar, doneToday = 160).startProgress().count)
    }

    @Test
    fun todaysTotalKeepsTheFinishedRounds() {
        val challenge = HabitChallenge(istighfar, doneToday = 160)
        val progress = challenge.startProgress().copy(count = 75)

        assertEquals(175, challenge.doneTodayWith(progress))
    }

    @Test
    fun todaysTotalStartsFromTheSavedProgress() {
        val challenge = HabitChallenge(istighfar, doneToday = 40)

        assertEquals(41, challenge.doneTodayWith(challenge.startProgress().step(now = 0)))
    }

    @Test
    fun aCounterNeedsATarget() {
        assertFailsWith<IllegalArgumentException> { HabitTask.Counter(text = "x", target = 0) }
    }

    @Test
    fun confirmationsAreOneStepAndNotRepeated() {
        val dhuhr = Habit(id = "dhuhr", name = "الظهر", level = 1, task = HabitTask.Confirm(text = "الظهر"))

        assertTrue(dhuhr.isAskable(doneToday = 0))
        assertFalse(dhuhr.isAskable(doneToday = 1))
    }

    @Test
    fun countersStayAskableOnceDone() {
        assertTrue(istighfar.isAskable(doneToday = 100))
        assertFalse(istighfar.isPending(doneToday = 100))
    }
}
