package app.plugbrain.android.screenshots

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.away.AwaySheet
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test

class AwaySheetScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val today = 20_441L

    // Away now, set after the fact from three days back, and a weekend away last week.
    @Test
    fun awaySheetTest() {
        paparazzi.snapshotWithLargeFont { sheet(listOf(today - 9..today - 8, today - 3..today + 3)) }
    }

    @Test
    fun awaySheetEmptyDarkTest() {
        paparazzi.snapshot { sheet(emptyList(), darkTheme = true) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun sheet(
        stretches: List<LongRange>,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            // The sheet animates in, so a snapshot of its first frame is blank unless it's expanded first.
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(Unit) { sheetState.expand() }
            AwaySheet(stretches = stretches, today = today, onSet = {}, onRemove = {}, onBack = {}, onDismiss = {}, sheetState = sheetState)
        }
    }
}
