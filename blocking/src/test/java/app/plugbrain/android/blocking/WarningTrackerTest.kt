package app.plugbrain.android.blocking

import app.plugbrain.android.blocking.Warning.MinutesLeft
import app.plugbrain.android.blocking.Warning.MinutesUsed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TODAY = 20_000L
private const val VIDEO = "com.example.video"

class WarningTrackerTest {
    private val tracker = WarningTracker()
    private val warnings = UsageWarnings(minutesLeft = listOf(5, 1), usedEveryMinutes = 20)

    private fun check(
        used: Long,
        allowed: Long = 30,
        fromUnlock: Boolean = false,
        today: Long = TODAY,
        with: UsageWarnings = warnings,
    ) = tracker.check(VIDEO, today, AppUsage(used, allowed), fromUnlock, with)

    @Test
    fun `each minutes left warning shows once, as it is crossed`() {
        val onlyLeft = UsageWarnings(minutesLeft = listOf(5, 1), usedEveryMinutes = 0)

        assertEquals(WarningCheck(null, nextInMinutes = 4), check(used = 21, with = onlyLeft))
        assertEquals(WarningCheck(MinutesLeft(VIDEO, 5), nextInMinutes = 4), check(used = 25, with = onlyLeft))
        assertEquals(WarningCheck(null, nextInMinutes = 3), check(used = 26, with = onlyLeft))
        assertEquals(WarningCheck(MinutesLeft(VIDEO, 1), nextInMinutes = null), check(used = 29, with = onlyLeft))
        assertNull(check(used = 29, with = onlyLeft).warning)
    }

    @Test
    fun `opening an app past a milestone says how much was used today`() {
        assertEquals(WarningCheck(MinutesUsed(VIDEO, 20), nextInMinutes = 4), check(used = 21))
    }

    @Test
    fun `opening an app with three minutes left says so once`() {
        assertEquals(MinutesLeft(VIDEO, 3), check(used = 27).warning)
        assertNull(check(used = 28).warning)
        assertEquals(MinutesLeft(VIDEO, 1), check(used = 29).warning)
    }

    @Test
    fun `milestones of use come every 20 minutes`() {
        val allowed = 120L

        assertNull(check(used = 19, allowed = allowed).warning)
        assertEquals(MinutesUsed(VIDEO, 20), check(used = 20, allowed = allowed).warning)
        assertNull(check(used = 21, allowed = allowed).warning)
        assertEquals(MinutesUsed(VIDEO, 40), check(used = 41, allowed = allowed).warning)
    }

    @Test
    fun `minutes left come before a milestone reached at the same time, which isn't repeated after`() {
        assertEquals(MinutesLeft(VIDEO, 5), check(used = 20, allowed = 25).warning)
        assertNull(check(used = 21, allowed = 25).warning)
    }

    @Test
    fun `nothing shows right after an unlock, not even a milestone`() {
        assertNull(check(used = 41, allowed = 43, fromUnlock = true).warning)
        assertEquals(MinutesLeft(VIDEO, 1), check(used = 42, allowed = 43, fromUnlock = true).warning)
    }

    @Test
    fun `an unlock's own minutes are not warned about right away`() {
        check(used = 29)

        assertNull(check(used = 30, allowed = 32, fromUnlock = true).warning)
        assertEquals(MinutesLeft(VIDEO, 1), check(used = 31, allowed = 32, fromUnlock = true).warning)
    }

    @Test
    fun `a bigger unlock counts down again from five minutes`() {
        check(used = 29)
        check(used = 30, allowed = 40, fromUnlock = true)

        assertEquals(MinutesLeft(VIDEO, 5), check(used = 35, allowed = 40, fromUnlock = true).warning)
    }

    @Test
    fun `a new day starts over`() {
        check(used = 25)

        assertEquals(MinutesLeft(VIDEO, 5), check(used = 25, today = TODAY + 1).warning)
    }

    @Test
    fun `without warnings set nothing shows and nothing is scheduled`() {
        assertEquals(WarningCheck(null, null), check(used = 29, with = UsageWarnings(emptyList(), usedEveryMinutes = 0)))
    }
}
