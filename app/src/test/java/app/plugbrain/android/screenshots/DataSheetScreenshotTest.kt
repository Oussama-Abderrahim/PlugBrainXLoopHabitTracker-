package app.plugbrain.android.screenshots

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.data.DataSheet
import app.plugbrain.android.ui.data.DataState
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DataSheetScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val firstDay = LocalDate.of(2026, 12, 7)

    @Test
    fun dataSheetTest() {
        paparazzi.snapshotWithLargeFont { dataSheet(DataState(firstDay = firstDay.toEpochDay(), entries = 1_284)) }
    }

    @Test
    fun dataSheetBackedUpDarkTest() {
        val lastBackup = firstDay.plusDays(3).atTime(4, 12).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        paparazzi.snapshot {
            dataSheet(
                DataState(firstDay = firstDay.toEpochDay(), entries = 1_284, backupFolder = "Documents", lastBackup = lastBackup),
                darkTheme = true,
            )
        }
    }

    @Test
    fun dataSheetEmptyTest() {
        paparazzi.snapshot { dataSheet(DataState()) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun dataSheet(
        state: DataState,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            // The sheet animates in, so a snapshot of its first frame is blank unless it's expanded first.
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(Unit) { sheetState.expand() }
            DataSheet(state = state, onExport = {}, onChooseFolder = {}, onTurnOffBackup = {}, onDismiss = {}, sheetState = sheetState)
        }
    }
}
