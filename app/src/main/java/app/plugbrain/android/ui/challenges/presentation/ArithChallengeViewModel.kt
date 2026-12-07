package app.plugbrain.android.ui.challenges.presentation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.blocking.DifficultyDecay
import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.datastore.decrementProgressiveDifficulty
import app.plugbrain.android.datastore.getProgressiveDifficulty
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.getUserSettings
import app.plugbrain.android.datastore.incrementProgressiveDifficulty
import app.plugbrain.android.datastore.setLastChallengeTime
import app.plugbrain.android.datastore.setLastUnblockTime
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.stats.Journal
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
  journal: Journal = Journal.None,
) : ViewModel() {
  private val gateJournal = GateJournal(journal, clock)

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

  private val _banked = MutableStateFlow<Banked?>(null)

  /** What the challenge on screen banked once finished, minutes owed paid back first; null until then. */
  val banked: StateFlow<Banked?> = _banked

  /** Whether the screen earns time ahead, opened from the dashboard, rather than gating an app. */
  val isEarning: Boolean get() = gatedApp == null

  // Only the first call generates a challenge, so leaving and coming back to the
  // challenge screen neither re-rolls it nor applies the difficulty decay again.
  fun generateChallenge(packageName: String? = null) {
    if (_challenge.value != null) return
    gatedApp = packageName
    viewModelScope.launch {
      decreaseDifficulty()
      gateJournal.opened(packageName, dataStore.getProgressiveDifficulty().first())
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
      viewModelScope.launch { show(next, isSwitch = true) }
    }
  }

  private suspend fun show(challenge: Challenge, isSwitch: Boolean = false) {
    reward = null
    _banked.value = null
    _habitProgress.value = (challenge as? HabitChallenge)?.startProgress()
    _challenge.value = challenge
    (challenge as? HabitChallenge)?.let { gateJournal.asked(it.habit, isSwitch) }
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
      gateJournal.stepped()
      _habitProgress.value = next
      viewModelScope.launch { challengeSource.saveProgress(challenge, next) }
      if (next.isComplete) onSolved()
    }
  }

  /**
   * Banks the reward of the challenge on screen, once: a math one answered right, or a habit's last
   * step. Minutes the bank owes, for a must missed, are paid back first.
   */
  fun onSolved() {
    if (reward != null) return
    val challenge = _challenge.value
    reward = viewModelScope.launch {
      val minutes = rewardOf(challenge)
      val owed = (-timeBank.balance().first()).coerceAtLeast(0)
      timeBank.deposit(minutes)
      _banked.value = Banked(minutes, paidBack = minOf(minutes, owed))
      if (challenge is HabitChallenge) gateJournal.counterDone(challenge.habit) else gateJournal.solvedMath()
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
   * Spends the reward just banked, what's left of it once minutes owed are paid back, on the gated
   * app, saves the solve and raises the level, then calls [onUnblocked]. Leave the challenge screen
   * only from there: once it's gone, MathLockService sees the app again and reopens the gate if the
   * app is still over its allowance.
   */
  fun unblockApps(onUnblocked: () -> Unit = {}) {
    viewModelScope.launch {
      onSolved()
      reward?.join()
      val minutes = _banked.value?.left ?: rewardOf(_challenge.value)
      gatedApp?.let { app -> if (minutes > 0) timeBank.spendOn(app, minutes) }
      gateJournal.unlocked(minutes, if (_challenge.value is HabitChallenge) "habit" else "math")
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
        gateJournal.unlocked(minutes, "bank")
        onUnblocked()
      }
    }
  }

  /** Leave App: written down as walking away from the gate, then calls [onLeft]. */
  fun leave(onLeft: () -> Unit) {
    viewModelScope.launch {
      gateJournal.left()
      onLeft()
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

/** A finished challenge's [minutes], of which [paidBack] went to minutes the bank owed; the rest, [left], is there to spend. */
data class Banked(val minutes: Int, val paidBack: Int) {
  val left: Int get() = minutes - paidBack
}
