package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.widgets.HabitChoice
import app.plugbrain.android.widgets.HabitWidgetPicker
import org.junit.Rule
import org.junit.Test

class HabitWidgetPickerScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val choices =
        listOf(
            HabitChoice("loop:الفجر 🕌", "الفجر 🕌", rewardMinutes = null),
            HabitChoice("loop:📿 سبحان الله وبحمده", "📿 سبحان الله وبحمده", rewardMinutes = 10),
            HabitChoice("loop:📿 أستغفر الله العظيم", "📿 أستغفر الله العظيم", rewardMinutes = 15),
            HabitChoice("loop:📖 الورد الأول", "📖 الورد الأول", rewardMinutes = null),
        )

    @Test
    fun habitWidgetPickerTest() {
        paparazzi.snapshotWithLargeFont {
            picker(choices, darkTheme = false)
        }
    }

    @Test
    fun habitWidgetPickerDarkTest() {
        paparazzi.snapshot {
            picker(choices, darkTheme = true)
        }
    }

    @Test
    fun habitWidgetPickerEmptyTest() {
        paparazzi.snapshot {
            picker(emptyList(), darkTheme = false)
        }
    }

    @Composable
    private fun picker(
        choices: List<HabitChoice>,
        darkTheme: Boolean,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            HabitWidgetPicker(choices = choices, onPick = {}, onClose = {})
        }
    }
}
