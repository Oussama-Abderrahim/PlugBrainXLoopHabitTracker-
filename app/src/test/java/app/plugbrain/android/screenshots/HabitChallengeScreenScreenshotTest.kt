package app.plugbrain.android.screenshots

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.R
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.ui.challenges.compose.BankSheet
import app.plugbrain.android.ui.challenges.compose.HabitChallengeContent
import app.plugbrain.android.ui.challenges.compose.HabitChallengeScreen
import app.plugbrain.android.ui.challenges.compose.UnlockSheet
import app.plugbrain.android.ui.challenges.compose.bankedMessage
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test

class HabitChallengeScreenScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val istighfar =
        Habit(
            id = "istighfar",
            name = "📿 أستغفر الله العظيم",
            level = 1,
            task = HabitTask.Counter(text = "أستغفر الله العظيم الذي لا إله إلا هو الحي القيوم وأتوب إليه", target = 100),
        )

    @Test
    fun habitChallengeScreenTest() {
        paparazzi.snapshotWithLargeFont {
            habitChallengeScreenTest(darkTheme = false)
        }
    }

    @Test
    fun habitChallengeScreenDarkTest() {
        paparazzi.snapshot {
            habitChallengeScreenTest(darkTheme = true)
        }
    }

    @Test
    fun habitChallengeScreenEarningTest() {
        paparazzi.snapshot {
            habitChallengeScreenTest(darkTheme = false, isEarning = true)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun bankSheetTest() {
        paparazzi.snapshotWithLargeFont {
            screenshotTheme {
                // The sheet animates in, so a snapshot of its first frame is blank unless it's expanded first.
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                LaunchedEffect(Unit) { sheetState.expand() }
                BankSheet(bankedMinutes = 25, onUse = {}, onDismiss = {}, sheetState = sheetState)
            }
        }
    }

    // A habit's 15 minutes at the gate, 10 of them paying back a missed must's.
    @Test
    fun unlockSheetOwedTest() {
        paparazzi.snapshotWithLargeFont { unlockSheet(reward = 15, paidBack = 10) }
    }

    // All of them paying back: nothing left to unlock with.
    @Test
    fun unlockSheetAllOwedDarkTest() {
        paparazzi.snapshot { unlockSheet(reward = 15, paidBack = 15, darkTheme = true) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun unlockSheet(
        reward: Int,
        paidBack: Int,
        darkTheme: Boolean = false,
    ) {
        screenshotTheme(darkTheme = darkTheme) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(Unit) { sheetState.expand() }
            UnlockSheet(
                unlockMinutes = reward - paidBack,
                onUnlockApp = {},
                onStayFocusedClick = {},
                title = stringResource(R.string.habit_challenge_done),
                message = bankedMessage(reward, paidBack, gate = true),
                sheetState = sheetState,
            )
        }
    }

    @Test
    fun habitChallengeScreenConfirmationTest() {
        paparazzi.snapshotWithLargeFont {
            screenshotTheme {
                HabitChallengeContent(
                    habitName = "🛐 نافلة الضحى",
                    taskText = "صلِّ ركعتي الضحى",
                    isConfirmation = true,
                    progress = TaskProgress(count = 0, target = 1),
                    availableUntil = "11:30",
                    onStep = {},
                    onExitChallenge = {},
                )
            }
        }
    }

    @Test
    fun habitChallengeScreenCompleteTest() {
        paparazzi.snapshot {
            screenshotTheme {
                HabitChallengeContent(
                    habitName = istighfar.name,
                    taskText = istighfar.task.text,
                    isConfirmation = false,
                    progress = TaskProgress(count = 100, target = 100),
                    onStep = {},
                    onExitChallenge = {},
                )
            }
        }
    }

    @Composable
    private fun habitChallengeScreenTest(
        darkTheme: Boolean,
        isEarning: Boolean = false,
    ) {
        screenshotTheme(darkTheme = darkTheme) {
            HabitChallengeScreen(
                challenge = HabitChallenge(istighfar, doneToday = 37),
                progress = TaskProgress(count = 37, target = 100),
                rewardMinutes = 15,
                bankedMinutes = if (isEarning) 0 else 25,
                isEarning = isEarning,
                canSwitch = true,
                onStep = {},
                onAnotherHabit = {},
                onUnlockApp = {},
                onUseBankedTime = {},
                onExitChallenge = {},
            )
        }
    }

    // Paparazzi doesn't enable inspection mode, which the screen relies on to skip its entrance animation.
    @Composable
    private fun screenshotTheme(
        darkTheme: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme, content = content)
        }
    }
}
