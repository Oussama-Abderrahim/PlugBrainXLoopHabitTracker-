package app.plugbrain.android.ui.challenges.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.theme.PlugBrainTheme

private const val CARD_BORDER_ALPHA = 0.3f

/**
 * The gate when no habit is left to ask: every one that can be done now is done today. A habit
 * already done doesn't come back, so only the time bank can open the app. Opened to earn time
 * ahead, there's nothing to earn with right now.
 */
@OptIn(ExperimentalMaterial3Api::class) // The bank sheet takes a SheetState.
@Composable
fun NoHabitScreen(
  bankedMinutes: Int,
  isEarning: Boolean,
  onUseBankedTime: (minutes: Int) -> Unit,
  onExitChallenge: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showBankSheet by rememberSaveable { mutableStateOf(false) }
  val canUseBank = !isEarning && bankedMinutes > 0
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
          NoHabitCard(
            text = stringResource(
              when {
                isEarning -> R.string.gate_no_habit_earning
                canUseBank -> R.string.gate_no_habit_bank
                else -> R.string.gate_no_habit_closed
              },
            ),
            modifier = Modifier.fillMaxWidth(),
          )
        }
        EntranceItem(entrance, order = 3) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canUseBank) {
              PlugButtonSecondary(
                text = stringResource(R.string.habit_challenge_use_bank, bankedMinutes),
                onClick = { showBankSheet = true },
                icon = Icons.Rounded.Savings,
                modifier = Modifier.fillMaxWidth(),
              )
            }
            PlugButtonPrimary(
              text = stringResource(if (isEarning) R.string.habit_challenge_close else R.string.challenge_leave_app),
              onClick = onExitChallenge,
              icon = Icons.AutoMirrored.Filled.ExitToApp,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }
  }

  if (showBankSheet && canUseBank) {
    BankSheet(
      bankedMinutes = bankedMinutes,
      onUse = {
        showBankSheet = false
        onUseBankedTime(it)
      },
      onDismiss = { showBankSheet = false },
    )
  }
}

@Composable
private fun NoHabitCard(text: String, modifier: Modifier = Modifier) {
  OutlinedCard(
    modifier = modifier,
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
      Text(
        text = stringResource(R.string.gate_no_habit_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
      )
      Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Preview(showSystemUi = true)
@Composable
private fun NoHabitScreenPreview() {
  PlugBrainTheme(dynamicColor = false) {
    NoHabitScreen(bankedMinutes = 25, isEarning = false, onUseBankedTime = {}, onExitChallenge = {})
  }
}
