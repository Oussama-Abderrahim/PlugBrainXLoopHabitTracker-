package app.plugbrain.android.ui.challenges

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import app.plugbrain.android.ui.boss.draft.BossDraftActivity
import app.plugbrain.android.ui.challenges.compose.ClosedAppScreen
import app.plugbrain.android.ui.challenges.compose.HabitChallengeScreen
import app.plugbrain.android.ui.challenges.compose.NoBossScreen
import app.plugbrain.android.ui.challenges.compose.NoHabitScreen
import app.plugbrain.android.ui.challenges.presentation.GateViewModel
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.watch.overdueChargedText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import org.koin.androidx.viewmodel.ext.android.viewModel

class ChallengeActivity : ComponentActivity() {
  private val challengeViewModel: GateViewModel by viewModel()

  // A boss picked from the gate opens the blocked apps: the gate goes, and comes back only if the
  // app is still past its limit.
  private val draft = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    if (result.resultCode == RESULT_OK) finishAndRemoveTask()
  }

  override fun onResume() {
    super.onResume()
    // Opened straight into a split pane: the blocked app may be in the other one.
    if (isInMultiWindowMode) leaveSplitScreen() else isCoveringScreen = true
  }

  companion object {
    /**
     * Whether the challenge fills the screen. In split screen both panes are resumed, so being
     * resumed alone would let the blocked app be used next to the challenge (#94).
     */
    var isCoveringScreen: Boolean = false
      private set

    private val leftFullScreenEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The package of the app the gate is for, which finishing the challenge unlocks. */
    const val EXTRA_PACKAGE = "app.plugbrain.android.extra.PACKAGE"

    /** Emits when the challenge was put in split screen or a pop-up window, and closed itself. */
    val leftFullScreen: SharedFlow<Unit> = leftFullScreenEvents
  }

  override fun onPause() {
    super.onPause()
    isCoveringScreen = false
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    startGate()
    // Earning time ahead just closes; a gate leaves to the home screen, away from the blocked app.
    val exit: () -> Unit = if (challengeViewModel.isEarning) ::finishAndRemoveTask else ({ challengeViewModel.leave(exitToHomeScreen) })

    enableEdgeToEdge()
    setContent {
      // Brand colors rather than the wallpaper's, so the screen matches the design in both themes.
      PlugBrainTheme(dynamicColor = false) {
        val challenge by challengeViewModel.challenge.collectAsState()
        val noHabitLeft by challengeViewModel.noHabitLeft.collectAsState()
        val rewardMinutes by challengeViewModel.rewardMinutes.collectAsState()
        val bankedMinutes by challengeViewModel.bankedMinutes.collectAsState()
        val canSwitch by challengeViewModel.canSwitch.collectAsState()
        val habitProgress by challengeViewModel.habitProgress.collectAsState()
        val paidBack = challengeViewModel.banked.collectAsState().value?.paidBack ?: 0
        val needsBoss by challengeViewModel.needsBoss.collectAsState()
        val isClosed by challengeViewModel.isClosed.collectAsState()
        // Between fights the gate asks for a boss first; a habit is still there for a few minutes.
        var skipBoss by rememberSaveable { mutableStateOf(false) }
        val onUseBankedTime: (Int) -> Unit = { minutes ->
          challengeViewModel.useBankedTime(minutes, onUnblocked = ::finishAndRemoveTask)
        }
        val current = challenge
        val progress = habitProgress
        when {
          isClosed -> ClosedAppScreen(modifier = Modifier.fillMaxSize(), onLeave = exit)
          needsBoss && !challengeViewModel.isEarning && !skipBoss -> NoBossScreen(
            modifier = Modifier.fillMaxSize(),
            onPickBoss = { draft.launch(BossDraftActivity.intent(this)) },
            onDoHabit = { skipBoss = true },
            onLeave = exit,
          )
          current != null && progress != null -> HabitChallengeScreen(
            modifier = Modifier.fillMaxSize(),
            challenge = current,
            progress = progress,
            rewardMinutes = rewardMinutes,
            bankedMinutes = bankedMinutes,
            isEarning = challengeViewModel.isEarning,
            canSwitch = canSwitch,
            onStep = challengeViewModel::stepHabit,
            onAnotherHabit = challengeViewModel::anotherHabit,
            // Removes the task too, so the finished gate can't be reopened from recents.
            onUnlockApp = { challengeViewModel.unblockApps(onUnblocked = ::finishAndRemoveTask) },
            onUseBankedTime = onUseBankedTime,
            onExitChallenge = exit,
            paidBackMinutes = paidBack,
          )
          noHabitLeft -> NoHabitScreen(
            modifier = Modifier.fillMaxSize(),
            bankedMinutes = bankedMinutes,
            isEarning = challengeViewModel.isEarning,
            onUseBankedTime = onUseBankedTime,
            onExitChallenge = exit,
          )
        }
      }
    }
  }

  /** The volume keys count a step of a habit task, like the button of a tasbih counter. */
  override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
    val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
    // A held key repeats; only a new press counts, like a tap.
    if (isVolumeKey && challengeViewModel.challenge.value != null) {
      if (event?.repeatCount == 0) challengeViewModel.stepHabit()
      return true
    }
    return super.onKeyDown(keyCode, event)
  }

  // Use past the allowance the gate came too late to stop is charged to the bank as it comes up: says so, once.
  private fun tellOverdueCharged(packageName: String) {
    lifecycleScope.launch {
      challengeViewModel.overdueCharged.collect { minutes ->
        Toast.makeText(this@ChallengeActivity, overdueChargedText(packageName, minutes), Toast.LENGTH_LONG).show()
      }
    }
  }

  // Asks for the first habit and tells an overdue charged, then holds the screen against back and split screen.
  private fun startGate() {
    // Without an app, the screen was opened from the dashboard to earn time ahead.
    val gatedApp = intent.getStringExtra(EXTRA_PACKAGE)
    challengeViewModel.start(gatedApp)
    if (gatedApp != null) tellOverdueCharged(gatedApp)
    handleBackButton()
    stayFullScreen()
  }

  // resizeableActivity="false" doesn't stop split screen on tablets, foldables or Samsung's
  // "multi window for all apps", so close and let MathLockService reopen it full screen.
  private fun stayFullScreen() {
    addOnMultiWindowModeChangedListener { info ->
      if (info.isInMultiWindowMode) leaveSplitScreen()
    }
  }

  private fun leaveSplitScreen() {
    isCoveringScreen = false
    leftFullScreenEvents.tryEmit(Unit)
    finishAndRemoveTask()
  }

  private val exitToHomeScreen: () -> Unit = {
    val intent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_HOME)
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    startActivity(intent)
    finishAndRemoveTask()
  }

  private fun handleBackButton() {
    onBackPressedDispatcher.addCallback(
      this,
      // A gate can't be backed out of; earning time ahead can.
      object : OnBackPressedCallback(!challengeViewModel.isEarning) {
        override fun handleOnBackPressed() {
          // Intentionally do nothing
        }
      },
    )
  }
}
