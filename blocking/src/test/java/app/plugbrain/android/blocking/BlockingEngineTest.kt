package app.plugbrain.android.blocking

import app.plugbrain.android.blocking.Decision.CalculatorUsed
import app.plugbrain.android.blocking.Decision.Ignore
import app.plugbrain.android.blocking.Decision.InUse
import app.plugbrain.android.blocking.Decision.ShowChallenge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINUTE = 60_000L
private const val TODAY = 20_000L
private const val DAY_START = 1_000 * MINUTE
private const val NOW = DAY_START + 600 * MINUTE
private const val VIDEO = "com.example.video"
private const val SOCIAL = "com.example.social"
private const val LAUNCHER = "com.example.launcher"
private const val PLUGBRAIN = "app.plugbrain.android"
private const val CALCULATOR = "com.android.calculator2"
private const val GRACE = BlockingEngine.CHALLENGE_SWITCH_GRACE_MILLIS
private val NO_WARNINGS = UsageWarnings(minutesLeft = emptyList(), usedEveryMinutes = 0)

class BlockingEngineTest {
    // Minutes used today by app.
    private val used = mutableMapOf<String, Long>()

    private val engine =
        BlockingEngine(
            usageLimit = UsageLimit { packages, _, _ -> packages.sumOf { used[it] ?: 0L } },
            calculatorPackages = setOf(CALCULATOR),
            ignoredPackages = { setOf(PLUGBRAIN, "com.android.systemui") },
        )

    private val limits = mapOf(VIDEO to AppLimit(dailyLimitMinutes = 30), SOCIAL to AppLimit(15))

    private fun state(
        unlocks: Map<String, Unlocks> = emptyMap(),
        challengeOnScreenAt: Long? = null,
        warnings: UsageWarnings = NO_WARNINGS,
    ) = BlockingState(limits, unlocks, TODAY, DAY_START, challengeOnScreenAt, warnings)

    private fun window(
        packageName: String,
        state: BlockingState = state(),
        now: Long = NOW,
    ) = engine.onWindowChanged(packageName, state, now)

    // Puts VIDEO over its limit, so its gate is due.
    private fun gateVideo(): BlockingState {
        used[VIDEO] = 30
        assertEquals(ShowChallenge(VIDEO), window(VIDEO))
        return state()
    }

    @Test
    fun `nothing happens before the saved state is read`() {
        assertEquals(Ignore, window(VIDEO, BlockingState()))
    }

    @Test
    fun `apps that are not distractive are ignored`() {
        assertEquals(Ignore, window(LAUNCHER))
    }

    @Test
    fun `an app under its daily limit is free to use, with a check when the limit comes`() {
        used[VIDEO] = 12

        assertEquals(InUse(at = NOW, checkAgainInMinutes = 18), window(VIDEO))
    }

    @Test
    fun `reaching the daily limit shows the gate for that app`() {
        used[VIDEO] = 30

        assertEquals(ShowChallenge(VIDEO), window(VIDEO))
        assertEquals(VIDEO, engine.challengedApp)
    }

    @Test
    fun `each app has its own limit`() {
        used[VIDEO] = 20
        used[SOCIAL] = 20

        assertEquals(InUse(at = NOW, checkAgainInMinutes = 10), window(VIDEO))
        assertEquals(ShowChallenge(SOCIAL), window(SOCIAL))
    }

    @Test
    fun `an app over its limit shows the gate on every window change`() {
        used[VIDEO] = 45

        assertEquals(ShowChallenge(VIDEO), window(VIDEO))
        assertEquals(ShowChallenge(VIDEO), window(VIDEO, now = NOW + 1))
    }

    @Test
    fun `an unlock lets the app run until the minutes it allowed are used`() {
        used[VIDEO] = 31
        val unlocked = state(unlocks = mapOf(VIDEO to Unlocks(TODAY, count = 1, allowedMinutes = 40)))

        assertEquals(InUse(at = NOW, checkAgainInMinutes = 9), window(VIDEO, unlocked))
        used[VIDEO] = 40
        assertEquals(ShowChallenge(VIDEO), window(VIDEO, unlocked))
    }

    @Test
    fun `yesterday's unlocks don't count today`() {
        used[VIDEO] = 31
        val yesterday = state(unlocks = mapOf(VIDEO to Unlocks(TODAY - 1, count = 3, allowedMinutes = 90)))

        assertEquals(ShowChallenge(VIDEO), window(VIDEO, yesterday))
    }

    @Test
    fun `a daily limit of zero asks for a habit from the first open`() {
        val strict = BlockingState(mapOf(VIDEO to AppLimit(0)), today = TODAY, dayStart = DAY_START)

        assertEquals(ShowChallenge(VIDEO), window(VIDEO, strict))
    }

    @Test
    fun `five minutes before the limit the app in use gets a warning`() {
        used[VIDEO] = 25

        // The 1 minute warning comes next, in 4 minutes.
        assertEquals(
            InUse(at = NOW, checkAgainInMinutes = 4, warning = Warning.MinutesLeft(VIDEO, 5)),
            window(VIDEO, state(warnings = UsageWarnings())),
        )
    }

    @Test
    fun `the check is scheduled for the next milestone of use, which gets its warning`() {
        val warned = state(warnings = UsageWarnings())
        used[VIDEO] = 10
        assertEquals(InUse(at = NOW, checkAgainInMinutes = 10), window(VIDEO, warned))

        used[VIDEO] = 20
        assertEquals(
            InUse(at = NOW, checkAgainInMinutes = 5, warning = Warning.MinutesUsed(VIDEO, 20)),
            engine.checkUsage(warned, NOW),
        )
    }

    @Test
    fun `right after an unlock the warnings stay silent until the next one is crossed`() {
        val unlocked = state(unlocks = mapOf(VIDEO to Unlocks(TODAY, count = 1, allowedMinutes = 40)), warnings = UsageWarnings())
        used[VIDEO] = 38
        assertEquals(InUse(at = NOW, checkAgainInMinutes = 1), window(VIDEO, unlocked))

        used[VIDEO] = 39
        assertEquals(
            InUse(at = NOW, checkAgainInMinutes = 1, warning = Warning.MinutesLeft(VIDEO, 1)),
            engine.checkUsage(unlocked, NOW),
        )
    }

    @Test
    fun `a scheduled check gates the app in front once its limit is reached`() {
        used[VIDEO] = 10
        window(VIDEO)
        used[VIDEO] = 30

        assertEquals(ShowChallenge(VIDEO), engine.checkUsage(state(), NOW + 20 * MINUTE))
    }

    @Test
    fun `a scheduled check does nothing once the user left the app`() {
        window(VIDEO)
        window(LAUNCHER)
        used[VIDEO] = 99

        assertEquals(Ignore, engine.checkUsage(state(), NOW))
    }

    @Test
    fun `the gate and the keyboard keep a limited app in front, another app doesn't`() {
        window(VIDEO)
        window(PLUGBRAIN)
        window("com.android.systemui")
        assertTrue(engine.isLimitedInFront(state()))

        window(LAUNCHER)
        assertFalse(engine.isLimitedInFront(state()))
    }

    @Test
    fun `the gate is shown again only over a distracting app that is over its allowance`() {
        used[VIDEO] = 30
        assertFalse(engine.shouldShowChallengeAgain(state(), NOW))

        window(LAUNCHER)
        assertFalse(engine.shouldShowChallengeAgain(state(), NOW))

        window(VIDEO)
        assertTrue(engine.shouldShowChallengeAgain(state(), NOW))
        val unlocked = state(unlocks = mapOf(VIDEO to Unlocks(TODAY, count = 1, allowedMinutes = 40)))
        assertFalse(engine.shouldShowChallengeAgain(unlocked, NOW))
    }

    @Test
    fun `the gate is still due until a habit unlocks its app`() {
        assertFalse(engine.isChallengeDue(state(), NOW))

        val gated = gateVideo()
        assertTrue(engine.isChallengeDue(gated, NOW))

        val unlocked = state(unlocks = mapOf(VIDEO to Unlocks(TODAY, count = 1, allowedMinutes = 40)))
        assertFalse(engine.isChallengeDue(unlocked, NOW))
    }

    @Test
    fun `coming back from the gate keeps the same app in front`() {
        gateVideo()
        window(PLUGBRAIN)

        // The gate doesn't change the app in front, so the scheduled check still sees the video app.
        assertEquals(ShowChallenge(VIDEO), engine.checkUsage(state(), NOW + 1))
    }

    @Test
    fun `a calculator opened from the gate counts as a use`() {
        val gated = gateVideo()

        assertEquals(CalculatorUsed, window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW)))
    }

    @Test
    fun `a calculator opened moments after leaving the gate still counts`() {
        val gated = gateVideo()

        assertEquals(CalculatorUsed, window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW - GRACE)))
    }

    @Test
    fun `more calculator windows in the same trip from the gate count once`() {
        val left = gateVideo().copy(challengeOnScreenAt = NOW - 1_000)

        assertEquals(CalculatorUsed, window(CALCULATOR, left))
        assertEquals(Ignore, window(CALCULATOR, left, NOW + 1_000))
    }

    @Test
    fun `coming back to the calculator from the PlugBrain dialog doesn't count again`() {
        val left = gateVideo().copy(challengeOnScreenAt = NOW - 1_000)
        assertEquals(CalculatorUsed, window(CALCULATOR, left))

        assertEquals(Ignore, window(PLUGBRAIN, left, NOW + 500))
        assertEquals(Ignore, window(CALCULATOR, left, NOW + 2_000))
    }

    @Test
    fun `going back to the gate and to the calculator again is a new use`() {
        val gated = gateVideo()
        assertEquals(CalculatorUsed, window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW)))

        val secondTrip = NOW + 10_000
        assertEquals(CalculatorUsed, window(CALCULATOR, gated.copy(challengeOnScreenAt = secondTrip - 1_000), secondTrip))
    }

    @Test
    fun `a calculator floating over the gate counts at most once per grace period`() {
        val gated = gateVideo()
        // The gate stays on screen, so every event brings a new on screen time.
        assertEquals(CalculatorUsed, window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW)))
        assertEquals(Ignore, window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW + GRACE), NOW + GRACE))
        assertEquals(
            CalculatorUsed,
            window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW + GRACE + 1), NOW + GRACE + 1),
        )
    }

    @Test
    fun `a calculator opens normally when no gate is on screen`() {
        val gated = gateVideo()

        assertEquals(Ignore, window(CALCULATOR, gated.copy(challengeOnScreenAt = null)))
        assertEquals(Ignore, window(CALCULATOR, gated.copy(challengeOnScreenAt = NOW - GRACE - 1)))
    }

    @Test
    fun `a calculator opens normally when no gate is due`() {
        assertEquals(Ignore, window(CALCULATOR, state(challengeOnScreenAt = NOW)))
    }

    @Test
    fun `only known calculators count, not every package with calc in its name`() {
        val onScreen = gateVideo().copy(challengeOnScreenAt = NOW)

        assertEquals(Ignore, window("com.example.caloriecalc", onScreen))
        assertEquals(Ignore, window("com.vendor.mycalc", onScreen))
    }
}
