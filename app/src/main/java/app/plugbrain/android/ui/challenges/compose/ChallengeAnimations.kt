package app.plugbrain.android.ui.challenges.compose

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode

// Previews and screenshot tests render a single frame, so start fully visible there.
@Composable
internal fun rememberEntranceState(): MutableTransitionState<Boolean> {
  val inspectionMode = LocalInspectionMode.current
  val state = remember { MutableTransitionState(inspectionMode) }
  LaunchedEffect(Unit) { state.targetState = true }
  return state
}

// Fades and lifts each block in one after the other, to set a calmer pace.
@Composable
internal fun EntranceItem(
  state: MutableTransitionState<Boolean>,
  order: Int,
  content: @Composable () -> Unit,
) {
  val delayMillis = order * ENTRANCE_STAGGER_MILLIS
  AnimatedVisibility(
    visibleState = state,
    enter = fadeIn(tween(ENTRANCE_DURATION_MILLIS, delayMillis)) +
      slideInVertically(tween(ENTRANCE_DURATION_MILLIS, delayMillis)) { it / 4 },
  ) {
    content()
  }
}

private const val ENTRANCE_DURATION_MILLIS = 500
private const val ENTRANCE_STAGGER_MILLIS = 120
