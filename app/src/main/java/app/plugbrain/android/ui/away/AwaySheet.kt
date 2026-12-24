package app.plugbrain.android.ui.away

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.away.Away
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L
private const val DAYS_AHEAD = 365

/**
 * The days away: the stretches on, coming, or of the last weeks, each to take off, a way to set more,
 * from two weeks back on, and "I'm back" while away. The rules are said first: misses still cost,
 * streaks wait.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AwaySheet(
  stretches: List<LongRange>,
  today: Long,
  onSet: (LongRange) -> Unit,
  onRemove: (LongRange) -> Unit,
  onBack: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  var isPicking by rememberSaveable { mutableStateOf(false) }
  // The ones that still matter: on, coming, or ended in the last weeks.
  val shown = stretches.filter { it.last >= today - Away.MAX_DAYS_BACK - Away.COMEBACK_DAYS }
  val isAway = stretches.any { today in it }
  PlugBottomSheetDrawer(
    title = { Text(text = stringResource(R.string.away_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center) },
    primaryCtaText = stringResource(R.string.away_add),
    primaryCtaAction = { isPicking = true },
    secondaryCtaText = if (isAway) stringResource(R.string.away_back) else null,
    secondaryCtaAction = onBack,
    onDismiss = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      Text(text = stringResource(R.string.away_explain), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(text = stringResource(R.string.away_retroactive), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      if (shown.isEmpty()) {
        Text(text = stringResource(R.string.away_none), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
      }
      shown.forEach { stretch -> StretchRow(stretch, isNow = today in stretch, onRemove = { onRemove(stretch) }) }
    }
  }
  if (isPicking) {
    PickDays(
      today = today,
      onPick = {
        isPicking = false
        onSet(it)
      },
      onDismiss = { isPicking = false },
    )
  }
}

// "Dec 18 – Dec 22 · 5 days", with a cross to take it off.
@Composable
private fun StretchRow(stretch: LongRange, isNow: Boolean, onRemove: () -> Unit) {
  val dates = stretchDates(stretch)
  val count = (stretch.last - stretch.first + 1).toInt()
  val label = stringResource(R.string.away_stretch, dates, pluralStringResource(R.plurals.away_days, count, count))
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Text(
      text = if (isNow) "$label · ${stringResource(R.string.away_now)}" else label,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    IconButton(onClick = onRemove) {
      Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.away_remove, dates), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

// The calendar to pick the first and last days, from two weeks back to a year ahead.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDays(today: Long, onPick: (LongRange) -> Unit, onDismiss: () -> Unit) {
  val state = rememberDateRangePickerState(
    initialDisplayedMonthMillis = today * MILLIS_PER_DAY,
    selectableDates = object : SelectableDates {
      override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis / MILLIS_PER_DAY in today - Away.MAX_DAYS_BACK..today + DAYS_AHEAD
    },
  )
  val first = state.selectedStartDateMillis?.div(MILLIS_PER_DAY)
  val last = state.selectedEndDateMillis?.div(MILLIS_PER_DAY) ?: first
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(onClick = { if (first != null && last != null) onPick(first..last) }, enabled = first != null) {
        Text(text = stringResource(R.string.away_set))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.away_cancel)) } },
  ) {
    DateRangePicker(state = state, modifier = Modifier.weight(1f))
  }
}

/** "Dec 18 – Dec 22", or one day's "Dec 18". */
@Composable
internal fun stretchDates(stretch: LongRange): String {
  val format = DateTimeFormatter.ofPattern("MMM d", LocalConfiguration.current.locales[0] ?: Locale.ROOT)
  val first = LocalDate.ofEpochDay(stretch.first).format(format)
  return if (stretch.first == stretch.last) first else first + " – " + LocalDate.ofEpochDay(stretch.last).format(format)
}
