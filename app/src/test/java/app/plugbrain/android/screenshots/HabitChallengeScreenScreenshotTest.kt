package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.ui.challenges.compose.HabitChallengeContent
import app.plugbrain.android.ui.challenges.compose.HabitChallengeScreen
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
    private fun habitChallengeScreenTest(darkTheme: Boolean) {
        screenshotTheme(darkTheme = darkTheme) {
            HabitChallengeScreen(
                challenge = HabitChallenge(istighfar, doneToday = 37),
                progress = TaskProgress(count = 37, target = 100),
                unlockMinutes = 5,
                onStep = {},
                onUnlockApp = {},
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
