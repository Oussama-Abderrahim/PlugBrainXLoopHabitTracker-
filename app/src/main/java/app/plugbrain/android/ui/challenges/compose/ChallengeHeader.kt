package app.plugbrain.android.ui.challenges.compose

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R

// The app icon and title, each entering in turn before the rest of the screen.
@Composable
internal fun ChallengeHeader(
  entrance: MutableTransitionState<Boolean>,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    EntranceItem(entrance, order = 0) { AppIcon() }
    Spacer(Modifier.height(16.dp))
    EntranceItem(entrance, order = 1) {
      Text(
        text = stringResource(R.string.challenge_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
    }
  }
}

// The launcher icon's foreground alone, the ring and brain without the navy tile. It's an adaptive
// icon layer (108dp around a 72dp visible area), so it's drawn at 1.5 times the box to fill it.
@Composable
private fun AppIcon() {
  Box(
    modifier = Modifier.size(AppIconSize),
    contentAlignment = Alignment.Center,
  ) {
    Image(
      painter = painterResource(R.drawable.ic_launcher),
      contentDescription = null,
      modifier = Modifier.requiredSize(AppIconSize * 1.5f),
    )
  }
}

private val AppIconSize = 64.dp
