package app.plugbrain.android.blocking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TODAY = 20_000L

class DayLockedTest {
    @Test
    fun `a change applies from tomorrow, today keeps its value`() {
        val limit = DayLocked(30).changedTo(60, TODAY)

        assertEquals(30, limit.on(TODAY))
        assertEquals(60, limit.pending(TODAY))
        assertEquals(60, limit.on(TODAY + 1))
        assertNull(limit.pending(TODAY + 1))
    }

    @Test
    fun `changing it again the same day replaces tomorrow's value, never today's`() {
        val limit = DayLocked(30).changedTo(60, TODAY).changedTo(0, TODAY).changedTo(120, TODAY)

        assertEquals(30, limit.on(TODAY))
        assertEquals(120, limit.on(TODAY + 1))
    }

    @Test
    fun `changing it back to today's value cancels the change`() {
        val limit = DayLocked(30).changedTo(60, TODAY).changedTo(30, TODAY)

        assertEquals(DayLocked(30), limit)
        assertNull(limit.pending(TODAY))
    }

    @Test
    fun `a change made days later starts from the value then in effect`() {
        val limit = DayLocked(30).changedTo(60, TODAY).changedTo(15, TODAY + 3)

        assertEquals(60, limit.on(TODAY + 3))
        assertEquals(15, limit.on(TODAY + 4))
    }
}
