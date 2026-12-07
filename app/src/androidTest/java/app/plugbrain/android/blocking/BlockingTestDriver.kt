package app.plugbrain.android.blocking

import android.app.Activity
import android.app.UiAutomation
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.UiDevice
import app.plugbrain.android.R
import app.plugbrain.android.datastore.BLOCKED_APPS_KEY
import app.plugbrain.android.datastore.setAppLimit
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.onboarding.DevicePermissions
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.ui.challenges.ChallengeActivity
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.koin.core.context.GlobalContext

/** The system Settings app plays the distracting app: it's on every emulator and stays open. */
const val DISTRACTING_APP = "com.android.settings"

private const val TIMEOUT = 10_000L
private const val RELAUNCH_EVERY = 3_000L

// Longer than MathLockService's 700 ms recheck, plus Settings finishing its start-up.
private const val CHALLENGE_SETTLE = 1_500L

// The only habit the gate can ask for in these tests: a counter done in a few taps.
private const val HABIT_ID = "habit:test-count"
private const val HABIT_STEPS = 3
private val TEST_HABITS =
    Tracker(
        habits = listOf(LoopHabit(name = "Count", type = LoopHabit.Type.YES_NO, id = HABIT_ID)),
        setups = mapOf(HABIT_ID to HabitSetup(HabitTask.Counter("Count", HABIT_STEPS))),
    )

/**
 * Sets up Brain Enforcer as after onboarding, opens the distracting app and does the gate's habit,
 * for the tests of MathLockService and the gate's screen.
 */
class BlockingTestDriver(private val composeRule: ComposeTestRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    val dataStore: DataStore<Preferences> get() = GlobalContext.get().get()

    val device: UiDevice
    val permissions: DevicePermissions

    init {
        // Keeps MathLockService running once it's enabled, as on a real phone.
        Configurator.getInstance().uiAutomationFlags = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
        device = UiDevice.getInstance(instrumentation)
        permissions = DevicePermissions(device, context.packageName)
    }

    /**
     * A finished setup that blocks [DISTRACTING_APP] once it's used for [limitMinutes] today, with
     * one habit for the gate: a counter of [HABIT_STEPS] taps.
     */
    fun setUpBlocking(limitMinutes: Int = 1) {
        runBlocking {
            dataStore.edit {
                it.clear()
                it[BLOCKED_APPS_KEY] = setOf(DISTRACTING_APP)
            }
            // A limit set today is tomorrow's: set yesterday, it's today's.
            dataStore.setAppLimit(DISTRACTING_APP, AppLimit(limitMinutes), today = Clock.System.today() - 1)
            GlobalContext.get().get<TrackerRepository>().update { TEST_HABITS }
        }
    }

    fun turnOnPlugBrain() {
        permissions.grantOverlay()
        permissions.grantAccessibility()
    }

    fun reset() {
        device.pressHome()
        // Settings plays the distracting app; a later test that opens Settings starts it fresh.
        device.executeShellCommand("am force-stop $DISTRACTING_APP")
        permissions.revokeAll()
        closeChallenges()
        runBlocking { dataStore.edit { it.clear() } }
    }

    /**
     * Finishes challenge screens left open, for example one the service reopened right after a
     * solve. A later test could otherwise see that old screen instead of a new challenge.
     *
     * The service can still open another challenge while this runs (it may not have seen yet that
     * accessibility was turned off), so every check finishes whatever is open again.
     */
    fun closeChallenges() {
        val closed =
            waitFor {
                onMainThread {
                    openChallenges().filterNot { it.isFinishing }.forEach { it.finish() }
                    openChallenges().isEmpty()
                }
            }
        assertTrue("A challenge screen didn't close", closed)
    }

    private fun openChallenges(): List<Activity> =
        Stage.values()
            .filter { it != Stage.DESTROYED }
            .flatMap { ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it) }
            .filterIsInstance<ChallengeActivity>()

    private fun <T> onMainThread(block: () -> T): T {
        var result: T? = null
        instrumentation.runOnMainSync { result = block() }
        @Suppress("UNCHECKED_CAST")
        return result as T
    }

    fun openDistractingApp() {
        val intent =
            Intent(Settings.ACTION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        context.startActivity(intent)
    }

    /**
     * Opens the distracting app until [condition] holds. MathLockService connects a moment after
     * accessibility is turned on and only reacts to apps opening, so the first open can go unseen.
     */
    fun openDistractingAppUntil(
        timeout: Long = TIMEOUT,
        relaunchEvery: Long = RELAUNCH_EVERY,
        condition: () -> Boolean,
    ): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < deadline) {
            openDistractingApp()
            if (waitFor(minOf(relaunchEvery, deadline - SystemClock.uptimeMillis()), condition)) return true
        }
        return condition()
    }

    fun awaitChallenge(
        timeout: Long = TIMEOUT,
        relaunchEvery: Long = RELAUNCH_EVERY,
    ) {
        assertTrue(
            "The challenge didn't open over the distracting app",
            openDistractingAppUntil(timeout, relaunchEvery) { ChallengeActivity.isCoveringScreen },
        )
    }

    /**
     * Waits until the challenge has stayed on screen for [CHALLENGE_SETTLE] ms. Settings is still
     * starting when the challenge first opens and can come back over it, and MathLockService then
     * opens the challenge again. A test that leaves the challenge before that would see the late
     * launch bring it back, as on the API 34 emulator after pressing Home.
     */
    fun awaitSettledChallenge() {
        awaitChallenge()
        var coveringSince = SystemClock.uptimeMillis()
        assertTrue(
            "The challenge didn't stay on screen for $CHALLENGE_SETTLE ms",
            waitFor {
                val now = SystemClock.uptimeMillis()
                if (!ChallengeActivity.isCoveringScreen) coveringSince = now
                now - coveringSince >= CHALLENGE_SETTLE
            },
        )
    }

    /** Does the habit on the gate's screen, one tap at a time, and unlocks the app, as a user does. */
    fun doHabitAndUnlock(beforeUnlocking: () -> Unit = {}) {
        val countOne = context.getString(R.string.habit_challenge_count_one)
        val counter =
            SemanticsMatcher("counts one step") { node ->
                node.config.getOrNull(SemanticsActions.OnClick)?.label == countOne
            } and isEnabled()
        repeat(HABIT_STEPS) {
            waitUntilShown(counter)
            composeRule.onNode(counter).performClick()
        }
        val unlock = context.getString(R.string.challenge_unlock_app, Habit.DEFAULT_REWARD_MINUTES)
        waitUntilShown(hasText(unlock) and hasClickAction() and isEnabled())
        beforeUnlocking()
        clickWhenEnabled(unlock)
    }

    fun waitFor(
        timeout: Long = TIMEOUT,
        condition: () -> Boolean,
    ): Boolean {
        val deadline = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return true
            SystemClock.sleep(200)
        }
        return condition()
    }

    private fun clickWhenEnabled(label: String) {
        val button = hasText(label) and hasClickAction() and isEnabled()
        waitUntilShown(button)
        composeRule.onNode(button).performClick()
    }

    private fun waitUntilShown(matcher: SemanticsMatcher) {
        try {
            composeRule.waitUntil(TIMEOUT) {
                try {
                    composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
                } catch (ignored: IllegalStateException) {
                    // Thrown until the challenge screen has set its content.
                    false
                }
            }
        } catch (e: ComposeTimeoutException) {
            throw AssertionError("Nothing ${matcher.description} after $TIMEOUT ms. On screen: ${textsOnScreen()}", e)
        }
    }

    private fun textsOnScreen(): List<String> =
        try {
            composeRule
                .onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .flatMap { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }
        } catch (ignored: IllegalStateException) {
            emptyList()
        }
}
