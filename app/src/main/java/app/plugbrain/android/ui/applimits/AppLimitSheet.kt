package app.plugbrain.android.ui.applimits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import app.plugbrain.android.ui.designsystem.components.slider.PlugSnapSlider

/** Daily limits the slider snaps to and labels, in minutes; 0 asks for a habit from the first open. */
val DailyLimitSnapValues = listOf(0, 15, 30, 60, 120, 180)

/** Minutes per unlock the slider snaps to and labels. */
val UnlockMinutesSnapValues = listOf(1, 5, 10, 15, 30)

/**
 * Sets one app's limits, Digital Wellbeing style: free use a day, then how long each habit done at
 * the gate unlocks it for. Each further unlock that day gives half. Nothing is saved until [onSave].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLimitSheet(
  appName: String,
  limit: AppLimit,
  onSave: (AppLimit) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  var dailyLimit by rememberSaveable {
    mutableIntStateOf(limit.dailyLimitMinutes.coerceIn(DailyLimitSnapValues.first(), DailyLimitSnapValues.last()))
  }
  var unlockMinutes by rememberSaveable {
    mutableIntStateOf(limit.unlockMinutes.coerceIn(UnlockMinutesSnapValues.first(), UnlockMinutesSnapValues.last()))
  }
  val resources = LocalResources.current
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = appName,
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = stringResource(R.string.app_limit_sheet_save),
    primaryCtaAction = { onSave(AppLimit(dailyLimit, unlockMinutes)) },
    secondaryCtaText = null,
    onDismiss = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    LimitSlider(
      label = stringResource(R.string.app_limit_sheet_daily_label),
      valueText = dailyLimitText(dailyLimit),
      value = dailyLimit,
      snapValues = DailyLimitSnapValues,
      onValueChange = { dailyLimit = it },
      valueDescription = { resources.getQuantityString(R.plurals.app_limit_minutes_a_day, it, it) },
    )
    LimitSlider(
      label = stringResource(R.string.app_limit_sheet_unlock_label),
      valueText = pluralStringResource(R.plurals.app_limit_minutes, unlockMinutes, unlockMinutes),
      value = unlockMinutes,
      snapValues = UnlockMinutesSnapValues,
      onValueChange = { unlockMinutes = it },
      valueDescription = { resources.getQuantityString(R.plurals.app_limit_minutes, it, it) },
    )
    Text(
      text = stringResource(R.string.app_limit_sheet_description),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun LimitSlider(
  label: String,
  valueText: String,
  value: Int,
  snapValues: List<Int>,
  onValueChange: (Int) -> Unit,
  valueDescription: (Int) -> String,
  modifier: Modifier = Modifier,
) {
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.fillMaxWidth(),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = valueText,
      style = MaterialTheme.typography.headlineLarge,
      color = MaterialTheme.colorScheme.primary,
      textAlign = TextAlign.Center,
    )
    PlugSnapSlider(
      value = value,
      snapValues = snapValues,
      onValueChange = onValueChange,
      valueDescription = valueDescription,
    )
  }
}

/** "30 min a day", or what a limit of zero means. */
@Composable
internal fun dailyLimitText(minutes: Int): String =
  if (minutes == 0) {
    stringResource(R.string.app_limit_none)
  } else {
    pluralStringResource(R.plurals.app_limit_minutes_a_day, minutes, minutes)
  }
