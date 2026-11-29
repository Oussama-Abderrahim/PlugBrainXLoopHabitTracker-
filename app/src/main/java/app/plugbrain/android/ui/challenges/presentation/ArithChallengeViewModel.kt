package app.plugbrain.android.ui.challenges.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.blocking.DifficultyDecay
import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.datastore.DEFAULT_BLOCK_INTERVAL
import app.plugbrain.android.datastore.decrementProgressiveDifficulty
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.datastore.incrementProgressiveDifficulty
import app.plugbrain.android.datastore.setLastChallengeTime
import app.plugbrain.android.datastore.setLastUnblockTime
import app.plugbrain.android.datastore.updateBlockAppsToggle
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Keeps its name from the math-only days; it now serves habit challenges too.
class ArithChallengeViewModel(
  private val dataStore: DataStore<Preferences>,
  private val challengeSource: ChallengeSource,
  private val clock: Clock,
) : ViewModel() {
  private val _challenge: MutableStateFlow<Challenge?> = MutableStateFlow(null)
  val challenge: StateFlow<Challenge?> = _challenge

  private val _habitProgress: MutableStateFlow<TaskProgress?> = MutableStateFlow(null)

  /** How far the habit task on screen got, or null when the challenge isn't a habit. */
  val habitProgress: StateFlow<TaskProgress?> = _habitProgress

  // How long, in minutes, a correct answer unlocks the apps for.
  val blockInterval: StateFlow<Int> = dataStore.getUserSettings()
    .map { it.blockInterval }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DEFAULT_BLOCK_INTERVAL)

  // Only the first call generates a challenge, so leaving and coming back to the
  // challenge screen neither re-rolls it nor applies the difficulty decay again.
  fun generateChallenge() {
    if (_challenge.value != null) return
    viewModelScope.launch {
      decreaseDifficulty()
      show(challengeSource.nextChallenge())
    }
  }

  /** Swaps the challenge for a new one at the same level, after its answer was pasted (#238). */
  fun replaceChallenge() {
    viewModelScope.launch {
      show(challengeSource.nextChallenge())
    }
  }

  private fun show(challenge: Challenge) {
    _habitProgress.value = (challenge as? HabitChallenge)?.startProgress()
    _challenge.value = challenge
  }

  /**
   * Counts one step of the habit task on screen, from a tap or a volume key. Steps closer together
   * than the task allows are dropped. Each counted step is saved, so leaving halfway keeps it.
   */
  fun stepHabit() {
    val challenge = _challenge.value as? HabitChallenge
    val current = _habitProgress.value
    if (challenge == null || current == null) return
    val next = current.step(clock.now(), challenge.habit.task.minMillisPerStep)
    if (next != current) {
      _habitProgress.value = next
      viewModelScope.launch { challengeSource.saveProgress(challenge, next) }
    }
  }

  suspend fun decreaseDifficulty() {
    val (settings, timestamps) = combine(
      dataStore.getUserSettings(),
      dataStore.getTimestamps(),
    ) { settings, timestamps ->
      settings to timestamps
    }.first()

    val now = clock.now()
    val levels = DifficultyDecay.levelsToDrop(timestamps.lastChallenge, settings.blockInterval, now)
    if (levels > 0) {
      // The floor (the chosen minimal difficulty) is applied inside the DataStore edit.
      dataStore.decrementProgressiveDifficulty(levels)
      dataStore.setLastChallengeTime(now)
    }
  }

  /**
   * Saves the solve, then calls [onUnblocked]. Leave the challenge screen only from there: once it's
   * gone, MathLockService sees the blocked app again and reopens the challenge if it still reads
   * the apps as blocked.
   */
  fun unblockApps(onUnblocked: () -> Unit = {}) {
    viewModelScope.launch {
      val now = clock.now()
      dataStore.updateBlockAppsToggle(false)
      dataStore.setLastChallengeTime(now)
      // Read by MathLockService so an app isn't challenged again on open right after a solve.
      dataStore.setLastUnblockTime(now)
      dataStore.incrementProgressiveDifficulty(challengeSource.maxDifficulty())
      onUnblocked()
    }
  }
}
