package app.plugbrain.android.blocking

import org.junit.Assert.assertEquals
import org.junit.Test

private const val MINUTE = 60_000L
private const val TODAY = 20_000L
private const val DAY_START = 1_000 * MINUTE
private const val NOW = DAY_START + 600 * MINUTE
private const val VIDEO = "com.example.video"

class UsageLimitTest {
    private var askedFrom: Long? = null
    private var askedPackages: Set<String>? = null
    private var usedMinutes = 0L

    private val usageLimit =
        UsageLimit { packages, from, _ ->
            askedPackages = packages
            askedFrom = from
            usedMinutes
        }

    private val state = BlockingState(mapOf(VIDEO to AppLimit(30)), today = TODAY, dayStart = DAY_START)

    @Test
    fun `today's use of one app counts from the start of the day`() {
        usedMinutes = 12

        assertEquals(12L, usageLimit.usedMinutesToday(VIDEO, state, NOW))
        assertEquals(setOf(VIDEO), askedPackages)
        assertEquals(DAY_START, askedFrom)
    }

    @Test
    fun `the minutes left are the daily limit minus today's use`() {
        usedMinutes = 12

        assertEquals(18L, usageLimit.minutesLeft(VIDEO, state, NOW))
    }

    @Test
    fun `unlocks today add to the daily limit`() {
        usedMinutes = 35
        val unlocked = state.copy(unlocks = mapOf(VIDEO to Unlocks(TODAY, count = 1, allowedMinutes = 42)))

        assertEquals(7L, usageLimit.minutesLeft(VIDEO, unlocked, NOW))
    }

    @Test
    fun `an app closed all day has nothing left, whatever was unlocked`() {
        usedMinutes = 0
        val closed =
            state.copy(
                closedApps = setOf(VIDEO),
                unlocks = mapOf(VIDEO to Unlocks(TODAY, count = 1, allowedMinutes = 42)),
            )

        assertEquals(0L, usageLimit.minutesLeft(VIDEO, closed, NOW))
    }

    @Test
    fun `a free night lets the app run until it ends, and its hours don't count after`() {
        val night = DAY_START + 540 * MINUTE until DAY_START + 780 * MINUTE
        val free = state.copy(freeWindows = mapOf(VIDEO to night))
        // 50 minutes today, 40 of them in the night so far.
        val windowed =
            UsageLimit { _, from, _ -> if (from == night.first) 40L else 50L }

        assertEquals(10L, windowed.usedMinutesToday(VIDEO, free, NOW))
        // At 10 hours in, 3 hours of the night are left.
        assertEquals(180L, windowed.minutesLeft(VIDEO, free, NOW))
        // After it, back to the limit, less the use outside it.
        assertEquals(20L, windowed.minutesLeft(VIDEO, free, night.last + 1 + MINUTE))
    }

    @Test
    fun `an app without a limit never runs out`() {
        assertEquals(Long.MAX_VALUE, usageLimit.minutesLeft("com.example.other", state, NOW))
    }
}
