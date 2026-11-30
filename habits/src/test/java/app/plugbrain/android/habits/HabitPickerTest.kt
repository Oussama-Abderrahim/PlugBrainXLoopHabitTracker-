package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val NOON = LocalTime.NOON
private val DUHA = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30))

/** Which habit unlocks the apps: an open time slot's, else the current level's, pending first, at random. */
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
        window: TimeWindow? = null,
    ) = Habit(id = id, name = id, level = level, task = HabitTask.Confirm(text = id), window = window)

    private fun HabitPicker.pickedIds(
        habits: List<Habit>,
        level: Int,
        doneToday: Map<String, Int> = emptyMap(),
        time: LocalTime = NOON,
        times: Int = 200,
    ): Set<String?> = (1..times).map { pick(habits, level, doneToday, time)?.habit?.id }.toSet()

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
        assertNull(picker.pick(emptyList(), level = 0, doneToday = emptyMap(), time = NOON))
        assertNull(picker.pick(listOf(confirm("dhuhr", 0)), level = 0, doneToday = mapOf("dhuhr" to 1), time = NOON))
    }

    @Test
    fun theLastHabitIsNotAskedTwiceInARowWhenThereIsAnother() {
        val habits = listOf(counter("a", 1), counter("b", 1))

        repeat(50) {
            assertEquals("b", picker.pick(habits, level = 1, doneToday = emptyMap(), time = NOON, lastHabitId = "a")?.habit?.id)
        }
    }

    @Test
    fun theLastHabitIsAskedAgainWhenItIsTheOnlyOne() {
        val habits = listOf(counter("a", 1))

        assertEquals("a", picker.pick(habits, level = 1, doneToday = emptyMap(), time = NOON, lastHabitId = "a")?.habit?.id)
    }

    @Test
    fun thePickedChallengeKnowsTodaysProgress() {
        val challenge = picker.pick(listOf(counter("a", 0)), level = 0, doneToday = mapOf("a" to 60), time = NOON)

        assertEquals(60, challenge?.doneToday)
        assertEquals(60, challenge?.startProgress()?.count)
    }

    @Test
    fun aHabitDueInItsOpenSlotComesBeforeTheLevel() {
        val habits = listOf(counter("tasbih", 2), confirm("duha", 0, window = DUHA))

        assertEquals(setOf<String?>("duha"), picker.pickedIds(habits, level = 2, time = LocalTime.of(10, 0)))
    }

    @Test
    fun aHabitIsNotAskedOutsideItsSlot() {
        val habits = listOf(counter("tasbih", 2), confirm("duha", 0, window = DUHA))

        assertEquals(setOf<String?>("tasbih"), picker.pickedIds(habits, level = 0, time = LocalTime.of(14, 0)))
        assertNull(picker.pick(listOf(confirm("duha", 0, window = DUHA)), 0, emptyMap(), time = LocalTime.of(14, 0)))
    }

    @Test
    fun aHabitDoneInItsSlotLeavesTheRestToTheLevel() {
        val habits = listOf(counter("tasbih", 2), confirm("duha", 0, window = DUHA))

        assertEquals(
            setOf<String?>("tasbih"),
            picker.pickedIds(habits, level = 2, doneToday = mapOf("duha" to 1), time = LocalTime.of(10, 0)),
        )
    }

    @Test
    fun twoOpenSlotsAlternate() {
        val habits = listOf(confirm("duha", 0, window = DUHA), confirm("morning-wird", 3, window = DUHA))

        repeat(20) {
            assertEquals(
                "morning-wird",
                picker.pick(habits, 0, emptyMap(), time = LocalTime.of(10, 0), lastHabitId = "duha")?.habit?.id,
            )
        }
    }

    @Test
    fun withSlotHabitsFirstOffAnOpenSlotOnlyJoinsItsLevel() {
        val habits = listOf(counter("tasbih", 2), confirm("duha", 0, window = DUHA))
        val relaxed = HabitPicker(Random(seed = 42), slotHabitsFirst = false)

        assertEquals(setOf<String?>("tasbih"), relaxed.pickedIds(habits, level = 2, time = LocalTime.of(10, 0)))
        assertEquals(setOf<String?>("duha"), relaxed.pickedIds(habits, level = 0, time = LocalTime.of(10, 0)))
    }

    @Test
    fun aHabitDoneTodayGivesWayToOneNotDoneAtAnotherLevel() {
        val habits = listOf(counter("tasbih", 1), counter("istighfar", 0))

        assertEquals(setOf<String?>("istighfar"), picker.pickedIds(habits, level = 1, doneToday = mapOf("tasbih" to 100)))
    }

    @Test
    fun anotherHabitGoesRoundTheListToTheNextOneNotDoneToday() {
        val habits = listOf(counter("a", 0), counter("b", 1), counter("c", 0), counter("d", 2))
        val done = mapOf("c" to 100)

        assertEquals("b", picker.alternative(habits, "a", done, NOON)?.habit?.id)
        assertEquals("d", picker.alternative(habits, "b", done, NOON)?.habit?.id)
        assertEquals("a", picker.alternative(habits, "d", done, NOON)?.habit?.id)
    }

    @Test
    fun anotherHabitResumesItsProgressOfTheDay() {
        val habits = listOf(counter("a", 0), counter("b", 0))

        assertEquals(40, picker.alternative(habits, "a", mapOf("b" to 40), NOON)?.startProgress()?.count)
    }

    @Test
    fun anotherHabitOffersADoneCounterOnlyWhenNothingElseIsLeft() {
        val habits = listOf(counter("a", 0), counter("b", 0), confirm("dhuhr", 0))
        val allDone = mapOf("a" to 100, "b" to 100, "dhuhr" to 1)

        assertEquals("b", picker.alternative(habits, "a", allDone, NOON)?.habit?.id)
        assertNull(picker.alternative(listOf(counter("a", 0)), "a", emptyMap(), NOON))
    }

    @Test
    fun maxLevelIsTheHighestHabitLevel() {
        assertEquals(5, maxLevel(listOf(counter("a", 2), counter("b", 5), counter("c", 0))))
        assertNull(maxLevel(emptyList()))
    }
}
