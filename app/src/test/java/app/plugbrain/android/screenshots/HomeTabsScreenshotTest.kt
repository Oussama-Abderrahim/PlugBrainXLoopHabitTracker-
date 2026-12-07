package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.tracker.Checkmark.NO
import app.plugbrain.android.habits.tracker.Checkmark.YES_MANUAL
import app.plugbrain.android.ui.habits.HabitsScreen
import app.plugbrain.android.ui.habits.presentation.HabitRow
import app.plugbrain.android.ui.habits.presentation.HabitsState
import app.plugbrain.android.ui.main.compose.HomeTab
import app.plugbrain.android.ui.main.compose.HomeTabs
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class HomeTabsScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val state =
        HabitsState(
            days = (0L..3L).map { LocalDate.of(2026, 11, 27).toEpochDay() + it },
            rows =
                listOf(
                    HabitRow("loop:dhuhr", "الظهر 🕌", "#388E3C", 0.70f, false, listOf(YES_MANUAL, YES_MANUAL, YES_MANUAL, null)),
                    HabitRow("loop:asr", "العصر 🕌", "#388E3C", 0.38f, false, listOf(null, YES_MANUAL, null, NO)),
                ),
        )

    @Test
    fun homeTabsTest() {
        paparazzi.snapshotWithLargeFont { home(darkTheme = false) }
    }

    @Test
    fun homeTabsDarkTest() {
        paparazzi.snapshot { home(darkTheme = true) }
    }

    @Composable
    private fun home(darkTheme: Boolean) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            HomeTabs(selected = HomeTab.Habits, onSelect = {}) {
                HabitsScreen(state = state, onToggle = { _, _ -> }, onImportClick = {}, onAddClick = {}, onOpenClick = {})
            }
        }
    }
}
