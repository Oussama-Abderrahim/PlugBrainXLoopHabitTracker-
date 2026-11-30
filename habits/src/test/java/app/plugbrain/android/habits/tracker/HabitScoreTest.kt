package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.loop.LoopHabit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TODAY = 20_000L

class HabitScoreTest {
    private val daily = LoopHabit(name = "Daily", type = LoopHabit.Type.YES_NO)

    private fun score(
        entries: Map<Long, Int>,
        habit: LoopHabit = daily,
    ) = HabitScore.compute(habit, entries, TODAY)

    private fun daysDone(
        count: Int,
        endingOn: Long = TODAY,
    ) = (0 until count).associate { endingOn - it to Checkmark.YES_MANUAL }

    @Test
    fun `no check marks is a score of zero`() {
        assertEquals(0.0, score(emptyMap()))
    }

    @Test
    fun `each day done moves the score up by Loop's step`() {
        val twoDays = HabitScore.step(1.0, HabitScore.step(1.0, 0.0, 1.0), 1.0)

        assertEquals(twoDays, score(daysDone(2)), 1e-9)
    }

    @Test
    fun `a daily habit loses half its score in 13 missed days`() {
        val month = daysDone(30, endingOn = TODAY - 13)
        val done = HabitScore.compute(daily, month, TODAY - 13)

        assertEquals(done / 2, score(month), 1e-9)
    }

    @Test
    fun `a skipped day leaves the score as it was`() {
        val done = daysDone(5, endingOn = TODAY - 1)
        val yesterday = HabitScore.compute(daily, done, TODAY - 1)

        assertEquals(yesterday, score(done + (TODAY to Checkmark.SKIP)), 1e-9)
    }

    @Test
    fun `a year of every day nears a full score`() {
        assertTrue(score(daysDone(365)) > 0.99)
    }

    @Test
    fun `a weekly habit done once a week keeps a high score`() {
        val weekly = daily.copy(frequencyNumerator = 1, frequencyDenominator = 7)
        val onceAWeek = (0 until 52).associate { TODAY - it * 7L to Checkmark.YES_MANUAL }

        assertTrue(score(onceAWeek, weekly) > 0.9)
    }

    @Test
    fun `automatic yes days don't count, as in Loop`() {
        assertEquals(0.0, score(mapOf(TODAY to Checkmark.YES_AUTO)))
    }
}
