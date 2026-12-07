package app.plugbrain.android.blocking

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.plugbrain.android.ScreenshotOnFailureRule
import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.di.appsUsageModule
import app.plugbrain.android.ui.challenges.ChallengeActivity
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module

/**
 * Blocking on the emulator, with the real MathLockService and gate screen. Only the usage time is
 * faked, so reaching an app's limit takes seconds instead of minutes.
 * BlockingSmokeTest checks the real usage time for releases.
 */
@RunWith(AndroidJUnit4::class)
class BlockingFlowTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    @get:Rule(order = 1)
    val screenshotOnFailure = ScreenshotOnFailureRule()

    private lateinit var driver: BlockingTestDriver

    @Before
    fun setUp() {
        FakeAppsUsageStats.reset()
        loadKoinModules(module { single<AppsUsageStats> { FakeAppsUsageStats } })
        driver = BlockingTestDriver(composeRule)
        driver.closeChallenges()
    }

    @After
    fun tearDown() {
        driver.reset()
        loadKoinModules(appsUsageModule)
    }

    @Test
    fun underItsLimit_theAppStaysOpen() {
        driver.setUpBlocking()
        FakeAppsUsageStats.minutes = 0
        driver.turnOnPlugBrain()

        assertTrue("MathLockService never checked the usage", driver.openDistractingAppUntil { FakeAppsUsageStats.queries > 0 })
        assertFalse("Blocked before the limit was used", driver.waitFor(2_000) { ChallengeActivity.isCoveringScreen })
    }

    @Test
    fun reachingItsLimit_opensTheGate_andAHabitUnlocksTheApp() {
        driver.setUpBlocking(limitMinutes = 1)
        FakeAppsUsageStats.minutes = 1
        driver.turnOnPlugBrain()

        driver.awaitChallenge()
        driver.doHabitAndUnlock()

        assertTrue("The gate didn't close after the unlock", driver.waitFor { !ChallengeActivity.isCoveringScreen })
        // The habit's reward goes to the app: the minute used is now under its allowance.
        assertFalse("The gate came back after the unlock", driver.waitFor(3_000) { ChallengeActivity.isCoveringScreen })
    }
}
