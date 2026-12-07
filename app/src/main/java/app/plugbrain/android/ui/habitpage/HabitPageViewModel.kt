package app.plugbrain.android.ui.habitpage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.stats.HabitReport
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the habit page shows: nothing yet, the habit, or nothing more, once it's deleted. */
sealed interface HabitPage {
  data object Loading : HabitPage

  data class Shown(val report: HabitReport) : HabitPage

  data object Gone : HabitPage
}

/** One habit's page: its [HabitReport], kept up to date as it's ticked or edited. */
class HabitPageViewModel(
  private val tracker: TrackerRepository,
  private val journal: suspend () -> List<JournalEntry>,
  private val clock: Clock,
  private val compute: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
  private val habitId = MutableStateFlow<String?>(null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val page: StateFlow<HabitPage> = habitId.filterNotNull()
    .flatMapLatest { id ->
      tracker.tracker.map { checks ->
        HabitReport.of(checks, id, clock.today(), journal(), firstDayOfWeek())?.let(HabitPage::Shown) ?: HabitPage.Gone
      }
    }
    // The strength and streak go through the whole history.
    .flowOn(compute)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitPage.Loading)

  fun load(id: String) {
    habitId.value = id
  }
}
