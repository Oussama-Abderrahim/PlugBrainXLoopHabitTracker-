package app.plugbrain.android.ui.report

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.boss.Record
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.stats.BrainReport
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.habits.stats.reportPeriod
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * A report, and whether there's one before it (from the first check mark) and after it (up to
 * today's), with the one before it, [previous], to tell whether this one is ahead.
 */
data class ReportState(
  val report: BrainReport,
  val hasPrevious: Boolean,
  val hasNext: Boolean,
  val previous: BrainReport? = null,
)

/** The records: the achievements, and this week or month, or one before it. */
class BrainReportViewModel(
  tracker: TrackerRepository,
  private val journal: suspend () -> List<JournalEntry>,
  blockedApps: Flow<Set<String>>,
  private val clock: Clock,
  private val compute: CoroutineDispatcher = Dispatchers.Default,
  records: Flow<List<Record>> = flowOf(emptyList()),
) : ViewModel() {
  /** The achievements, each with its tier. */
  val records: StateFlow<List<Record>> = records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  private val span = MutableStateFlow(ReportSpan.WEEK)

  // A day in the period shown.
  private val day = MutableStateFlow(clock.today())

  val state: StateFlow<ReportState?> = combine(tracker.tracker, span, day, blockedApps) { checks, span, day, blocked ->
    stateOf(checks, span, day, blocked)
  }
    .flowOn(compute)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Shows the [span] holding the day shown now, or today's. */
  fun show(span: ReportSpan) {
    this.span.value = span
  }

  fun previous() {
    day.update { reportPeriod(span.value, it, firstDayOfWeek()).first - 1 }
  }

  fun next() {
    day.update { minOf(reportPeriod(span.value, it, firstDayOfWeek()).last + 1, clock.today()) }
  }

  private suspend fun stateOf(tracker: Tracker, span: ReportSpan, day: Long, blocked: Set<String>): ReportState? {
    val today = clock.today()
    val entries = journal()
    val report = BrainReport.of(tracker, span, day.coerceAtMost(today), today, entries, blocked, firstDayOfWeek()) ?: return null
    val first = tracker.entries.values.mapNotNull { it.keys.minOrNull() }.minOrNull()
    val hasPrevious = first != null && first < report.days.first
    val previous = if (hasPrevious) BrainReport.of(tracker, span, report.days.first - 1, today, entries, blocked, firstDayOfWeek()) else null
    return ReportState(report, hasPrevious, hasNext = !report.isCurrent, previous = previous)
  }
}
