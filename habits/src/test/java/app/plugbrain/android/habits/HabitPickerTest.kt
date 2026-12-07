package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val NOON = LocalTime.NOON
private val DUHA = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30))

/** Which habit unlocks the apps: one not done today, an open time slot's first, at random. */
class HabitPickerTest {
    private val picker = HabitPicker(Random(seed = 42))

    private fun counter(
        id: String,
        target: Int = 100,
    ) = Habit(id = id, name = id, task = HabitTask.Counter(text = id, target = target))

    private fun confirm(
        id: String,
        window: TimeWindow? = null,
    ) = Habit(id = id, name = id, task = HabitTask.Confirm(text = id), window = window)

    private fun HabitPicker.pickedIds(
        habits: List<Habit>,
        doneToday: Map<String, Int> = emptyMap(),
        time: LocalTime = NOON,
        times: Int = 200,
    ): Set<String?> = (1..times).map { pick(habits, doneToday, time)?.habit?.id }.toSet()

    @Test
    fun anyHabitNotDoneTodayComesUp() {
        val habits = listOf(counter("a"), counter("b"), confirm("c"))

        assertEquals(setOf<String?>("a", "b", "c"), picker.pickedIds(habits))
    }

    @Test
    fun aHabitDoneTodayDoesNotComeBack() {
        val habits = listOf(counter("tasbih"), counter("istighfar"))

        assertEquals(setOf<String?>("istighfar"), picker.pickedIds(habits, doneToday = mapOf("tasbih" to 100)))
    }

    @Test
    fun aHalfwayCounterStillComesUp() {
        val habits = listOf(counter("halfway"), counter("done"))

        assertEquals(setOf<String?>("halfway"), picker.pickedIds(habits, mapOf("halfway" to 60, "done" to 100)))
    }

    @Test
    fun noHabitLeftGivesNull() {
        assertNull(picker.pick(emptyList(), doneToday = emptyMap(), time = NOON))
        assertNull(picker.pick(listOf(confirm("dhuhr")), doneToday = mapOf("dhuhr" to 1), time = NOON))
        assertNull(picker.pick(listOf(counter("tasbih")), doneToday = mapOf("tasbih" to 100), time = NOON))
    }

    @Test
    fun theLastHabitIsNotAskedTwiceInARowWhenThereIsAnother() {
        val habits = listOf(counter("a"), counter("b"))

        repeat(50) {
            assertEquals("b", picker.pick(habits, doneToday = emptyMap(), time = NOON, lastHabitId = "a")?.habit?.id)
        }
    }

    @Test
    fun theLastHabitIsAskedAgainWhenItIsTheOnlyOne() {
        assertEquals("a", picker.pick(listOf(counter("a")), doneToday = emptyMap(), time = NOON, lastHabitId = "a")?.habit?.id)
    }

    @Test
    fun thePickedChallengeKnowsTodaysProgress() {
        val challenge = picker.pick(listOf(counter("a")), doneToday = mapOf("a" to 60), time = NOON)

        assertEquals(60, challenge?.doneToday)
        assertEquals(60, challenge?.startProgress()?.count)
    }

    @Test
    fun aHabitDueInItsOpenSlotComesFirst() {
        val habits = listOf(counter("tasbih"), confirm("duha", window = DUHA))

        assertEquals(setOf<String?>("duha"), picker.pickedIds(habits, time = LocalTime.of(10, 0)))
    }

    @Test
    fun aHabitIsNotAskedOutsideItsSlot() {
        val habits = listOf(counter("tasbih"), confirm("duha", window = DUHA))

        assertEquals(setOf<String?>("tasbih"), picker.pickedIds(habits, time = LocalTime.of(14, 0)))
        assertNull(picker.pick(listOf(confirm("duha", window = DUHA)), emptyMap(), time = LocalTime.of(14, 0)))
    }

    @Test
    fun aHabitDoneInItsSlotLeavesTheRest() {
        val habits = listOf(counter("tasbih"), confirm("duha", window = DUHA))

        assertEquals(setOf<String?>("tasbih"), picker.pickedIds(habits, doneToday = mapOf("duha" to 1), time = LocalTime.of(10, 0)))
    }

    @Test
    fun twoOpenSlotsAlternate() {
        val habits = listOf(confirm("duha", window = DUHA), confirm("morning-wird", window = DUHA))

        repeat(20) {
            assertEquals("morning-wird", picker.pick(habits, emptyMap(), time = LocalTime.of(10, 0), lastHabitId = "duha")?.habit?.id)
        }
    }

    @Test
    fun withSlotHabitsFirstOffAnOpenSlotComesUpWithTheOthers() {
        val habits = listOf(counter("tasbih"), confirm("duha", window = DUHA))
        val relaxed = HabitPicker(Random(seed = 42), slotHabitsFirst = false)

        assertEquals(setOf<String?>("tasbih", "duha"), relaxed.pickedIds(habits, time = LocalTime.of(10, 0)))
    }

    @Test
    fun anotherHabitGoesRoundTheListToTheNextOneNotDoneToday() {
        val habits = listOf(counter("a"), counter("b"), counter("c"), counter("d"))
        val done = mapOf("c" to 100)

        assertEquals("b", picker.alternative(habits, "a", done, NOON)?.habit?.id)
        assertEquals("d", picker.alternative(habits, "b", done, NOON)?.habit?.id)
        assertEquals("a", picker.alternative(habits, "d", done, NOON)?.habit?.id)
    }

    @Test
    fun anotherHabitResumesItsProgressOfTheDay() {
        val habits = listOf(counter("a"), counter("b"))

        assertEquals(40, picker.alternative(habits, "a", mapOf("b" to 40), NOON)?.startProgress()?.count)
    }

    @Test
    fun anotherHabitNeverOffersOneDoneToday() {
        val habits = listOf(counter("a"), counter("b"), confirm("dhuhr"))
        val othersDone = mapOf("b" to 100, "dhuhr" to 1)

        assertNull(picker.alternative(habits, "a", othersDone, NOON))
        assertNull(picker.alternative(listOf(counter("a")), "a", emptyMap(), NOON))
    }
}
