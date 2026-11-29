package app.plugbrain.android.blocking

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.test.assertFailsWith

private const val TODAY = 20_000L

class LimitRulesTest {
    private val limit = AppLimit(dailyLimitMinutes = 30, unlockMinutes = 10)

    @Test
    fun `without unlocks the daily limit is the allowance`() {
        assertEquals(30L, LimitRules.allowedMinutes(limit, null, TODAY))
        assertEquals(12L, LimitRules.minutesLeft(limit, null, TODAY, usedMinutes = 18))
    }

    @Test
    fun `each unlock of the day gives half the minutes of the one before, down to one`() {
        var unlocks: Unlocks? = null
        val grants =
            List(6) {
                val grant = LimitRules.nextUnlockMinutes(limit, unlocks, TODAY)
                unlocks = LimitRules.unlock(limit, unlocks, TODAY, usedMinutes = 0)
                grant
            }

        assertEquals(listOf(10, 5, 2, 1, 1, 1), grants)
    }

    @Test
    fun `an unlock allows its minutes from today's use at the time`() {
        val first = LimitRules.unlock(limit, null, TODAY, usedMinutes = 31)

        assertEquals(Unlocks(TODAY, count = 1, allowedMinutes = 41), first)
        assertEquals(41L, LimitRules.allowedMinutes(limit, first, TODAY))

        val second = LimitRules.unlock(limit, first, TODAY, usedMinutes = 41)
        assertEquals(Unlocks(TODAY, count = 2, allowedMinutes = 46), second)
    }

    @Test
    fun `a new day starts over at the daily limit and the full unlock`() {
        val yesterday = Unlocks(TODAY - 1, count = 4, allowedMinutes = 60)

        assertEquals(30L, LimitRules.allowedMinutes(limit, yesterday, TODAY))
        assertEquals(10, LimitRules.nextUnlockMinutes(limit, yesterday, TODAY))
        assertEquals(Unlocks(TODAY, count = 1, allowedMinutes = 40), LimitRules.unlock(limit, yesterday, TODAY, usedMinutes = 30))
    }

    @Test
    fun `an unlock never lowers the allowance below the daily limit`() {
        // A habit done before the limit was reached, e.g. a gate from yesterday still on screen.
        val early = LimitRules.unlock(limit, null, TODAY, usedMinutes = 5)

        assertEquals(30L, LimitRules.allowedMinutes(limit, early, TODAY))
    }

    @Test
    fun `limits need sensible values`() {
        assertFailsWith<IllegalArgumentException> { AppLimit(dailyLimitMinutes = -1, unlockMinutes = 5) }
        assertFailsWith<IllegalArgumentException> { AppLimit(dailyLimitMinutes = 30, unlockMinutes = 0) }
    }
}
