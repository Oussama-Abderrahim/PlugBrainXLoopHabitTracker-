package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.challenges.compose.NoHabitScreen
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test

/** The gate when every habit for now is done today: only banked time opens the app. */
class NoHabitScreenScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    @Test
    fun noHabitScreenTest() {
        paparazzi.snapshotWithLargeFont {
            noHabitScreen(bankedMinutes = 25)
        }
    }

    @Test
    fun noHabitScreenDarkTest() {
        paparazzi.snapshot {
            noHabitScreen(bankedMinutes = 25, darkTheme = true)
        }
    }

    @Test
    fun noHabitScreenEmptyBankTest() {
        paparazzi.snapshot {
            noHabitScreen(bankedMinutes = 0)
        }
    }

    @Test
    fun noHabitScreenEarningTest() {
        paparazzi.snapshot {
            noHabitScreen(bankedMinutes = 25, isEarning = true)
        }
    }

    // Paparazzi doesn't enable inspection mode, which the gate's screen relies on to skip its entrance animation.
    @Composable
    private fun noHabitScreen(
        bankedMinutes: Int,
        isEarning: Boolean = false,
        darkTheme: Boolean = false,
    ) {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
                NoHabitScreen(
                    bankedMinutes = bankedMinutes,
                    isEarning = isEarning,
                    onUseBankedTime = {},
                    onExitChallenge = {},
                )
            }
        }
    }
}
