package app.plugbrain.android.blocking

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.test.assertFailsWith

private const val TODAY = 20_000L

class LimitRulesTest {
    private val limit = AppLimit(dailyLimitMinutes = 30)

    @Test
    fun `without unlocks the daily limit is the allowance`() {
        assertEquals(30L, LimitRules.allowedMinutes(limit, null, TODAY))
        assertEquals(12L, LimitRules.minutesLeft(limit, null, TODAY, usedMinutes = 18))
    }

    @Test
    fun `minutes given at the gate count from today's use at the time`() {
        val first = LimitRules.allocate(limit, null, TODAY, usedMinutes = 31, minutes = 10)

        assertEquals(Unlocks(TODAY, count = 1, allowedMinutes = 41), first)
        assertEquals(41L, LimitRules.allowedMinutes(limit, first, TODAY))

        val second = LimitRules.allocate(limit, first, TODAY, usedMinutes = 41, minutes = 15)
        assertEquals(Unlocks(TODAY, count = 2, allowedMinutes = 56), second)
    }

    @Test
    fun `minutes given before the allowance ran out come on top of what's left`() {
        val unlocked = LimitRules.allocate(limit, null, TODAY, usedMinutes = 20, minutes = 10)

        assertEquals(40L, LimitRules.allowedMinutes(limit, unlocked, TODAY))
    }

    @Test
    fun `a new day starts over at the daily limit`() {
        val yesterday = Unlocks(TODAY - 1, count = 4, allowedMinutes = 60)

        assertEquals(30L, LimitRules.allowedMinutes(limit, yesterday, TODAY))
        assertEquals(Unlocks(TODAY, count = 1, allowedMinutes = 40), LimitRules.allocate(limit, yesterday, TODAY, 30, 10))
    }

    @Test
    fun `a limit can't be negative`() {
        assertFailsWith<IllegalArgumentException> { AppLimit(dailyLimitMinutes = -1) }
    }
}
