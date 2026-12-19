package app.plugbrain.android.ui.challenges.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.repository.ChallengeSource
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The gate's screen: the habit to do before a blocked app opens, or, opened from the dashboard,
 * to earn time ahead. When every habit that can be done now is done today there is none
 * ([noHabitLeft]), and only the time bank can open the app.
 */
class GateViewModel(
  private val challengeSource: ChallengeSource,
  clock: Clock,
  private val timeBank: TimeBankAccess,
  journal: Journal = Journal.None,
  bossNeeded: Flow<Boolean> = flowOf(false),
  closedApps: Flow<Set<String>> = flowOf(emptySet()),
  private val settleFight: suspend () -> Unit = {},
) : ViewModel() {
  /** Whether no boss fight is on: the blocked apps are closed until the next boss is picked. */
  val needsBoss: StateFlow<Boolean> = bossNeeded.stateIn(viewModelScope, SharingStarted.Eagerly, false)

  private val gated = MutableStateFlow<String?>(null)

  /** Whether the gated app is closed all day, for a wager lost: nothing opens it before tomorrow. */
  val isClosed: StateFlow<Boolean> = combine(gated, closedApps) { app, closed -> app != null && app in closed }
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  private val gateJournal = GateJournal(journal, clock)

  private val _challenge: MutableStateFlow<HabitChallenge?> = MutableStateFlow(null)

  /** The habit on screen; null while it loads, or when there's none left ([noHabitLeft]). */
  val challenge: StateFlow<HabitChallenge?> = _challenge

  private val _noHabitLeft = MutableStateFlow(false)

  /** Whether there's no habit to ask for now: every one that can be done now is done today. */
  val noHabitLeft: StateFlow<Boolean> = _noHabitLeft

  private val _habitProgress: MutableStateFlow<TaskProgress?> = MutableStateFlow(null)

  /** How far the habit on screen got. */
  val habitProgress: StateFlow<TaskProgress?> = _habitProgress

  private val alternative: MutableStateFlow<HabitChallenge?> = MutableStateFlow(null)

  /** Whether "Another habit" has one to switch to. */
  val canSwitch: StateFlow<Boolean> = alternative.map { it != null }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), false)

  /** Minutes banked today, which the gate can spend on its app instead of a habit. */
  val bankedMinutes: StateFlow<Int> = timeBank.balance()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), 0)

  /** What finishing the habit on screen adds to the time bank: twice its reward on a double bank day. */
  val rewardMinutes: StateFlow<Int> = combine(_challenge, timeBank.isDoubleBank()) { challenge, isDouble ->
    (challenge?.habit?.rewardMinutes ?: 0) * if (isDouble) Stakes.DOUBLE_BANK_FACTOR else 1
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(SUBSCRIBED_MILLIS), 0)

  // The app this gate is for; null when the screen was opened to earn time ahead.
  private var gatedApp: String? = null

  // Whether the first habit was asked for, so leaving and coming back doesn't ask again.
  private var isStarted = false

  // The deposit of the habit on screen, once finished: spending waits for it.
  private var reward: Job? = null

  private val _banked = MutableStateFlow<Banked?>(null)

  /** What the habit on screen banked once finished, minutes owed paid back first; null until then. */
  val banked: StateFlow<Banked?> = _banked

  private val overdue = Channel<Int>(Channel.CONFLATED)

  /**
   * Minutes the gated app was used past its allowance before the gate came up, as when Android held
   * the service back, charged to the time bank; told once.
   */
  val overdueCharged: Flow<Int> = overdue.receiveAsFlow()

  /** Whether the screen earns time ahead, opened from the dashboard, rather than gating an app. */
  val isEarning: Boolean get() = gatedApp == null

  /** Asks for the first habit, once: leaving and coming back to the screen keeps the same one. */
  fun start(packageName: String? = null) {
    if (isStarted) return
    isStarted = true
    gatedApp = packageName
    gated.value = packageName
    viewModelScope.launch {
      // A fight over is settled first: a wager it lost closes its app before a habit could open it.
      settleFight()
      // Before the habit, so what it banks pays the overdue back first, like minutes owed for a miss.
      if (packageName != null) timeBank.chargeOverdue(packageName).takeIf { it > 0 }?.let(overdue::trySend)
      val first = challengeSource.nextChallenge()
      gateJournal.opened(packageName, hasHabit = first != null)
      if (first == null) _noHabitLeft.value = true else show(first)
    }
  }

  /** Switches to another habit, keeping the one on screen's progress for later. */
  fun anotherHabit() {
    alternative.value?.let { next ->
      viewModelScope.launch { show(next, isSwitch = true) }
    }
  }

  private suspend fun show(challenge: HabitChallenge, isSwitch: Boolean = false) {
    reward = null
    _banked.value = null
    _habitProgress.value = challenge.startProgress()
    _challenge.value = challenge
    gateJournal.asked(challenge.habit, isSwitch)
    alternative.value = challengeSource.anotherChallenge(challenge)
  }

  /**
   * Counts one step of the habit on screen, from a tap or a volume key. Each step is saved, so
   * leaving halfway keeps it, and the last one banks the habit's reward.
   */
  fun stepHabit() {
    val challenge = _challenge.value
    val current = _habitProgress.value
    if (challenge == null || current == null) return
    val next = current.step()
    if (next != current) {
      gateJournal.stepped()
      _habitProgress.value = next
      viewModelScope.launch { challengeSource.saveProgress(challenge, next) }
      if (next.isComplete) onDone()
    }
  }

  // Banks the reward of the habit on screen, once. Minutes the bank owes, for a must missed, are paid back first.
  private fun onDone() {
    if (reward != null) return
    val challenge = _challenge.value ?: return
    reward = viewModelScope.launch {
      val minutes = timeBank.reward(challenge.habit.rewardMinutes)
      val owed = (-timeBank.balance().first()).coerceAtLeast(0)
      timeBank.deposit(minutes)
      _banked.value = Banked(minutes, paidBack = minOf(minutes, owed))
      gateJournal.counterDone(challenge.habit)
    }
  }

  /**
   * Spends the reward just banked, what's left of it once minutes owed are paid back, on the gated
   * app, then calls [onUnblocked]. Leave the gate's screen only from there: once it's gone,
   * MathLockService sees the app again and reopens the gate if the app is still over its allowance.
   */
  fun unblockApps(onUnblocked: () -> Unit = {}) {
    viewModelScope.launch {
      reward?.join()
      val minutes = _banked.value?.left ?: 0
      gatedApp?.let { app -> if (minutes > 0) timeBank.spendOn(app, minutes) }
      gateJournal.unlocked(minutes, "habit")
      onUnblocked()
    }
  }

  /** Unlocks the gated app with [minutes] from the time bank, without a habit now, then calls [onUnblocked]. */
  fun useBankedTime(minutes: Int, onUnblocked: () -> Unit = {}) {
    val app = gatedApp ?: return
    viewModelScope.launch {
      if (timeBank.spendOn(app, minutes)) {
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

/** A finished habit's [minutes], of which [paidBack] went to minutes the bank owed; the rest, [left], is there to spend. */
data class Banked(val minutes: Int, val paidBack: Int) {
  val left: Int get() = minutes - paidBack
}
