package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimeWindowTest {
    @Test
    fun aDaytimeSlotHoldsItsStartButNotItsEnd() {
        val duha = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30))

        assertTrue(LocalTime.of(9, 0) in duha)
        assertTrue(LocalTime.of(11, 29) in duha)
        assertFalse(LocalTime.of(11, 30) in duha)
        assertFalse(LocalTime.of(8, 59) in duha)
    }

    @Test
    fun aSlotCanCrossMidnight() {
        val qiyam = TimeWindow(LocalTime.of(23, 0), LocalTime.of(5, 0))

        assertTrue(LocalTime.of(23, 30) in qiyam)
        assertTrue(LocalTime.of(2, 0) in qiyam)
        assertFalse(LocalTime.of(12, 0) in qiyam)
    }

    @Test
    fun aSlotNeedsTwoDifferentTimes() {
        assertFailsWith<IllegalArgumentException> { TimeWindow(LocalTime.NOON, LocalTime.NOON) }
    }
}
