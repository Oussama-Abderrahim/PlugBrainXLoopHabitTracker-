package app.plugbrain.android.screenshots

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.ui.reminders.MutedHabit
import app.plugbrain.android.ui.reminders.RemindersSheet
import app.plugbrain.android.ui.reminders.RemindersState
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class RemindersSheetScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val on =
        RemindersState(
            settings = ReminderSettings(isOn = true, mutedTags = setOf("Health")),
            tags = listOf("Prayers", "Adhkar", "Quran", "Health"),
            muted = listOf(MutedHabit("loop:duha", "نافلة الضحى", LocalDate.of(2026, 12, 14).toEpochDay())),
        )

    @Test
    fun remindersSheetTest() {
        paparazzi.snapshotWithLargeFont { remindersSheet(on) }
    }

    // Tall enough for the whole sheet: the tags and the muted habits are below the fold on a phone.
    @Test
    fun remindersSheetWholeDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 4600))
        paparazzi.snapshot { remindersSheet(on, darkTheme = true) }
    }

    @Test
    fun remindersSheetOffTest() {
        paparazzi.snapshot { remindersSheet(RemindersState()) }
    }

    @Test
    fun remindersSheetNotAllowedDarkTest() {
        paparazzi.snapshot { remindersSheet(on.copy(settings = on.settings.copy(checkIn = null), canNotify = false), darkTheme = true) }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun remindersSheet(
        state: RemindersState,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            // The sheet animates in, so a snapshot of its first frame is blank unless it's expanded first.
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            LaunchedEffect(Unit) { sheetState.expand() }
            RemindersSheet(state = state, onSave = { _, _ -> }, onAllow = {}, onDismiss = {}, sheetState = sheetState)
        }
    }
}
