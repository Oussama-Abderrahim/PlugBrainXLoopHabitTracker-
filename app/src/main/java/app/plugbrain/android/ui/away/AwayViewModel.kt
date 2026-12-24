package app.plugbrain.android.ui.away

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.repository.AwayRepository
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The days away, to set, take off, or end by coming back. */
class AwayViewModel(
  private val away: AwayRepository,
  private val clock: Clock,
) : ViewModel() {
  /** The stretches away, oldest first. */
  val stretches: StateFlow<List<LongRange>> = away.stretches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), emptyList())

  private val _refused = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

  /** Days refused, too far back or too many, to tell once. */
  val refused: SharedFlow<Unit> = _refused

  fun today(): Long = clock.today()

  fun set(days: LongRange) {
    viewModelScope.launch { if (!away.set(days)) _refused.emit(Unit) }
  }

  fun remove(days: LongRange) {
    viewModelScope.launch { away.remove(days) }
  }

  fun back() {
    viewModelScope.launch { away.back() }
  }

  private companion object {
    const val SUBSCRIBED_MILLIS = 5_000L
  }
}
