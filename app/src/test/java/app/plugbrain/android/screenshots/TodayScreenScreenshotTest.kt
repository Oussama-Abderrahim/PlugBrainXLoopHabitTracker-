package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.game.Brain
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.ui.today.MissedDialog
import app.plugbrain.android.ui.today.TodayScreen
import app.plugbrain.android.ui.today.presentation.HabitGroup
import app.plugbrain.android.ui.today.presentation.HabitTile
import app.plugbrain.android.ui.today.presentation.TodayHabits
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TodayScreenScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val active = DashboardStatus.Active(usedMinutes = 22, allowedMinutes = 60, nextChallengeLevel = 4, maxChallengeLevel = 15)

    private fun group(
        tag: String,
        color: String,
        vararg habits: Pair<String, Boolean>,
    ) = HabitGroup(
        tag = tag,
        tiles =
            habits.mapIndexed {
                    index,
                    (name, isDone),
                ->
                // Streaks on the ones done, and a habit of each health.
                HabitTile(
                    "$tag:$index",
                    name,
                    color,
                    score = 0.15f + index * 0.12f,
                    isDone,
                    10,
                    health = HabitHealth.entries[index % HabitHealth.entries.size],
                    streak = if (isDone) 3 + index * 5 else 0,
                )
            },
    )

    // Grouped like the home screen of widgets it's modeled on.
    private val habits =
        TodayHabits(
            groups =
                listOf(
                    group(
                        "Adhkar",
                        "#039BE5",
                        "📿 وحده لا شريك له" to false,
                        "📿 سبحان الله وبحمده" to true,
                        "📿 أستغفر الله العظيم" to false,
                        "📿 الصلاة على النبي" to false,
                    ),
                    group("Morning and evening", "#AFB42B", "📿 أذكار الصباح" to false, "📿 أذكار المساء" to false),
                    group("Wird", "#388E3C", "📖 الورد الأول" to false, "📖 الورد الثاني" to false),
                    group(
                        "Prayers",
                        "#388E3C",
                        "الفجر 🕌" to false,
                        "الظهر 🕌" to true,
                        "العصر 🕌" to true,
                        "المغرب 🕌" to true,
                        "العشاء 🕌" to false,
                    ),
                    HabitGroup(
                        tag = null,
                        tiles =
                            listOf("🛐 نافلة الضحى", "🛐 نافلة الظهر", "🛐 نافلة المغرب", "🛐 نافلة العشاء", "🛐 قيام الليل")
                                .mapIndexed { index, name ->
                                    // Bonus habits: one done, and the night prayer rests until its day.
                                    HabitTile(
                                        "nafila:$index",
                                        name,
                                        "#F57C00",
                                        0.1f,
                                        isDone = index == 1,
                                        rewardMinutes = 10,
                                        due = if (index == 4) DueState.OFF else DueState.DUE,
                                        isBonus = true,
                                    )
                                },
                    ),
                ),
            doneCount = 4,
            totalCount = 13,
            earnedMinutes = 50,
            strength = 0.42f,
            bonusDone = 1,
            needsYou =
                listOf(
                    HabitTile("needs:wird", "📖 الورد الأول", "#388E3C", 0.48f, false, 20, health = HabitHealth.SLIPPING),
                    HabitTile("needs:squats", "🦵 Squats", "#E64A19", 0.3f, false, 10, health = HabitHealth.BEHIND),
                ),
            brain = Brain(xp = 72_400, perfectDays = 3),
        )

    @Test
    fun todayScreenTest() {
        paparazzi.snapshotWithLargeFont { today(active) }
    }

    @Test
    fun todayScreenDarkTest() {
        paparazzi.snapshot { today(active, darkTheme = true) }
    }

    @Test
    fun todayScreenPausedTest() {
        paparazzi.snapshot { today(DashboardStatus.Paused(RequiredPermission.AccessibilityStopped)) }
    }

    @Test
    fun todayScreenEmptyTest() {
        paparazzi.snapshot { today(active, habits = TodayHabits(emptyList(), 0, 0, 0, 0f)) }
    }

    // Fajr's time of day ended before it was ticked: missed, and its 10 minutes gone from the bank.
    private val fajrMissed = HabitTile("prayers:fajr", "الفجر 🕌", "#388E3C", 0.6f, false, 10, isMissed = true, lostMinutes = 10)

    private val missedMorning =
        TodayHabits(
            groups =
                listOf(
                    HabitGroup(
                        tag = "Prayers",
                        tiles =
                            listOf(
                                fajrMissed,
                                HabitTile("prayers:dhuhr", "الظهر 🕌", "#388E3C", 0.7f, false, 10, health = HabitHealth.THRIVING),
                                HabitTile("prayers:asr", "العصر 🕌", "#388E3C", 0.5f, false, 10),
                            ),
                    ),
                ),
            doneCount = 0,
            totalCount = 3,
            earnedMinutes = 0,
            strength = 0.6f,
            brain = Brain(xp = 9_000, perfectDays = 1),
            lostMinutes = 10,
        )

    @Test
    fun todayScreenMissedTest() {
        paparazzi.snapshotWithLargeFont { today(active, habits = missedMorning) }
    }

    @Test
    fun todayScreenMissedDarkTest() {
        paparazzi.snapshot { today(active, darkTheme = true, habits = missedMorning) }
    }

    @Test
    fun missedDialogTest() {
        paparazzi.snapshotWithLargeFont { missedDialog() }
    }

    @Test
    fun missedDialogDarkTest() {
        paparazzi.snapshot { missedDialog(darkTheme = true) }
    }

    @Composable
    private fun missedDialog(darkTheme: Boolean = false) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            MissedDialog(tile = fajrMissed, onDone = {}, onDismiss = {})
        }
    }

    @Composable
    private fun today(
        status: DashboardStatus,
        darkTheme: Boolean = false,
        habits: TodayHabits = this.habits,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            TodayScreen(
                state = MainScreenState(status = status, bankedMinutes = 25, blockInterval = 15, minDifficulty = 0),
                habits = habits,
                onToggle = {},
                onOpen = {},
                onBrainClick = {},
                onEarnTimeClick = {},
                onAppsClick = {},
                onTurnBackOn = {},
                onBatteryOptimizationClick = {},
                onBackgroundPopupsClick = {},
                date = LocalDate.of(2026, 12, 1),
            )
        }
    }
}
