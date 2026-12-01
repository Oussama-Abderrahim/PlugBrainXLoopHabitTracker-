package app.plugbrain.android.ui.habits.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.timeOfDay
import app.plugbrain.android.habits.tracker.LoopCsvExport
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.mergedWith
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.util.Clock
import java.io.IOException
import java.io.InputStream
import java.time.LocalTime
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

/**
 * One habit in the list: its Loop color, its score from 0 to 1, and its check mark on each of the
 * days. Then how it's done: [counterTarget] taps on the counter, or null when it's ticked once done;
 * what it earns; and its time of day, outside which [isClosedNow] it can't be ticked today.
 */
data class HabitRow(
  val id: String,
  val name: String,
  val color: String,
  val score: Float,
  val isNumerical: Boolean,
  val values: List<Int?>,
  val counterTarget: Int? = null,
  val rewardMinutes: Int = 0,
  val window: TimeWindow? = null,
  val isClosedNow: Boolean = false,
)

internal fun habitsState(tracker: Tracker, today: Long, time: LocalTime): HabitsState {
  val days = (VISIBLE_DAYS - 1 downTo 0).map { today - it }
  val setups = tracker.toHabits().associateBy { it.id }
  val rows = tracker.activeHabits.map { habit ->
    val setup = setups[habit.id]
    HabitRow(
      id = habit.id,
      name = habit.name,
      color = habit.color,
      score = tracker.score(habit.id, today).toFloat(),
      isNumerical = habit.isNumerical,
      values = days.map { tracker.value(habit.id, it) },
      counterTarget = (setup?.task as? HabitTask.Counter)?.target,
      rewardMinutes = setup?.rewardMinutes ?: 0,
      window = setup?.window,
      isClosedNow = setup?.isInWindow(time) == false,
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
    .map { tracker ->
      val now = clock.now()
      habitsState(tracker, epochDay(now), timeOfDay(now))
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** A tap on one day of a habit, as in Loop: unknown, then done, then not done. A gate habit done today earns its reward. */
  fun toggle(habitId: String, day: Long) {
    viewModelScope.launch { ticks.toggle(habitId, day) }
  }

  /**
   * Brings in the zip of Loop's "Export as CSV" from [open], then calls [onResult] with how many
   * habits it has, or null when the file isn't Loop's export. Habits made or set up here stay; see
   * [Tracker.mergedWith].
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
      imported?.let { loop -> repository.update { it.mergedWith(loop) } }
      onResult(imported?.activeHabits?.size)
    }
  }
}
