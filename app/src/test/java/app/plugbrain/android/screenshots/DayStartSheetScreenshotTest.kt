package app.plugbrain.android.screenshots

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.daystart.DayStartSheet
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime

class DayStartSheetScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    @Test
    fun dayStartSheetTest() {
        paparazzi.snapshotWithLargeFont { dayStartSheet(LocalTime.of(4, 0)) }
    }

    @Test
    fun dayStartSheetDarkTest() {
        paparazzi.snapshot { dayStartSheet(LocalTime.MIDNIGHT, darkTheme = true) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun dayStartSheet(
        dayStart: LocalTime,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            // The sheet animates in, so a snapshot of its first frame is blank unless it's expanded first.
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(Unit) { sheetState.expand() }
            DayStartSheet(dayStart = dayStart, onSave = {}, onDismiss = {}, sheetState = sheetState)
        }
    }
}
