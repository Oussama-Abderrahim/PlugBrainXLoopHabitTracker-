package app.plugbrain.android.habits

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StarterHabitsTest {
    @Test
    fun idsAreUnique() {
        val ids = StarterHabits.all.map { it.id }

        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun everyLevelFromZeroToTheTopHasHabits() {
        val levels = StarterHabits.all.map { it.level }.toSet()

        assertEquals((0..levels.max()).toSet(), levels)
        assertTrue(StarterHabits.all.groupBy { it.level }.values.all { it.size >= 2 }, "each level needs a choice")
    }
}
