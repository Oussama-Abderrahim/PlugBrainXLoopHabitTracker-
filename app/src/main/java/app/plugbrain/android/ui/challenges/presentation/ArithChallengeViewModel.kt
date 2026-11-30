package app.plugbrain.android.ui.challenges.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.blocking.DifficultyDecay
import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.datastore.decrementProgressiveDifficulty
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.datastore.incrementProgressiveDifficulty
import app.plugbrain.android.datastore.setLastChallengeTime
import app.plugbrain.android.datastore.setLastUnblockTime
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.Job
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
  private val timeBank: TimeBankAccess,
) : ViewModel() {
  private val _challenge: MutableStateFlow<Challenge?> = MutableStateFlow(null)
  val challenge: StateFlow<Challenge?> = _challenge

  private val _habitProgress: MutableStateFlow<TaskProgress?> = MutableStateFlow(null)

  /** How far the habit task on screen got, or null when the challenge isn't a habit. */
  val habitProgress: StateFlow<TaskProgress?> = _habitProgress

  private val alternative: MutableStateFlow<Challenge?> = MutableStateFlow(null)

  /** Whether "Another habit" has one to switch to. */
  val canSwitch: StateFlow<Boolean> = alternative.map { it != null }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), false)

  /** Minutes banked today, which the gate can spend on its app instead of a habit. */
  val bankedMinutes: StateFlow<Int> = timeBank.balance()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), 0)

  /** What finishing the challenge on screen adds to the time bank: its habit's reward, or math's. */
  val rewardMinutes: StateFlow<Int> = _challenge.map { rewardOf(it) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), 0)

  // The app this gate is for; null when the screen was opened to earn time ahead.
  private var gatedApp: String? = null

  // The deposit of the challenge on screen, once finished: spending waits for it.
  private var reward: Job? = null

  /** Whether the screen earns time ahead, opened from the dashboard, rather than gating an app. */
  val isEarning: Boolean get() = gatedApp == null

  // Only the first call generates a challenge, so leaving and coming back to the
  // challenge screen neither re-rolls it nor applies the difficulty decay again.
  fun generateChallenge(packageName: String? = null) {
    if (_challenge.value != null) return
    gatedApp = packageName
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

  /** Switches to another habit, keeping the one on screen's progress for later. */
  fun anotherHabit() {
    alternative.value?.let { next ->
      viewModelScope.launch { show(next) }
    }
  }

  private suspend fun show(challenge: Challenge) {
    reward = null
    _habitProgress.value = (challenge as? HabitChallenge)?.startProgress()
    _challenge.value = challenge
    alternative.value = challengeSource.anotherChallenge(challenge)
  }

  /**
   * Counts one step of the habit task on screen, from a tap or a volume key. Each step is saved, so
   * leaving halfway keeps it, and the last one banks the habit's reward.
   */
  fun stepHabit() {
    val challenge = _challenge.value as? HabitChallenge
    val current = _habitProgress.value
    if (challenge == null || current == null) return
    val next = current.step()
    if (next != current) {
      _habitProgress.value = next
      viewModelScope.launch { challengeSource.saveProgress(challenge, next) }
      if (next.isComplete) bankReward()
    }
  }

  /** Banks the reward of a math challenge answered right; a habit banks its own on its last step. */
  fun onSolved() = bankReward()

  private fun bankReward() {
    if (reward != null) return
    val minutes = rewardOf(_challenge.value)
    reward = viewModelScope.launch { timeBank.deposit(minutes) }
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
   * Spends the reward just banked on the gated app, saves the solve and raises the level, then calls
   * [onUnblocked]. Leave the challenge screen only from there: once it's gone, MathLockService sees
   * the app again and reopens the gate if the app is still over its allowance.
   */
  fun unblockApps(onUnblocked: () -> Unit = {}) {
    viewModelScope.launch {
      bankReward()
      reward?.join()
      gatedApp?.let { timeBank.spendOn(it, rewardOf(_challenge.value)) }
      dataStore.saveUnblock(clock.now())
      dataStore.incrementProgressiveDifficulty(challengeSource.maxDifficulty())
      onUnblocked()
    }
  }

  /** Unlocks the gated app with [minutes] from the time bank, without a habit now, then calls [onUnblocked]. */
  fun useBankedTime(minutes: Int, onUnblocked: () -> Unit = {}) {
    val app = gatedApp ?: return
    viewModelScope.launch {
      if (timeBank.spendOn(app, minutes)) {
        dataStore.saveUnblock(clock.now())
        onUnblocked()
      }
    }
  }

  private companion object {
    const val SUBSCRIBED_MILLIS = 5_000L
  }
}

/** Records an unlock at [now], which also counts as the last challenge for the difficulty decay. */
private suspend fun DataStore<Preferences>.saveUnblock(now: Long) {
  setLastChallengeTime(now)
  setLastUnblockTime(now)
}

// Math only comes up when no habit is left to ask: a small reward, so habits stay the way to earn.
private const val MATH_REWARD_MINUTES = 5

/** What finishing [challenge] adds to the time bank: its habit's reward, or math's. */
private fun rewardOf(challenge: Challenge?): Int = (challenge as? HabitChallenge)?.habit?.rewardMinutes ?: MATH_REWARD_MINUTES
