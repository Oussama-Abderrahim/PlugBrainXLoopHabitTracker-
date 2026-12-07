package app.plugbrain.android.ui.challenges

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.plugbrain.android.challenges.NumericalChallenge
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.ui.challenges.compose.HabitChallengeScreen
import app.plugbrain.android.ui.challenges.compose.NumericalChallengeScreen
import app.plugbrain.android.ui.challenges.presentation.ArithChallengeViewModel
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class ChallengeActivity : ComponentActivity() {
  private val challengeViewModel: ArithChallengeViewModel by viewModel()
  private val clock: Clock by inject()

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

    /**
     * When the unsolved challenge last stopped covering the screen, or null when none is open. A
     * calculator opened right after counts as used for the challenge (#236).
     */
    var leftScreenAt: Long? = null
      private set

    private val leftFullScreenEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** The package of the app the gate is for, which finishing the challenge unlocks. */
    const val EXTRA_PACKAGE = "app.plugbrain.android.extra.PACKAGE"

    /** Emits when the challenge was put in split screen or a pop-up window, and closed itself. */
    val leftFullScreen: SharedFlow<Unit> = leftFullScreenEvents
  }

  override fun onPause() {
    super.onPause()
    if (isCoveringScreen) leftScreenAt = clock.now()
    isCoveringScreen = false
  }

  override fun onDestroy() {
    super.onDestroy()
    // Solved or closed: the next challenge is a new one, so a calculator can't help with it.
    if (isFinishing) leftScreenAt = null
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    // Without an app, the screen was opened from the dashboard to earn time ahead.
    challengeViewModel.generateChallenge(intent.getStringExtra(EXTRA_PACKAGE))
    handleBackButton()
    // resizeableActivity="false" doesn't stop this on tablets, foldables or Samsung's
    // "multi window for all apps", so close and let MathLockService reopen it full screen.
    addOnMultiWindowModeChangedListener { info ->
      if (info.isInMultiWindowMode) leaveSplitScreen()
    }
    // Earning time ahead just closes; a gate leaves to the home screen, away from the blocked app.
    val exit: () -> Unit = if (challengeViewModel.isEarning) ::finishAndRemoveTask else ({ challengeViewModel.leave(exitToHomeScreen) })

    enableEdgeToEdge()
    setContent {
      // Brand colors rather than the wallpaper's, so the screen matches the design in both themes.
      PlugBrainTheme(dynamicColor = false) {
        val challenge by challengeViewModel.challenge.collectAsState()
        val rewardMinutes by challengeViewModel.rewardMinutes.collectAsState()
        val bankedMinutes by challengeViewModel.bankedMinutes.collectAsState()
        val canSwitch by challengeViewModel.canSwitch.collectAsState()
        val habitProgress by challengeViewModel.habitProgress.collectAsState()
        val paidBack = challengeViewModel.banked.collectAsState().value?.paidBack ?: 0
        challenge?.let {
          when (it) {
            is HabitChallenge -> habitProgress?.let { progress ->
              HabitChallengeScreen(
                modifier = Modifier.fillMaxSize(),
                challenge = it,
                progress = progress,
                rewardMinutes = rewardMinutes,
                bankedMinutes = bankedMinutes,
                isEarning = challengeViewModel.isEarning,
                canSwitch = canSwitch,
                onStep = challengeViewModel::stepHabit,
                onAnotherHabit = challengeViewModel::anotherHabit,
                onUnlockApp = {
                  challengeViewModel.unblockApps(onUnblocked = ::finishAndRemoveTask)
                },
                onUseBankedTime = { minutes ->
                  challengeViewModel.useBankedTime(minutes, onUnblocked = ::finishAndRemoveTask)
                },
                onExitChallenge = exit,
                paidBackMinutes = paidBack,
              )
            }
            is NumericalChallenge -> NumericalChallengeScreen(
              modifier = Modifier.fillMaxSize(),
              challenge = it,
              unlockMinutes = rewardMinutes,
              onUnlockApp = {
                // Removes the task too, so the solved challenge can't be reopened from recents.
                challengeViewModel.unblockApps(onUnblocked = ::finishAndRemoveTask)
              },
              onExitChallenge = exit,
              onPasteDetected = challengeViewModel::replaceChallenge,
              onSolved = challengeViewModel::onSolved,
              paidBackMinutes = paidBack,
            )
            else -> Unit
          }
        }
      }
    }
  }

  /** The volume keys count a step of a habit task, like the button of a tasbih counter. */
  override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
    val isVolumeKey = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
    // A held key repeats; only a new press counts, like a tap.
    if (isVolumeKey && challengeViewModel.challenge.value is HabitChallenge) {
      if (event?.repeatCount == 0) challengeViewModel.stepHabit()
      return true
    }
    return super.onKeyDown(keyCode, event)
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
