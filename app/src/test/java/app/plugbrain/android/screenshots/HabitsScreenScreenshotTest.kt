package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.tracker.Checkmark.SKIP
import app.plugbrain.android.habits.tracker.Checkmark.YES_AUTO
import app.plugbrain.android.habits.tracker.Checkmark.YES_MANUAL
import app.plugbrain.android.ui.habits.HabitsScreen
import app.plugbrain.android.ui.habits.presentation.HabitRow
import app.plugbrain.android.ui.habits.presentation.HabitsState
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class HabitsScreenScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    // A fixed week, so the day names don't change the snapshot from one day to the next.
    private val days = (0L..3L).map { LocalDate.of(2026, 11, 27).toEpochDay() + it }

    private val state =
        HabitsState(
            days = days,
            rows =
                listOf(
                    HabitRow("loop:fajr", "الفجر 🕌", "#388E3C", 0.28f, false, listOf(null, null, null, null), rewardMinutes = 10),
                    HabitRow(
                        "loop:dhuhr",
                        "الظهر 🕌",
                        "#388E3C",
                        0.70f,
                        false,
                        listOf(YES_MANUAL, YES_MANUAL, YES_MANUAL, null),
                        rewardMinutes = 10,
                    ),
                    HabitRow(
                        "loop:wird",
                        "📖 الورد الأول",
                        "#388E3C",
                        0.09f,
                        false,
                        listOf(SKIP, null, null, null),
                        rewardMinutes = 20,
                        schedule = HabitSchedule(times = 3, perDays = 7),
                    ),
                    HabitRow("loop:bread", "No bread before 12 🍞", "#F57C00", 0f, false, listOf(null, null, null, null)),
                    HabitRow(
                        "loop:duha",
                        "🛐 نافلة الضحى",
                        "#F57C00",
                        0.07f,
                        false,
                        listOf(YES_AUTO, null, null, null),
                        rewardMinutes = 15,
                        window = TimeWindow(LocalTime.of(9, 0), LocalTime.of(11, 30)),
                        schedule = HabitSchedule(times = 2, perDays = 7, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)),
                        isBonus = true,
                    ),
                    HabitRow(
                        "loop:tasbih",
                        "📿 سبحان الله وبحمده",
                        "#1976D2",
                        0.07f,
                        false,
                        listOf(null, YES_MANUAL, null, YES_MANUAL),
                        counterTarget = 100,
                        rewardMinutes = 10,
                        window = TimeWindow(LocalTime.MIDNIGHT, LocalTime.NOON),
                    ),
                    HabitRow("loop:water", "Water", "#00897B", 0.5f, true, listOf(6_000, null, 2_000, null)),
                ),
        )

    @Test
    fun habitsScreenTest() {
        paparazzi.snapshotWithLargeFont { habitsScreen(state) }
    }

    @Test
    fun habitsScreenDarkTest() {
        paparazzi.snapshot { habitsScreen(state, darkTheme = true) }
    }

    @Test
    fun habitsScreenEmptyTest() {
        paparazzi.snapshotWithLargeFont { habitsScreen(HabitsState(emptyList(), emptyList())) }
    }

    @Composable
    private fun habitsScreen(
        state: HabitsState,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            HabitsScreen(state = state, onToggle = { _, _ -> }, onImportClick = {}, onAddClick = {}, onEditClick = {})
        }
    }
}
