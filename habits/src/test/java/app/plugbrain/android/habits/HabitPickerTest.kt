package app.plugbrain.android.habits

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which habit unlocks the apps: the current level's, today's pending ones first, at random. */
class HabitPickerTest {
    private val picker = HabitPicker(Random(seed = 42))

    private fun counter(
        id: String,
        level: Int,
        target: Int = 100,
    ) = Habit(id = id, name = id, level = level, task = HabitTask.Counter(text = id, target = target))

    private fun confirm(
        id: String,
        level: Int,
    ) = Habit(id = id, name = id, level = level, task = HabitTask.Confirm(text = id))

    private fun HabitPicker.pickedIds(
        habits: List<Habit>,
        level: Int,
        doneToday: Map<String, Int> = emptyMap(),
        times: Int = 200,
    ): Set<String?> = (1..times).map { pick(habits, level, doneToday)?.habit?.id }.toSet()

    @Test
    fun picksOnlyHabitsOfTheCurrentLevel() {
        val habits = listOf(counter("a", 0), counter("b", 1), counter("c", 2))

        assertEquals(setOf<String?>("b"), picker.pickedIds(habits, level = 1))
    }

    @Test
    fun sameLevelHabitsComeUpAtRandom() {
        val habits = listOf(counter("a", 1), counter("b", 1), counter("c", 1), counter("other", 2))

        assertEquals(setOf<String?>("a", "b", "c"), picker.pickedIds(habits, level = 1))
    }

    @Test
    fun aLevelWithoutHabitsUsesTheClosestLevelBelow() {
        val habits = listOf(counter("a", 0), counter("b", 2), counter("c", 5))

        assertEquals(setOf<String?>("b"), picker.pickedIds(habits, level = 4))
        assertEquals(setOf<String?>("c"), picker.pickedIds(habits, level = 40))
    }

    @Test
    fun aLevelBelowAllHabitsUsesTheLowestLevel() {
        val habits = listOf(counter("a", 3), counter("b", 5))

        assertEquals(setOf<String?>("a"), picker.pickedIds(habits, level = 0))
    }

    @Test
    fun habitsNotDoneTodayComeFirst() {
        val habits = listOf(counter("done", 1), counter("halfway", 1), counter("fresh", 1))
        val doneToday = mapOf("done" to 100, "halfway" to 40)

        assertEquals(setOf<String?>("halfway", "fresh"), picker.pickedIds(habits, level = 1, doneToday))
    }

    @Test
    fun doneCountersComeBackForAnotherRoundWhenTheLevelHasNothingElse() {
        val habits = listOf(counter("a", 1), counter("b", 1))
        val doneToday = mapOf("a" to 100, "b" to 100)

        assertEquals(setOf<String?>("a", "b"), picker.pickedIds(habits, level = 1, doneToday))
    }

    @Test
    fun doneConfirmationsDontComeBackTheSameDay() {
        val habits = listOf(confirm("dhuhr", 1), confirm("asr", 1))

        assertEquals(setOf<String?>("asr"), picker.pickedIds(habits, level = 1, mapOf("dhuhr" to 1)))
    }

    @Test
    fun aLevelWithEverythingDoneForTheDayFallsBackToTheLevelBelow() {
        val habits = listOf(counter("tasbih", 0), confirm("dhuhr", 1))

        assertEquals(setOf<String?>("tasbih"), picker.pickedIds(habits, level = 1, mapOf("dhuhr" to 1)))
    }

    @Test
    fun noHabitLeftGivesNull() {
        assertNull(picker.pick(emptyList(), level = 0, doneToday = emptyMap()))
        assertNull(picker.pick(listOf(confirm("dhuhr", 0)), level = 0, doneToday = mapOf("dhuhr" to 1)))
    }

    @Test
    fun theLastHabitIsNotAskedTwiceInARowWhenThereIsAnother() {
        val habits = listOf(counter("a", 1), counter("b", 1))

        repeat(50) {
            assertEquals("b", picker.pick(habits, level = 1, doneToday = emptyMap(), lastHabitId = "a")?.habit?.id)
        }
    }

    @Test
    fun theLastHabitIsAskedAgainWhenItIsTheOnlyOne() {
        val habits = listOf(counter("a", 1))

        assertEquals("a", picker.pick(habits, level = 1, doneToday = emptyMap(), lastHabitId = "a")?.habit?.id)
    }

    @Test
    fun thePickedChallengeKnowsTodaysProgress() {
        val challenge = picker.pick(listOf(counter("a", 0)), level = 0, doneToday = mapOf("a" to 60))

        assertEquals(60, challenge?.doneToday)
        assertEquals(60, challenge?.startProgress()?.count)
    }

    @Test
    fun maxLevelIsTheHighestHabitLevel() {
        assertEquals(5, maxLevel(listOf(counter("a", 2), counter("b", 5), counter("c", 0))))
        assertNull(maxLevel(emptyList()))
    }
}
