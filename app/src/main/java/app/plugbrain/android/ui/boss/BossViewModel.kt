package app.plugbrain.android.ui.boss

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.repository.TrackerRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** The fight's page: where the game stands, and the habits' [names] to tell each hit by. */
data class BossPage(
  val status: BossStatus,
  val names: Map<String, String>,
)

/** The fight's page, following every tick. */
class BossViewModel(
  boss: BossRepository,
  tracker: TrackerRepository,
) : ViewModel() {
  val page: StateFlow<BossPage?> = combine(boss.status, tracker.tracker) { status, checks ->
    BossPage(status, checks.habits.associate { it.id to it.name.trim() })
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), null)

  private companion object {
    const val SUBSCRIBED_MILLIS = 5_000L
  }
}
