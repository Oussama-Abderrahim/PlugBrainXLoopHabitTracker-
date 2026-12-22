package app.plugbrain.android.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.season.Season
import app.plugbrain.android.ui.habits.editor.HabitForm
import app.plugbrain.android.ui.habits.editor.HowOften
import app.plugbrain.android.ui.habits.editor.ScheduleSection
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek

/** The habit editor's "How often" section, below the fold of the editor's own screenshots. */
class HabitScheduleScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val weekly = HabitForm(name = "Run", isCounter = false, howOften = HowOften.WEEKLY, timesPerWeek = 3)
    private val weekdays =
        HabitForm(
            name = "Qiyam",
            isCounter = false,
            howOften = HowOften.WEEKDAYS,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
            isBonus = true,
        )

    @Test
    fun habitScheduleWeeklyTest() {
        paparazzi.snapshotWithLargeFont { schedule(weekly) }
    }

    @Test
    fun habitScheduleWeeklyDarkTest() {
        paparazzi.snapshot { schedule(weekly, darkTheme = true) }
    }

    @Test
    fun habitScheduleWeekdaysBonusTest() {
        paparazzi.snapshot { schedule(weekdays) }
    }

    @Test
    fun habitScheduleWeekdaysMissingDarkTest() {
        paparazzi.snapshot { schedule(weekdays.copy(weekdays = emptySet(), isBonus = false, showErrors = true), darkTheme = true) }
    }

    // Qiyam, only on Ramadan's last ten nights.
    @Test
    fun habitScheduleRamadanTest() {
        paparazzi.snapshotWithLargeFont {
            schedule(
                weekdays.copy(howOften = HowOften.DAILY, isBonus = false, season = Season.LAST_TEN_NIGHTS),
            )
        }
    }

    @Test
    fun habitScheduleRamadanDarkTest() {
        paparazzi.snapshot {
            schedule(
                weekdays.copy(howOften = HowOften.DAILY, isBonus = false, season = Season.RAMADAN_NIGHTS),
                darkTheme = true,
            )
        }
    }

    @Test
    fun habitScheduleFromLoopTest() {
        paparazzi.snapshot { schedule(weekly.copy(howOften = HowOften.LOOP, loopFrequency = 1 to 2)) }
    }

    @Composable
    private fun schedule(
        form: HabitForm,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.padding(16.dp)) { ScheduleSection(form = form, onChange = {}) }
            }
        }
    }
}
