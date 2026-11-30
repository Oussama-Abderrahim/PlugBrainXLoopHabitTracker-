package app.plugbrain.android.ui.habits.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.tracker.LoopCsvExport
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.util.Clock
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Days shown for each habit, today last, as in Loop's list on a phone. */
const val VISIBLE_DAYS = 4

/** The Habits tab: the last [VISIBLE_DAYS] of each habit, and the import of Loop's export. */
data class HabitsState(
  val days: List<Long>,
  val rows: List<HabitRow>,
)

/** One habit in the list: its Loop color, its score from 0 to 1, and its check mark on each of the days. */
data class HabitRow(
  val id: String,
  val name: String,
  val color: String,
  val score: Float,
  val isNumerical: Boolean,
  val values: List<Int?>,
)

internal fun habitsState(tracker: Tracker, today: Long): HabitsState {
  val days = (VISIBLE_DAYS - 1 downTo 0).map { today - it }
  val rows = tracker.activeHabits.map { habit ->
    HabitRow(
      id = habit.id,
      name = habit.name,
      color = habit.color,
      score = tracker.score(habit.id, today).toFloat(),
      isNumerical = habit.isNumerical,
      values = days.map { tracker.value(habit.id, it) },
    )
  }
  return HabitsState(days, rows)
}

class HabitsViewModel(
  private val ticks: HabitTicks,
  private val repository: TrackerRepository,
  private val clock: Clock,
  private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
  val state: StateFlow<HabitsState?> = repository.tracker
    .map { habitsState(it, epochDay(clock.now())) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** A tap on one day of a habit, as in Loop: unknown, then done, then not done. A gate habit done today earns its reward. */
  fun toggle(habitId: String, day: Long) {
    viewModelScope.launch { ticks.toggle(habitId, day) }
  }

  /**
   * Replaces the tracker with the zip of Loop's "Export as CSV" from [open], then calls [onResult]
   * with how many habits came in, or null when the file isn't Loop's export.
   */
  fun import(open: () -> InputStream, onResult: (Int?) -> Unit) {
    viewModelScope.launch {
      val imported = try {
        withContext(io) { open().use(LoopCsvExport::read) }
      } catch (e: IOException) {
        Timber.w(e, "Couldn't read the file")
        null
      } catch (e: IllegalArgumentException) {
        Timber.w(e, "Not a Loop export")
        null
      }
      imported?.let { tracker -> repository.update { tracker } }
      onResult(imported?.activeHabits?.size)
    }
  }
}
