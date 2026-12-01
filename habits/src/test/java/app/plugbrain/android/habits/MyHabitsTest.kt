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

    private fun pickedIds(
        level: Int,
        doneToday: Map<String, Int> = emptyMap(),
    ): Set<String?> = (1..100).map { picker.pick(MyHabits.all, level, doneToday, noon)?.habit?.id }.toSet()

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
    fun theShortAdhkarComeFirstAndTheLongOnesWithHeavierUse() {
        assertEquals(setOf<String?>(MyHabits.SubhanallahWabihamdih.id, MyHabits.SalatAlaNnabi.id), pickedIds(level = 0))
        assertEquals(setOf<String?>(MyHabits.Istighfar.id, MyHabits.Tahlil.id), pickedIds(level = 1))
    }

    @Test
    fun onceTheShortOnesAreTickedTheLongOnesComeEvenAtLevelZero() {
        val done = mapOf(MyHabits.SubhanallahWabihamdih.id to 100, MyHabits.SalatAlaNnabi.id to 100)

        assertEquals(setOf<String?>(MyHabits.Istighfar.id, MyHabits.Tahlil.id), pickedIds(level = 0, doneToday = done))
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
