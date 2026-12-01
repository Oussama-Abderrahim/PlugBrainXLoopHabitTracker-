package app.plugbrain.android.ui.daystart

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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import app.plugbrain.android.ui.designsystem.components.slider.PlugSnapSlider
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The hours a day can start at: midnight, or later in the night, before Fajr for most. */
val DayStartHours = listOf(0, 1, 2, 3, 4, 5, 6)

/**
 * Picks the time each day starts at, when app limits, the time bank and today's habits start over.
 * The slider starts on [dayStart], the start chosen for tomorrow if one was. Nothing is saved until
 * [onSave], and what's saved applies from tomorrow.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayStartSheet(
  dayStart: LocalTime,
  onSave: (LocalTime) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  var hour by rememberSaveable { mutableIntStateOf(dayStart.hour.coerceIn(DayStartHours.first(), DayStartHours.last())) }
  val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = stringResource(R.string.day_start_title),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = stringResource(R.string.app_limit_sheet_save),
    primaryCtaAction = { onSave(LocalTime.of(hour, 0)) },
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
        text = LocalTime.of(hour, 0).format(format),
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.primary,
      )
      PlugSnapSlider(
        value = hour,
        snapValues = DayStartHours,
        onValueChange = { hour = it },
        valueDescription = { LocalTime.of(it, 0).format(format) },
      )
    }
    Text(
      text = stringResource(R.string.day_start_description),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
