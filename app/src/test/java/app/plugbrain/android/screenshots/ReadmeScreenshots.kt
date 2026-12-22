package app.plugbrain.android.screenshots

import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.R
import app.plugbrain.android.appsusage.model.InstalledApp
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.habits.game.Brain
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.season.Ramadan
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.repository.model.PermissionsState
import app.plugbrain.android.ui.about.AboutSheet
import app.plugbrain.android.ui.boss.BossScreen
import app.plugbrain.android.ui.boss.LocalAppName
import app.plugbrain.android.ui.boss.draft.BossDraftScreen
import app.plugbrain.android.ui.challenges.compose.HabitChallengeScreen
import app.plugbrain.android.ui.challenges.compose.UnlockSheet
import app.plugbrain.android.ui.challenges.compose.bankedMessage
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.LocalInlineSheets
import app.plugbrain.android.ui.habitpage.HabitPageScreen
import app.plugbrain.android.ui.habits.editor.HabitEditorScreen
import app.plugbrain.android.ui.habits.editor.HabitForm
import app.plugbrain.android.ui.habits.editor.HowOften
import app.plugbrain.android.ui.main.compose.MainScreen
import app.plugbrain.android.ui.main.presentation.AppToday
import app.plugbrain.android.ui.main.presentation.DashboardStatus
import app.plugbrain.android.ui.main.presentation.MainScreenState
import app.plugbrain.android.ui.report.BrainReportScreen
import app.plugbrain.android.ui.review.ReviewScreen
import app.plugbrain.android.ui.shop.ShopScreen
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.ui.theme.Primary300
import app.plugbrain.android.ui.theme.SoraFontFamily
import app.plugbrain.android.ui.today.QuickShop
import app.plugbrain.android.ui.today.TodayHabitsScreen
import app.plugbrain.android.ui.today.TodayScreen
import app.plugbrain.android.ui.today.presentation.HabitGroup
import app.plugbrain.android.ui.today.presentation.HabitTile
import app.plugbrain.android.ui.today.presentation.RamadanState
import app.plugbrain.android.ui.today.presentation.TodayHabits
import app.plugbrain.android.ui.trophies.TrophiesScreen
import app.plugbrain.android.widgets.HabitWidgetState
import app.plugbrain.android.widgets.HealthWidgetState
import app.plugbrain.android.widgets.NeedsYou
import app.plugbrain.android.widgets.WidgetBoss
import app.plugbrain.android.widgets.habitWidgetViews
import app.plugbrain.android.widgets.healthWidgetViews
import app.plugbrain.android.widgets.timeBankWidgetViews
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt

private const val FRAME_HEIGHT_PX = 1920
private const val FRAME_SHARE = 0.76f
private const val PHONE_ASPECT = 2.165f
private val EDITOR_SCROLL = 830.dp

/**
 * The README's pictures: real screens in a phone frame under a caption, with tasbih and push-ups side
 * by side. They only run with README_SCREENSHOTS=true:
 *
 * ```
 * README_SCREENSHOTS=true ./gradlew :app:recordPaparazziDebug --tests '*ReadmeScreenshots'
 * ```
 *
 * Each recorded snapshot is then moved to assets/readme/brain-enforcer/, the widgets one cropped to
 * its widgets.
 */
class ReadmeScreenshots {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = FRAME_HEIGHT_PX),
        )

    @Before
    fun onlyWhenAsked() {
        assumeTrue(System.getenv("README_SCREENSHOTS") == "true")
    }

    @Test
    fun today() =
        paparazzi.snapshot {
            framed("Today", "Your day in the game") {
                TodayScreen(
                    state = dashboardState(),
                    habits = todayHabits,
                    onReportClick = {},
                    boss = BossSamples.fighting,
                    onEarnTimeClick = {},
                    onAppsClick = {},
                    onTurnBackOn = {},
                    onBatteryOptimizationClick = {},
                    onBackgroundPopupsClick = {},
                    date = LocalDate.of(2026, 12, 2),
                )
            }
        }

    @Test
    fun habits() =
        paparazzi.snapshot {
            framed("Habits", "Your habits, one tap away") {
                TodayHabitsScreen(
                    habits = todayHabits,
                    onToggle = {},
                    onOpen = {},
                    onPastDays = {},
                    onNewHabit = {},
                    quickShop = QuickShop(coins = 412, bankMinutes = 25),
                    date = LocalDate.of(2026, 12, 2),
                )
            }
        }

    @Test
    fun gate() =
        paparazzi.snapshot {
            framed("The gate", "Out of time? Do a habit first") {
                HabitChallengeScreen(
                    challenge = HabitChallenge(pushUps, doneToday = 13),
                    progress = TaskProgress(count = 13, target = 20),
                    rewardMinutes = 15,
                    bankedMinutes = 25,
                    isEarning = false,
                    canSwitch = true,
                    onStep = {},
                    onAnotherHabit = {},
                    onUnlockApp = {},
                    onUseBankedTime = {},
                    onExitChallenge = {},
                )
            }
        }

    @Test
    fun timeBank() =
        paparazzi.snapshot {
            framed("Time bank", "Habits earn minutes, apps spend them", dark = true) {
                MainScreen(
                    state = dashboardState(),
                    onAppsClick = {},
                    onAppLimitClick = {},
                    onBatteryOptimizationClick = {},
                    onTurnBackOn = {},
                    onAboutClick = {},
                )
            }
        }

    @Test
    fun anyHabit() =
        paparazzi.snapshot {
            framed("Any habit", "Count it or tick it, it counts") {
                HabitEditorScreen(
                    form =
                        HabitForm(
                            id = "habit:push-ups",
                            name = "💪 Push-ups",
                            tag = "Body",
                            color = "#E64A19",
                            text = "One push-up, one tap",
                            target = "20",
                            rewardMinutes = 15,
                        ),
                    onChange = {},
                    onSave = {},
                    onDelete = {},
                    onClose = {},
                    tags = listOf("Adhkar", "Prayers", "Reading"),
                )
            }
        }

    @Test
    fun howOften() =
        paparazzi.snapshot {
            framed("Must or bonus", "Every day, set days, or a few a week") {
                HabitEditorScreen(
                    form =
                        HabitForm(
                            id = "habit:qiyam",
                            name = "🌙 Qiyam",
                            tag = "Prayers",
                            color = "#5E35B1",
                            isCounter = false,
                            text = "Two rakaat before Fajr",
                            howOften = HowOften.WEEKDAYS,
                            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY),
                            isBonus = true,
                            rewardMinutes = 20,
                        ),
                    onChange = {},
                    onSave = {},
                    onDelete = {},
                    onClose = {},
                    tags = listOf("Adhkar", "Prayers", "Reading"),
                    // Down to how often, past the name, tag, color and how it's done.
                    scrollState = rememberScrollState(with(LocalDensity.current) { EDITOR_SCROLL.roundToPx() }),
                )
            }
        }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun paidBack() =
        paparazzi.snapshot {
            framed("Owed minutes", "A missed must is paid back first", dark = true) { shownHeight ->
                Box(Modifier.fillMaxSize()) {
                    HabitChallengeScreen(
                        challenge = HabitChallenge(pushUps, doneToday = 20),
                        progress = TaskProgress(count = 20, target = 20),
                        rewardMinutes = 15,
                        bankedMinutes = 0,
                        isEarning = false,
                        canSwitch = true,
                        onStep = {},
                        onAnotherHabit = {},
                        onUnlockApp = {},
                        onUseBankedTime = {},
                        onExitChallenge = {},
                    )
                    inlineSheet(shownHeight) {
                        UnlockSheet(
                            unlockMinutes = 5,
                            onUnlockApp = {},
                            onStayFocusedClick = {},
                            title = stringResource(R.string.habit_challenge_done),
                            message = bankedMessage(minutes = 15, paidBack = 10, gate = true),
                        )
                    }
                }
            }
        }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun running() =
        paparazzi.snapshot {
            framed("Always on", "Know when blocking stops") { shownHeight ->
                Box(Modifier.fillMaxSize()) {
                    MainScreen(
                        state = dashboardState(),
                        onAppsClick = {},
                        onAppLimitClick = {},
                        onBatteryOptimizationClick = {},
                        onTurnBackOn = {},
                        onAboutClick = {},
                    )
                    inlineSheet(shownHeight) {
                        AboutSheet(
                            versionName = "1.6.0",
                            permissions =
                                PermissionsState(
                                    accessibilityPermission = true,
                                    accessibilityRunning = false,
                                    usageStatsPermission = true,
                                    batteryOptimizationExemption = true,
                                    systemAlertWindow = true,
                                ),
                            onCheckClick = {},
                            onOriginalClick = {},
                            onDismiss = {},
                        )
                    }
                }
            }
        }

    @Test
    fun habitPage() =
        paparazzi.snapshot {
            framed("Every habit", "See where it slips") {
                HabitPageScreen(report = ReportSamples.page(ReportSamples.read), onEdit = {}, onClose = {})
            }
        }

    @Test
    fun bossFight() =
        paparazzi.snapshot {
            framed("Boss fights", "Every habit is a hit") {
                BossScreen(page = BossSamples.page, picture = null, onPickPicture = {}, onPickBoss = {}, onClose = {})
            }
        }

    @Test
    fun bossDraft() =
        paparazzi.snapshot {
            framed("Pick your fight", "Short or long, easy or hard", dark = true) {
                BossDraftScreen(state = BossSamples.draft, pictures = emptyMap(), onDays = { _, _ -> }, onPick = {}, onClose = {})
            }
        }

    @Test
    fun shop() =
        paparazzi.snapshot {
            framed("The shop", "Coins buy treats and passes") {
                ShopScreen(state = BossSamples.shop, onBuyPass = { _, _ -> }, onBuyTreat = {}, onSaveMenu = {}, onClose = {})
            }
        }

    @Test
    fun records() =
        paparazzi.snapshot {
            framed("Records", "Badges to earn, weeks to beat", dark = true) {
                BrainReportScreen(
                    state = ReportSamples.report(ReportSpan.WEEK, ReportSamples.today, hasNext = false),
                    onSpan = {},
                    onPrevious = {},
                    onNext = {},
                    onClose = {},
                    records = ReportSamples.records,
                )
            }
        }

    @Test
    fun review() =
        paparazzi.snapshot {
            framed("Thursday review", "Your week, and one habit to rescue") {
                ReviewScreen(review = ReportSamples.review, onFix = { _, _, _ -> }, onOpenHabit = {}, onClose = {})
            }
        }

    @Test
    fun ramadan() =
        paparazzi.snapshot {
            framed("Ramadan", "Its own habits, and coins count twice", dark = true) {
                val ramadan = Ramadan.of(1448)
                TodayScreen(
                    state = dashboardState(),
                    habits = todayHabits.copy(ramadan = RamadanState(ramadan, today = ramadan.first + 22, isPackAdded = true)),
                    onReportClick = {},
                    boss = BossSamples.fighting,
                    onEarnTimeClick = {},
                    onAppsClick = {},
                    onTurnBackOn = {},
                    onBatteryOptimizationClick = {},
                    onBackgroundPopupsClick = {},
                    isReviewReady = true,
                    date = LocalDate.ofEpochDay(ramadan.first + 22),
                )
            }
        }

    @Test
    fun trophies() =
        paparazzi.snapshot {
            framed("Trophies", "Every boss you beat") {
                TrophiesScreen(trophies = BossSamples.trophies, pictures = emptyMap(), onClose = {})
            }
        }

    // A strip of home screen with the widgets: habits to tick, habit health, and the time bank.
    @Test
    fun widgets() {
        // A fresh render session, as RemoteViews refuses the first one's AppCompat ImageViews; cropped afterwards.
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5)
        val context = paparazzi.context

        fun px(dp: Int) = (dp * context.resources.displayMetrics.density).roundToInt()
        val screen =
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0C6B78.toInt(), 0xFF07343B.toInt()))
                setPadding(px(16), px(24), px(16), px(16))
            }
        val habits = LinearLayout(context)
        listOf(
            HabitWidgetState("a", "📿 سبحان الله وبحمده", "#039BE5", 0.78f, isDone = true),
            HabitWidgetState("b", "💪 Push-ups", "#E64A19", 0.55f, isDone = false, health = HabitHealth.SLIPPING),
            HabitWidgetState("c", "الفجر 🕌", "#388E3C", 0.9f, isDone = true, health = HabitHealth.THRIVING),
            HabitWidgetState("d", "📖 الورد الأول", "#388E3C", 0.35f, isDone = false, health = HabitHealth.BEHIND),
        ).forEach { state ->
            habits.addView(
                habitWidgetViews(context, state).apply(context, habits),
                LinearLayout.LayoutParams(px(76), px(84)).apply { setMargins(0, 0, px(8), px(8)) },
            )
        }
        screen.addView(habits)
        val row = LinearLayout(context)
        val health =
            HealthWidgetState(
                done = 7,
                due = 16,
                needsYou =
                    listOf(
                        NeedsYou("📖 الورد الأول", HabitHealth.BEHIND),
                        NeedsYou("💪 Push-ups", HabitHealth.SLIPPING),
                        NeedsYou("🦵 Squats", HabitHealth.STEADY),
                    ),
                boss = WidgetBoss("Walter", 70),
            )
        row.addView(
            healthWidgetViews(context, health).apply(context, row),
            LinearLayout.LayoutParams(px(160), px(168)).apply { setMargins(0, 0, px(8), 0) },
        )
        row.addView(
            timeBankWidgetViews(context, 25).apply(context, row),
            LinearLayout.LayoutParams(px(160), px(84)),
        )
        screen.addView(row)
        paparazzi.snapshot(screen)
    }

    // A sheet open over the screen, ending where the picture does rather than off its edge.
    @Composable
    private fun inlineSheet(
        shownHeight: Dp,
        sheet: @Composable () -> Unit,
    ) {
        Box(Modifier.fillMaxWidth().height(shownHeight)) {
            CompositionLocalProvider(LocalInlineSheets provides true, content = sheet)
        }
    }

    private val pushUps =
        Habit(id = "habit:push-ups", name = "💪 Push-ups", task = HabitTask.Counter("Push-ups", 20), rewardMinutes = 15)

    private fun group(
        tag: String,
        color: String,
        vararg habits: Triple<String, Boolean, Float>,
    ) = HabitGroup(
        tag,
        habits.mapIndexed { index, (name, isDone, score) ->
            HabitTile(
                "$tag$index",
                name,
                color,
                score,
                isDone,
                10,
                health =
                    when {
                        score >= 0.8f -> HabitHealth.THRIVING
                        score < 0.25f -> HabitHealth.BEHIND
                        score < 0.4f -> HabitHealth.SLIPPING
                        else -> HabitHealth.STEADY
                    },
                streak = if (isDone) (score * 20).roundToInt() else 0,
            )
        },
    )

    private val todayGroups =
        listOf(
            group(
                "Adhkar",
                "#039BE5",
                Triple("📿 سبحان الله وبحمده", true, 0.8f),
                Triple("📿 أستغفر الله العظيم", false, 0.45f),
                Triple("📿 الصلاة على النبي", true, 0.6f),
            ),
            group(
                "Body",
                "#E64A19",
                Triple("💪 Push-ups", true, 0.55f),
                Triple("🦵 Squats", false, 0.3f),
                Triple("🚶 10k steps", false, 0.4f),
                Triple("💧 Water", true, 0.7f),
            ),
            group(
                "Prayers",
                "#388E3C",
                Triple("الفجر 🕌", true, 0.9f),
                Triple("الظهر 🕌", true, 0.85f),
                Triple("العصر 🕌", false, 0.8f),
                Triple("المغرب 🕌", false, 0.9f),
                Triple("العشاء 🕌", false, 0.75f),
            ),
            group("Reading", "#5E35B1", Triple("📖 الورد الأول", false, 0.35f), Triple("📚 20 pages", false, 0.2f)),
        )

    private val todayHabits =
        TodayHabits(
            groups = todayGroups,
            doneCount = 7,
            totalCount = 16,
            earnedMinutes = 80,
            strength = 0.61f,
            needsYou =
                todayGroups.flatMap {
                    it.tiles
                }.filter { !it.isDone && it.health in setOf(HabitHealth.BEHIND, HabitHealth.SLIPPING) }.sortedBy { it.score },
            brain = Brain(xp = 62_400, perfectDays = 3),
        )

    private fun dashboardState(): MainScreenState {
        val apps =
            listOf(
                Triple(InstalledApp("Instagram", "com.instagram.android", ColorDrawable(0xFFC13584.toInt())), 12L, 30L),
                Triple(InstalledApp("YouTube", "com.google.android.youtube", ColorDrawable(0xFFBD100C.toInt())), 15L, 15L),
                Triple(InstalledApp("Reddit", "com.reddit.frontpage", ColorDrawable(0xFFB45309.toInt())), 44L, 45L),
            )
        return MainScreenState(
            status = DashboardStatus.Active(usedMinutes = 71, allowedMinutes = 90),
            blockedApps = apps.map { it.first },
            appsToday =
                apps.mapIndexed { index, (app, used, allowed) ->
                    AppToday(
                        app = app,
                        limit = AppLimit(if (index == 2) 30 else allowed.toInt()),
                        usedMinutes = used,
                        allowedMinutes = allowed,
                        unlocks = if (index == 2) 1 else 0,
                        nextLimit = if (index == 0) AppLimit(20) else null,
                    )
                },
            bankedMinutes = 25,
        )
    }

    private val captionStyle = TextStyle(fontFamily = SoraFontFamily, fontWeight = FontWeight.SemiBold)

    // A caption over the screen, in a phone frame that runs off the bottom edge.
    @Composable
    private fun framed(
        eyebrow: String,
        headline: String,
        dark: Boolean = false,
        screen: @Composable (shownHeight: Dp) -> Unit,
    ) {
        // The gate's entrance animation and sheets skip straight to their end in inspection mode.
        CompositionLocalProvider(LocalInspectionMode provides true, LocalAppName provides { BossSamples.appNames[it] ?: it }) {
            PlugBrainTheme(dynamicColor = false, darkTheme = false) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val phoneWidth = maxWidth
                    val frameWidth = phoneWidth * FRAME_SHARE
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color(0xFF07343B), Color(0xFF021A1F))))
                                .padding(top = 40.dp),
                    ) {
                        Text(
                            text = eyebrow.uppercase(),
                            style = captionStyle.copy(fontSize = 13.sp, letterSpacing = 0.12.em),
                            color = Primary300,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = headline,
                            style = captionStyle.copy(fontSize = 26.sp, lineHeight = 32.sp),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 28.dp),
                        )
                        Spacer(Modifier.height(28.dp))
                        val bezel = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp)
                        Box(
                            modifier =
                                Modifier
                                    .width(frameWidth)
                                    .weight(1f)
                                    .clip(bezel)
                                    .background(Color(0xFF0A1414))
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), bezel)
                                    .padding(start = 8.dp, top = 8.dp, end = 8.dp),
                        ) {
                            BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))) {
                                val scale = (frameWidth - 16.dp) / phoneWidth
                                // How much of the phone shows above the picture's edge: where a sheet ends.
                                val shownHeight = maxHeight / scale
                                // The screen keeps its real phone size and is scaled down to fit the frame.
                                Box(
                                    modifier =
                                        Modifier
                                            .wrapContentSize(Alignment.TopCenter, unbounded = true)
                                            .requiredSize(phoneWidth, phoneWidth * PHONE_ASPECT)
                                            .graphicsLayer {
                                                scaleX = scale
                                                scaleY = scale
                                                transformOrigin = TransformOrigin(0.5f, 0f)
                                            },
                                ) {
                                    PlugBrainTheme(dynamicColor = false, darkTheme = dark) { screen(shownHeight) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
