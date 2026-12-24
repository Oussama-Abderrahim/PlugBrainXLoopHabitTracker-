package app.plugbrain.android.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.away.Comeback
import app.plugbrain.android.habits.away.HeldStreak
import app.plugbrain.android.habits.game.Brain
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.season.Ramadan
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.boss.LocalAppName
import app.plugbrain.android.ui.main.compose.TimeBankCard
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.main.presentation.RequiredPermission
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.ui.today.QuickShop
import app.plugbrain.android.ui.today.TodayHabitsScreen
import app.plugbrain.android.ui.today.TodayScreen
import app.plugbrain.android.ui.today.presentation.AwayState
import app.plugbrain.android.ui.today.presentation.HabitGroup
import app.plugbrain.android.ui.today.presentation.HabitTile
import app.plugbrain.android.ui.today.presentation.RamadanState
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

    private val active = DashboardStatus.Active(usedMinutes = 22, allowedMinutes = 60)

    private val ramadan = Ramadan.of(1448)
    private val lastTen = RamadanState(ramadan, today = ramadan.first + 22, isPackAdded = true)
    private val ahead = RamadanState(ramadan, today = ramadan.first - 21)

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

    // The last ten nights of Ramadan 1448, its habits added, a Thursday review to read, and a day
    // that started owing.
    @Test
    fun todayRamadanTest() {
        paparazzi.snapshotWithLargeFont { today(active, habits = habits.copy(ramadan = lastTen), isReviewReady = true) }
    }

    @Test
    fun todayRamadanDarkTest() {
        paparazzi.snapshot { today(active, darkTheme = true, habits = habits.copy(ramadan = lastTen), isReviewReady = true) }
    }

    // Three weeks before Ramadan, its habits still to add.
    @Test
    fun todayRamadanAheadTest() {
        paparazzi.snapshotWithLargeFont { today(active, habits = habits.copy(ramadan = ahead)) }
    }

    @Test
    fun timeBankDebtCutTest() {
        paparazzi.snapshotWithLargeFont {
            PlugBrainTheme(dynamicColor = false) { Column { TimeBankCard(bankedMinutes = -12, onEarnTimeClick = {}, debtCutMinutes = 25) } }
        }
    }

    @Test
    fun timeBankDebtCutDarkTest() {
        paparazzi.snapshot {
            PlugBrainTheme(
                dynamicColor = false,
                darkTheme = true,
            ) { TimeBankCard(bankedMinutes = 8, onEarnTimeClick = {}, debtCutMinutes = 25) }
        }
    }

    // Back two days ago from a week away: one day at the old pace so far, the streaks that waited.
    private val comeback =
        Comeback(
            stretch = 20_430L..20_436L,
            week = 20_437L..20_443L,
            today = 20_438L,
            pace = 0.8f,
            daysOnPace = 1,
            held = listOf(HeldStreak("الفجر 🕌", 34), HeldStreak("📖 الورد الأول", 12), HeldStreak("🚶 Walk", 9)),
        )

    @Test
    fun todayComebackTest() {
        paparazzi.snapshotWithLargeFont { today(active, habits = habits.copy(comeback = comeback)) }
    }

    @Test
    fun todayComebackDarkTest() {
        paparazzi.snapshot { today(active, darkTheme = true, habits = habits.copy(comeback = comeback.copy(daysOnPace = 3))) }
    }

    @Test
    fun todayAwayTest() {
        paparazzi.snapshotWithLargeFont { today(active, habits = habits.copy(away = AwayState(20_440L..20_444L, today = 20_441L))) }
    }

    @Test
    fun habitsTabAwayDarkTest() {
        paparazzi.snapshot { habitsTab(missedMorning.copy(away = AwayState(20_440L..20_444L, today = 20_441L)), darkTheme = true) }
    }

    @Test
    fun todayScreenEmptyTest() {
        paparazzi.snapshot { today(active, habits = TodayHabits(emptyList(), 0, 0, 0, 0f), boss = BossSamples.between) }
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
            // A walk not done yesterday, charged as the day ended.
            missedYesterday = listOf(HabitTile("walk", "🚶 Walk", "#F57C00", 0.4f, false, 15, isMissed = true, lostMinutes = 15)),
        )

    @Test
    fun habitsTabTest() {
        paparazzi.snapshotWithLargeFont { habitsTab(habits) }
    }

    @Test
    fun habitsTabDarkTest() {
        paparazzi.snapshot { habitsTab(habits, darkTheme = true) }
    }

    // The miss can be saved: 412 coins, and the bank's only debt is the one the miss left.
    @Test
    fun habitsTabMissedTest() {
        paparazzi.snapshotWithLargeFont { habitsTab(missedMorning, quickShop = QuickShop(coins = 412, bankMinutes = -10)) }
    }

    @Test
    fun habitsTabMissedDarkTest() {
        paparazzi.snapshot { habitsTab(missedMorning, darkTheme = true, quickShop = QuickShop(coins = 130, bankMinutes = -10)) }
    }

    @Composable
    private fun habitsTab(
        habits: TodayHabits,
        darkTheme: Boolean = false,
        quickShop: QuickShop? = null,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            TodayHabitsScreen(
                habits = habits,
                onToggle = {},
                onOpen = {},
                onPastDays = {},
                onNewHabit = {},
                quickShop = quickShop,
                date = LocalDate.of(2026, 12, 1),
            )
        }
    }

    @Composable
    private fun today(
        status: DashboardStatus,
        darkTheme: Boolean = false,
        habits: TodayHabits = this.habits,
        boss: BossStatus = BossSamples.fighting,
        isReviewReady: Boolean = false,
    ) {
        CompositionLocalProvider(LocalAppName provides { BossSamples.appNames[it] ?: it }) {
            PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
                TodayScreen(
                    state = MainScreenState(status = status, bankedMinutes = 25),
                    habits = habits,
                    onReportClick = {},
                    boss = boss,
                    onEarnTimeClick = {},
                    onAppsClick = {},
                    onTurnBackOn = {},
                    onBatteryOptimizationClick = {},
                    onBackgroundPopupsClick = {},
                    isReviewReady = isReviewReady,
                    date = LocalDate.of(2026, 12, 1),
                )
            }
        }
    }
}
