package app.plugbrain.android.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.stats.Fix
import app.plugbrain.android.habits.stats.WeeklyReview
import app.plugbrain.android.repository.ReviewRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A change made from the review: [fix] to [habitId]. */
data class FixMade(val habitId: String, val name: String, val fix: Fix)

/** The weekly review on screen: the latest, or the one of a Thursday asked for; opening it marks it read. */
class ReviewViewModel(
  private val reviews: ReviewRepository,
  compute: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
  private val thursday = MutableStateFlow<Long?>(null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val review: StateFlow<WeeklyReview?> = thursday.filterNotNull()
    .flatMapLatest { reviews.review(it) }
    .flowOn(compute)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), null)

  private val _made = MutableStateFlow<FixMade?>(null)

  /** The change made from this review, once one was. */
  val made: StateFlow<FixMade?> = _made

  /** Shows the review of [day], a Thursday, or the latest for null, and marks it read. */
  fun load(day: Long?) {
    val shown = day ?: reviews.latest()
    thursday.value = shown
    viewModelScope.launch { reviews.open(shown) }
  }

  /** Makes the review's suggested [fix] to [habitId], once the user asked. */
  fun apply(habitId: String, name: String, fix: Fix) {
    viewModelScope.launch {
      reviews.apply(habitId, fix)
      _made.value = FixMade(habitId, name, fix)
    }
  }

  private companion object {
    const val SUBSCRIBED_MILLIS = 5_000L
  }
}
