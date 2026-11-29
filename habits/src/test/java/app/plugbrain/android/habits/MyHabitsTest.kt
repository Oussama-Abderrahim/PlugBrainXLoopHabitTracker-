package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** The v1 habits behave as planned through a day. */
class MyHabitsTest {
    private val picker = HabitPicker(Random(seed = 7))

    private fun pickedIds(
        level: Int,
        time: LocalTime,
        doneToday: Map<String, Int> = emptyMap(),
    ): Set<String?> = (1..100).map { picker.pick(MyHabits.all, level, doneToday, time)?.habit?.id }.toSet()

    @Test
    fun idsMatchTheLoopNames() {
        assertEquals(
            listOf("loop:📿 سبحان الله وبحمده", "loop:📿 أستغفر الله العظيم", "loop:🛐 نافلة الضحى"),
            MyHabits.all.map { it.id },
        )
    }

    @Test
    fun duhaComesFirstDuringItsSlot() {
        assertEquals(setOf<String?>(MyHabits.NafilatAdduha.id), pickedIds(level = 1, time = LocalTime.of(10, 0)))
    }

    @Test
    fun outsideTheDuhaSlotTheLevelDecides() {
        val evening = LocalTime.of(20, 0)

        assertEquals(setOf<String?>(MyHabits.SubhanallahWabihamdih.id), pickedIds(level = 0, time = evening))
        assertEquals(setOf<String?>(MyHabits.Istighfar.id), pickedIds(level = 1, time = evening))
    }

    @Test
    fun onceDuhaIsPrayedTheSlotFallsBackToTheLevel() {
        val done = mapOf(MyHabits.NafilatAdduha.id to 1)

        assertEquals(setOf<String?>(MyHabits.Istighfar.id), pickedIds(level = 1, time = LocalTime.of(10, 0), doneToday = done))
    }
}
