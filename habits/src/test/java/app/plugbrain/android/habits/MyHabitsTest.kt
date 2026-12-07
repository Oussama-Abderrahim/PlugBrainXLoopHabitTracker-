package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The habits the gate asks for behave as planned through a day. */
class MyHabitsTest {
    private val picker = HabitPicker(Random(seed = 7))
    private val noon = LocalTime.NOON

    private fun pickedIds(doneToday: Map<String, Int> = emptyMap()): Set<String?> =
        (1..100).map { picker.pick(MyHabits.all, doneToday, noon)?.habit?.id }.toSet()

    @Test
    fun idsMatchTheLoopNames() {
        assertEquals(
            listOf("loop:📿 سبحان الله وبحمده", "loop:📿 الصلاة على النبي", "loop:📿 أستغفر الله العظيم", "loop:📿 وحده لا شريك له"),
            MyHabits.all.map { it.id },
        )
    }

    @Test
    fun theyAreAllTasbihCountersOfAHundred() {
        assertTrue(MyHabits.all.all { it.task is HabitTask.Counter && it.task.target == 100 })
    }

    @Test
    fun allFourComeUpUntilTheyAreDone() {
        assertEquals(MyHabits.all.map { it.id }.toSet<String?>(), pickedIds())
    }

    @Test
    fun onceTheShortOnesAreTickedOnlyTheLongOnesCome() {
        val done = mapOf(MyHabits.SubhanallahWabihamdih.id to 100, MyHabits.SalatAlaNnabi.id to 100)

        assertEquals(setOf<String?>(MyHabits.Istighfar.id, MyHabits.Tahlil.id), pickedIds(doneToday = done))
    }

    @Test
    fun theLongerAdhkarEarnMoreTime() {
        assertTrue(MyHabits.Istighfar.rewardMinutes > MyHabits.SubhanallahWabihamdih.rewardMinutes)
    }

    @Test
    fun aNewInstallStartsWithTheFourReadyForTheGate() {
        assertEquals(MyHabits.all, MyHabits.starter.toHabits())
    }
}
