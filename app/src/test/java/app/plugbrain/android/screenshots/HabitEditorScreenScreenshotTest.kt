package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.ui.habits.editor.HabitEditorScreen
import app.plugbrain.android.ui.habits.editor.HabitForm
import app.plugbrain.android.ui.habits.editor.HowOften
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalTime

class HabitEditorScreenScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3200),
        )

    private val counter =
        HabitForm(
            id = "habit:tasbih",
            name = "📿 سبحان الله وبحمده",
            tag = "Adhkar",
            color = "#039BE5",
            text = "سبحان الله وبحمده",
            target = "100",
            rewardMinutes = 10,
            level = 1,
        )

    private val duha =
        HabitForm(
            name = "🛐 نافلة الضحى",
            color = "#F57C00",
            isCounter = false,
            text = "",
            isTimed = true,
            start = LocalTime.of(9, 0),
            end = LocalTime.of(11, 30),
            rewardMinutes = 15,
            howOften = HowOften.WEEKDAYS,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
            isBonus = true,
        )

    @Test
    fun habitEditorScreenTest() {
        paparazzi.snapshotWithLargeFont { editor(counter) }
    }

    @Test
    fun habitEditorScreenDarkTest() {
        paparazzi.snapshot { editor(counter, darkTheme = true) }
    }

    @Test
    fun habitEditorScreenNewTimedTest() {
        paparazzi.snapshot { editor(duha) }
    }

    @Test
    fun habitEditorScreenErrorsTest() {
        paparazzi.snapshot {
            editor(
                HabitForm(text = "", target = "0", howOften = HowOften.WEEKDAYS, weekdays = emptySet(), showErrors = true),
            )
        }
    }

    @Composable
    private fun editor(
        form: HabitForm,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            HabitEditorScreen(
                form = form,
                onChange = {},
                onSave = {},
                onDelete = {},
                onClose = {},
                tags = listOf("Adhkar", "Prayers", "Wird"),
            )
        }
    }
}
