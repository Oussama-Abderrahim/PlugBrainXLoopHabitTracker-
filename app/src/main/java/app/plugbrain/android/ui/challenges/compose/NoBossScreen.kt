package app.plugbrain.android.ui.challenges.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonTertiary

private const val CARD_BORDER_ALPHA = 0.3f

/**
 * The gate between boss fights: every blocked app is closed until the next boss is picked, which
 * starts the fight and opens them. A habit can still earn a few minutes, as at any gate.
 */
@Composable
fun NoBossScreen(
  onPickBoss: () -> Unit,
  onDoHabit: () -> Unit,
  onLeave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GateNotice(title = stringResource(R.string.boss_between_title), text = stringResource(R.string.gate_no_boss_text), modifier = modifier) {
    PlugButtonPrimary(
      text = stringResource(R.string.boss_pick),
      onClick = onPickBoss,
      icon = Icons.Rounded.Shield,
      modifier = Modifier.fillMaxWidth(),
    )
    PlugButtonSecondary(text = stringResource(R.string.gate_do_habit), onClick = onDoHabit, modifier = Modifier.fillMaxWidth())
    LeaveButton(onLeave)
  }
}

/** The gate of an app a lost wager closed all day: nothing opens it before tomorrow. */
@Composable
fun ClosedAppScreen(onLeave: () -> Unit, modifier: Modifier = Modifier) {
  GateNotice(title = stringResource(R.string.gate_closed_title), text = stringResource(R.string.gate_closed_text), modifier = modifier) {
    LeaveButton(onLeave)
  }
}

@Composable
private fun LeaveButton(onLeave: () -> Unit) {
  PlugButtonTertiary(
    text = stringResource(R.string.challenge_leave_app),
    onClick = onLeave,
    icon = Icons.AutoMirrored.Filled.ExitToApp,
    modifier = Modifier.fillMaxWidth(),
  )
}

// The gate's header, a card with [title] and [text], and the [buttons] under it.
@Composable
private fun GateNotice(
  title: String,
  text: String,
  modifier: Modifier = Modifier,
  buttons: @Composable ColumnScope.() -> Unit,
) {
  val entrance = rememberEntranceState()
  Scaffold(modifier = modifier) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .consumeWindowInsets(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 32.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Spacer(Modifier.height(16.dp))
      ChallengeHeader(entrance)
      Spacer(Modifier.height(24.dp))
      Column(
        modifier = Modifier
          .widthIn(max = 400.dp)
          .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp),
      ) {
        EntranceItem(entrance, order = 2) {
          OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.primary.copy(alpha = CARD_BORDER_ALPHA)),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
              Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            }
          }
        }
        EntranceItem(entrance, order = 3) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = buttons)
        }
      }
    }
  }
}
