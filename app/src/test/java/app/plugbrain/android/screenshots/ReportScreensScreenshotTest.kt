package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.boss.Badge
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Record
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.stats.BrainReport
import app.plugbrain.android.habits.stats.HabitReport
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.habits.stats.WeeklyReview
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import app.plugbrain.android.ui.habitpage.HabitPageScreen
import app.plugbrain.android.ui.report.BrainReportScreen
import app.plugbrain.android.ui.report.ReportState
import app.plugbrain.android.ui.theme.PlugBrainTheme
import org.junit.Rule
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

/** Made-up check marks and journal for the habit page and the Brain report: never anyone's real history. */
internal object ReportSamples {
    val today: Long = LocalDate.parse("2026-12-09").toEpochDay()

    private fun habit(
        name: String,
        color: String,
        category: String = "",
        times: Int = 1,
        perDays: Int = 1,
    ) = LoopHabit(
        name = name,
        type = LoopHabit.Type.YES_NO,
        color = color,
        category = category,
        frequencyNumerator = times,
        frequencyDenominator = perDays,
    )

    val read = habit("📖 Read 10 pages", "#00897B", "Mind")
    val walk = habit("🚶 Walk", "#F57C00", "Body")
    val stretch = habit("🧘 Stretch", "#7B1FA2", "Body")
    val call = habit("📞 Call family", "#1976D2", times = 1, perDays = 7)

    private fun dayOfWeek(day: Long) = LocalDate.ofEpochDay(day).dayOfWeek

    /** Four habits over 120 days: one kept but on Fridays, one fading, one coming back, a weekly one. */
    val tracker: Tracker =
        Tracker(listOf(read, walk, stretch, call))
            .withHabit(stretch, HabitSetup(HabitTask.Confirm("Stretch"), isBonus = true))
            .let { tracker ->
                (today - 120..today).fold(tracker) { checks, day ->
                    val ago = today - day
                    var next = checks
                    if (dayOfWeek(day) != DayOfWeek.FRIDAY || ago % 3 == 0L) next = next.withValue(read.id, day, Checkmark.YES_MANUAL)
                    if (ago == 40L) next = next.withValue(read.id, day, Checkmark.SKIP)
                    if (ago > 25 || ago % 4 == 0L) next = next.withValue(walk.id, day, Checkmark.YES_MANUAL)
                    if (ago < 30 && ago % 3 != 1L) next = next.withValue(stretch.id, day, Checkmark.YES_MANUAL)
                    if (dayOfWeek(day) == DayOfWeek.SUNDAY && ago != 21L) next = next.withValue(call.id, day, Checkmark.YES_MANUAL)
                    next
                }
            }

    val journal: List<JournalEntry> =
        (today - 16..today).flatMap { day ->
            listOf(
                JournalEntry(0, day, JournalEvent.TICK.code, habit = read.id, value = 10),
                JournalEntry(0, day, JournalEvent.BANK_DEPOSIT.code, value = 25),
                JournalEntry(0, day, JournalEvent.BANK_SPENT.code, value = 15),
                JournalEntry(0, day, JournalEvent.GATE_SHOWN.code, value = 2),
                JournalEntry(0, day, JournalEvent.GATE_UNLOCKED.code, value = 10),
                JournalEntry(0, day, JournalEvent.APP_TIME.code, app = "com.video", value = 2400 + day % 5 * 300),
                JournalEntry(0, day, JournalEvent.SCREEN_TIME.code, value = 11_000 + day % 3 * 900),
            ) + (if (day % 4 == 0L) listOf(JournalEntry(0, day, JournalEvent.GATE_LEFT.code)) else emptyList()) +
                // A missed read every third day, one in three of them done in time after all.
                if (day % 3 == 0L) {
                    listOfNotNull(
                        JournalEntry(0, day, JournalEvent.HABIT_MISSED.code, habit = read.id, value = 10),
                        JournalEntry(0, day, JournalEvent.MISS_EXCUSED.code, habit = read.id, value = 10, detail = "in_time")
                            .takeIf { day % 9 == 0L },
                    )
                } else {
                    emptyList()
                }
        }

    fun page(habit: LoopHabit): HabitReport = HabitReport.of(tracker, habit.id, today, journal)!!

    fun report(
        span: ReportSpan,
        day: Long,
        hasNext: Boolean,
    ): ReportState {
        val report = BrainReport.of(tracker, span, day, today, journal, setOf("com.video"))!!
        return ReportState(
            report,
            hasPrevious = true,
            hasNext = hasNext,
            previous = BrainReport.of(tracker, span, report.days.first - 1, today, journal, setOf("com.video")),
        )
    }

    // The samples' today is a Wednesday: the last review is the Thursday before, 3 December.
    private val thursday = today - 6

    /** The Thursday review of the week to 3 December, with a boss beaten and one escaped. */
    val review: WeeklyReview by lazy {
        WeeklyReview.of(
            tracker = tracker,
            thursday = thursday,
            today = today,
            journal = journal,
            blockedApps = setOf("com.video"),
            results =
                listOf(
                    FightResult("walter", Difficulty.CHAMPION, won = true, day = thursday - 2, coins = 210),
                    FightResult("renne", Difficulty.MINION, won = false, day = thursday, coins = -30),
                ),
        )!!
    }

    /** A player two months in: some badges earned, others on the way. */
    val records =
        listOf(
            Record(Badge.SLAYER, 12),
            Record(Badge.TITAN_HUNTER, 1),
            Record(Badge.RAIDER, 0),
            Record(Badge.COMEBACK, 3),
            Record(Badge.CLEAN_FINISH, 4),
            Record(Badge.WEAK_SPOT, 214),
            Record(Badge.PERFECTIONIST, 17),
            Record(Badge.UNBROKEN, 112),
            Record(Badge.SAVED_BY_THE_SHIELD, 6),
            Record(Badge.SAVER, 640),
            Record(Badge.ON_THE_UP, 1),
            Record(Badge.NO_DEBT, 5),
        )
}

class ReportScreensScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val readPage = ReportSamples.page(ReportSamples.read)

    @Test
    fun habitPageTest() {
        paparazzi.snapshotWithLargeFont { habitPage(readPage) }
    }

    // Tall enough for the whole page.
    @Test
    fun habitPageWholeDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3700))
        paparazzi.snapshot { habitPage(readPage, darkTheme = true) }
    }

    @Test
    fun habitPageWeeklyTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3000))
        paparazzi.snapshot { habitPage(ReportSamples.page(ReportSamples.call)) }
    }

    @Test
    fun brainReportTest() {
        paparazzi.snapshotWithLargeFont { brainReport(ReportSamples.report(ReportSpan.WEEK, ReportSamples.today - 7, hasNext = true)) }
    }

    @Test
    fun recordsTest() {
        paparazzi.snapshotWithLargeFont {
            brainReport(ReportSamples.report(ReportSpan.WEEK, ReportSamples.today, hasNext = false), records = ReportSamples.records)
        }
    }

    @Test
    fun recordsWholeDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 4000))
        paparazzi.snapshot {
            brainReport(
                ReportSamples.report(ReportSpan.WEEK, ReportSamples.today, hasNext = false),
                darkTheme = true,
                records = ReportSamples.records,
            )
        }
    }

    @Test
    fun brainReportWholeDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3200))
        paparazzi.snapshot { brainReport(ReportSamples.report(ReportSpan.MONTH, ReportSamples.today, hasNext = false), darkTheme = true) }
    }

    @Composable
    private fun habitPage(
        report: HabitReport,
        darkTheme: Boolean = false,
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            HabitPageScreen(report = report, onEdit = {}, onClose = {})
        }
    }

    @Composable
    private fun brainReport(
        state: ReportState,
        darkTheme: Boolean = false,
        records: List<Record> = emptyList(),
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            BrainReportScreen(state = state, onSpan = {}, onPrevious = {}, onNext = {}, onClose = {}, records = records)
        }
    }
}
