package app.plugbrain.android.ui.challenges.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import app.plugbrain.android.ui.designsystem.components.slider.PlugSnapSlider

// What the slider first offers to spend: a habit's worth, or less when that's all there is.
private const val DEFAULT_SPEND_MINUTES = 10

// Steps the bank slider labels, below what's banked.
private val BankSnapSteps = listOf(1, 5, 10, 15, 30, 60)

/** Minutes the bank slider snaps to and labels, up to all [bankedMinutes]. */
internal fun bankSnapValues(bankedMinutes: Int): List<Int> =
  (BankSnapSteps.filter { it < bankedMinutes } + bankedMinutes).distinct()

/** Spends minutes from today's time bank on the gated app, without a habit now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankSheet(
  bankedMinutes: Int,
  onUse: (minutes: Int) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  val snapValues = bankSnapValues(bankedMinutes)
  var minutes by rememberSaveable(bankedMinutes) { mutableIntStateOf(minOf(bankedMinutes, DEFAULT_SPEND_MINUTES)) }
  val resources = LocalResources.current
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = stringResource(R.string.bank_sheet_title),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = stringResource(R.string.challenge_unlock_app, minutes),
    primaryCtaAction = { onUse(minutes) },
    primaryCtaIcon = Icons.Rounded.LockOpen,
    secondaryCtaText = null,
    onDismiss = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = pluralStringResource(R.plurals.bank_sheet_balance, bankedMinutes, bankedMinutes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = pluralStringResource(R.plurals.app_limit_minutes, minutes, minutes),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.primary,
      )
      if (snapValues.size > 1) {
        PlugSnapSlider(
          value = minutes,
          snapValues = snapValues,
          onValueChange = { minutes = it },
          valueDescription = { resources.getQuantityString(R.plurals.app_limit_minutes, it, it) },
        )
      }
    }
  }
}

/**
 * What a challenge done banked, as a sentence or two: the minutes that paid back what the bank
 * owed, then the rest, to spend on this app at a [gate] or later today otherwise.
 */
@Composable
internal fun bankedMessage(minutes: Int, paidBack: Int, gate: Boolean): String {
  val left = minutes - paidBack
  return listOfNotNull(
    pluralStringResource(R.plurals.bank_paid_back, paidBack, paidBack).takeIf { paidBack > 0 },
    when {
      left > 0 && gate -> pluralStringResource(R.plurals.habit_done_banked, left, left)
      left > 0 -> pluralStringResource(R.plurals.habit_done_earned, left, left)
      gate -> stringResource(R.string.bank_paid_back_nothing_left)
      else -> null
    },
  ).joinToString(" ")
}

/** A habit done ahead, from the dashboard: its minutes are banked for later today, once what's owed is paid back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarnedSheet(
  rewardMinutes: Int,
  canSwitch: Boolean,
  onAnotherHabit: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  paidBackMinutes: Int = 0,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = stringResource(R.string.habit_challenge_done),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = if (canSwitch) stringResource(R.string.habit_challenge_another) else stringResource(R.string.habit_challenge_close),
    primaryCtaAction = if (canSwitch) onAnotherHabit else onClose,
    primaryCtaIcon = if (canSwitch) Icons.Rounded.Shuffle else Icons.Rounded.Close,
    secondaryCtaText = if (canSwitch) stringResource(R.string.habit_challenge_close) else null,
    secondaryCtaAction = onClose,
    onDismiss = onClose,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Text(
      text = bankedMessage(rewardMinutes, paidBackMinutes, gate = false),
      style = MaterialTheme.typography.bodyLarge,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}
