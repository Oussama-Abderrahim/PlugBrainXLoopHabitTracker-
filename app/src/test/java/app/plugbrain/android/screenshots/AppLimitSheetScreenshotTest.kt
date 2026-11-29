package app.plugbrain.android.screenshots

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.ui.applimits.AppLimitSheet
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test

class AppLimitSheetScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    @Test
    fun appLimitSheetTest() {
        paparazzi.snapshotWithLargeFont {
            appLimitSheet(AppLimit(dailyLimitMinutes = 30, unlockMinutes = 10))
        }
    }

    @Test
    fun appLimitSheetDarkTest() {
        paparazzi.snapshot {
            appLimitSheet(AppLimit(dailyLimitMinutes = 0, unlockMinutes = 5), darkTheme = true)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun appLimitSheet(
        limit: AppLimit,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            // The sheet animates in, so a snapshot of its first frame is blank unless it's expanded first.
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(Unit) { sheetState.expand() }
            AppLimitSheet(
                appName = "YouTube",
                limit = limit,
                onSave = {},
                onDismiss = {},
                sheetState = sheetState,
            )
        }
    }
}
