package app.plugbrain.android.ui.boss.draft

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.boss.Draft
import app.plugbrain.android.habits.boss.Ladder
import app.plugbrain.android.habits.boss.Offer
import app.plugbrain.android.repository.BossRepository
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.shop.PassChoice
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/** A boss on offer, for a fight of [days], which gives it [health]. */
data class DraftOffer(
  val offer: Offer,
  val days: Int,
  val health: Long,
) {
  val prize: Int get() = offer.prize(days)
}

/**
 * The draft: the [offers], the [lengths] a fight can have, [toSaturday] among them, and the player's
 * ladder and coins. The [apps] blocked can be wagered on the fight: the one picked, [wager], is
 * closed all the next day if it's lost.
 */
data class DraftState(
  val offers: List<DraftOffer>,
  val lengths: List<Int>,
  val toSaturday: Int,
  val ladder: Ladder,
  val coins: Int,
  val apps: List<PassChoice> = emptyList(),
  val wager: String? = null,
)

/**
 * The draft between two fights: a fight over is settled first, then the day's offers, each for a
 * week by default. With a fight on there's nothing to pick ([isFightOn]).
 */
class BossDraftViewModel(
  private val boss: BossRepository,
  private val clock: Clock,
  private val blockedApps: Flow<List<PassChoice>> = flowOf(emptyList()),
) : ViewModel() {
  private val _state = MutableStateFlow<DraftState?>(null)
  val state: StateFlow<DraftState?> = _state

  private val _isFightOn = MutableStateFlow(false)
  val isFightOn: StateFlow<Boolean> = _isFightOn

  init {
    viewModelScope.launch {
      boss.settle()
      val status = boss.status.first()
      if (status is BossStatus.Fighting) {
        _isFightOn.value = true
        return@launch
      }
      val today = clock.today()
      val offers = boss.offers().map { DraftOffer(it, DEFAULT_DAYS, boss.healthFor(it, DEFAULT_DAYS)) }
      _state.value = DraftState(offers, Draft.lengths(today), Draft.daysToSaturday(today), status.ladder, status.coins, blockedApps.first())
    }
  }

  /** Wagers [packageName] on the fight to pick, or nothing when null. */
  fun setWager(packageName: String?) {
    _state.value = _state.value?.copy(wager = packageName)
  }

  /** Sets the offer at [index] to a fight of [days]. */
  fun setDays(index: Int, days: Int) {
    viewModelScope.launch {
      val offer = _state.value?.offers?.getOrNull(index) ?: return@launch
      val changed = offer.copy(days = days, health = boss.healthFor(offer.offer, days))
      _state.value = _state.value?.let { state -> state.copy(offers = state.offers.mapIndexed { i, other -> if (i == index) changed else other }) }
    }
  }

  /** Starts the fight against the offer at [index], then calls [onPicked]. */
  fun pick(index: Int, onPicked: () -> Unit) {
    viewModelScope.launch {
      val offer = _state.value?.offers?.getOrNull(index) ?: return@launch
      boss.pick(offer.offer, offer.days, _state.value?.wager)
      onPicked()
    }
  }

  private companion object {
    const val DEFAULT_DAYS = 7
  }
}
