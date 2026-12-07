package app.plugbrain.android.screenshots

import androidx.compose.runtime.Composable
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.stats.BrainReport
import app.plugbrain.android.habits.stats.HabitReport
import app.plugbrain.android.habits.stats.ReportSpan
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

// Made-up check marks: never anyone's real history.
private val TODAY = LocalDate.parse("2026-12-09").toEpochDay()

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

private val read = habit("Read 10 pages", "#00897B", "Mind")
private val walk = habit("Walk", "#F57C00", "Body")
private val stretch = habit("Stretch", "#7B1FA2", "Body")
private val call = habit("Call family", "#1976D2", times = 1, perDays = 7)

private fun dayOfWeek(day: Long) = LocalDate.ofEpochDay(day).dayOfWeek

/** Four habits over 120 days: one kept but on Fridays, one fading, one coming back, a weekly one. */
private val sample: Tracker =
    Tracker(listOf(read, walk, stretch, call))
        .withHabit(stretch, HabitSetup(HabitTask.Confirm("Stretch"), isBonus = true))
        .let { tracker ->
            (TODAY - 120..TODAY).fold(tracker) { checks, day ->
                val ago = TODAY - day
                var next = checks
                if (dayOfWeek(day) != DayOfWeek.FRIDAY || ago % 3 == 0L) next = next.withValue(read.id, day, Checkmark.YES_MANUAL)
                if (ago == 40L) next = next.withValue(read.id, day, Checkmark.SKIP)
                if (ago > 25 || ago % 4 == 0L) next = next.withValue(walk.id, day, Checkmark.YES_MANUAL)
                if (ago < 30 && ago % 3 != 1L) next = next.withValue(stretch.id, day, Checkmark.YES_MANUAL)
                if (dayOfWeek(day) == DayOfWeek.SUNDAY && ago != 21L) next = next.withValue(call.id, day, Checkmark.YES_MANUAL)
                next
            }
        }

private val journal: List<JournalEntry> =
    (TODAY - 16..TODAY).flatMap { day ->
        listOf(
            JournalEntry(0, day, JournalEvent.TICK.code, habit = read.id, value = 10),
            JournalEntry(0, day, JournalEvent.BANK_DEPOSIT.code, value = 25),
            JournalEntry(0, day, JournalEvent.BANK_SPENT.code, value = 15),
            JournalEntry(0, day, JournalEvent.GATE_SHOWN.code, value = 2),
            JournalEntry(0, day, JournalEvent.GATE_UNLOCKED.code, value = 10),
            JournalEntry(0, day, JournalEvent.APP_TIME.code, app = "com.video", value = 2400 + day % 5 * 300),
            JournalEntry(0, day, JournalEvent.SCREEN_TIME.code, value = 11_000 + day % 3 * 900),
        ) + if (day % 4 == 0L) listOf(JournalEntry(0, day, JournalEvent.GATE_LEFT.code)) else emptyList()
    }

class ReportScreensScreenshotTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            environment = paparazziEnvironment(),
            deviceConfig = DeviceConfig.PIXEL_5,
        )

    private val readPage = HabitReport.of(sample, read.id, TODAY, journal)!!

    private fun report(
        span: ReportSpan,
        day: Long,
        hasNext: Boolean,
    ) = ReportState(BrainReport.of(sample, span, day, TODAY, journal, setOf("com.video"))!!, hasPrevious = true, hasNext = hasNext)

    @Test
    fun habitPageTest() {
        paparazzi.snapshotWithLargeFont { habitPage(readPage) }
    }

    // Tall enough for the whole page.
    @Test
    fun habitPageWholeDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3400))
        paparazzi.snapshot { habitPage(readPage, darkTheme = true) }
    }

    @Test
    fun habitPageWeeklyTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3000))
        paparazzi.snapshot { habitPage(HabitReport.of(sample, call.id, TODAY, journal)!!) }
    }

    @Test
    fun brainReportTest() {
        paparazzi.snapshotWithLargeFont { brainReport(report(ReportSpan.WEEK, TODAY - 7, hasNext = true)) }
    }

    @Test
    fun brainReportWholeDarkTest() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_5.copy(screenHeight = 3200))
        paparazzi.snapshot { brainReport(report(ReportSpan.MONTH, TODAY, hasNext = false), darkTheme = true) }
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
    ) {
        PlugBrainTheme(dynamicColor = false, darkTheme = darkTheme) {
            BrainReportScreen(state = state, onSpan = {}, onPrevious = {}, onNext = {}, onClose = {})
        }
    }
}
