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
    fun `use past the allowance is overdue, a minute past is the gate's delay`() {
        val unlocked = Unlocks(TODAY, count = 1, allowedMinutes = 40)

        assertEquals(18L, LimitRules.overdueMinutes(limit, null, TODAY, usedMinutes = 48))
        assertEquals(5L, LimitRules.overdueMinutes(limit, unlocked, TODAY, usedMinutes = 45))
        assertEquals(0L, LimitRules.overdueMinutes(limit, null, TODAY, usedMinutes = 31))
        assertEquals(0L, LimitRules.overdueMinutes(limit, null, TODAY, usedMinutes = 12))
    }

    @Test
    fun `overdue minutes paid aren't overdue again, and minutes given count from there`() {
        val paid = LimitRules.overduePaid(limit, null, TODAY, usedMinutes = 48)

        assertEquals(Unlocks(TODAY, count = 0, allowedMinutes = 48), paid)
        assertEquals(0L, LimitRules.overdueMinutes(limit, paid, TODAY, usedMinutes = 48))
        assertEquals(2L, LimitRules.overdueMinutes(limit, paid, TODAY, usedMinutes = 50))
        assertEquals(58L, LimitRules.allocate(limit, paid, TODAY, usedMinutes = 48, minutes = 10).allowedMinutes)
    }

    @Test
    fun `paying an overdue keeps today's unlocks, and starts over on a new day`() {
        val unlocked = Unlocks(TODAY, count = 2, allowedMinutes = 50)

        assertEquals(Unlocks(TODAY, count = 2, allowedMinutes = 57), LimitRules.overduePaid(limit, unlocked, TODAY, 57))
        assertEquals(Unlocks(TODAY + 1, count = 0, allowedMinutes = 35), LimitRules.overduePaid(limit, unlocked, TODAY + 1, 35))
    }

    @Test
    fun `apps keep their limits while a fight is on, and have none between fights`() {
        val limits = mapOf("video" to DayLocked(AppLimit(30), next = AppLimit(20), nextFromDay = TODAY + 1))

        assertEquals(mapOf("video" to AppLimit(30)), LimitRules.todaysLimits(limits, TODAY, fightEnd = TODAY))
        assertEquals(mapOf("video" to AppLimit(20)), LimitRules.todaysLimits(limits, TODAY + 1, fightEnd = TODAY + 3))
        assertEquals(mapOf("video" to AppLimit(0)), LimitRules.todaysLimits(limits, TODAY + 1, fightEnd = TODAY))
        assertEquals(mapOf("video" to AppLimit(0)), LimitRules.todaysLimits(limits, TODAY, fightEnd = null))
    }

    @Test
    fun `a buff or a curse changes every limit while a fight is on, never below zero, and a closed app has none`() {
        val limits = mapOf("video" to DayLocked(AppLimit(30)), "chat" to DayLocked(AppLimit(3)))

        assertEquals(
            mapOf("video" to AppLimit(35), "chat" to AppLimit(8)),
            LimitRules.todaysLimits(limits, TODAY, fightEnd = TODAY, extraMinutes = 5),
        )
        assertEquals(
            mapOf("video" to AppLimit(25), "chat" to AppLimit(0)),
            LimitRules.todaysLimits(limits, TODAY, fightEnd = TODAY, extraMinutes = -5),
        )
        assertEquals(
            mapOf("video" to AppLimit(0), "chat" to AppLimit(3)),
            LimitRules.todaysLimits(limits, TODAY, fightEnd = TODAY, closed = setOf("video")),
        )
        assertEquals(
            mapOf("video" to AppLimit(0), "chat" to AppLimit(0)),
            LimitRules.todaysLimits(limits, TODAY, fightEnd = null, extraMinutes = 10),
        )
    }

    @Test
    fun `a limit can't be negative`() {
        assertFailsWith<IllegalArgumentException> { AppLimit(dailyLimitMinutes = -1) }
    }
}
