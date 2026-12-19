package app.plugbrain.android.ui.trophies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.repository.BossRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The trophy wall: every boss and raid beaten, the newest first. */
data class Trophies(val wins: List<FightResult>) {
  val bosses: Int get() = wins.count { !it.isRaid }
  val titans: Int get() = wins.count { !it.isRaid && it.difficulty == Difficulty.TITAN }
  val raids: Int get() = wins.count { it.isRaid }
}

class TrophiesViewModel(boss: BossRepository) : ViewModel() {
  val trophies: StateFlow<Trophies?> = boss.results
    .map { results -> Trophies(results.filter { it.won }.sortedByDescending { it.day }) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), null)

  private companion object {
    const val SUBSCRIBED_MILLIS = 5_000L
  }
}
