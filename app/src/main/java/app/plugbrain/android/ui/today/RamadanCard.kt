package app.plugbrain.android.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.today.presentation.RamadanState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val RAMADAN_ALPHA = 0.10f
private const val START_CHANGE_DAYS = 2
private val RamadanLight = Color(0xFF5E35B1)
private val RamadanDark = Color(0xFFB39DDB)

/**
 * Ramadan, from a month before it to its last day: how far it is, or which day of it today is, that
 * a fight's coins count twice then, the last ten nights once they come, Ramadan's habits to add with
 * a tap, and the day it starts, to move by a day for a month started on a local sighting.
 */
@Composable
internal fun RamadanCard(
  state: RamadanState,
  onAddPack: () -> Unit,
  onShift: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isChoosingStart by rememberSaveable { mutableStateOf(false) }
  val color = if (isDark()) RamadanDark else RamadanLight
  val day = state.day
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = color.copy(alpha = RAMADAN_ALPHA),
    border = BorderStroke(1.dp, color),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
      Text(
        text = if (day != null) {
          stringResource(R.string.ramadan_day, day, state.dates.length)
        } else {
          pluralStringResource(R.plurals.ramadan_ahead, state.daysToGo, state.daysToGo)
        },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = when {
          state.isLastTen -> stringResource(R.string.ramadan_last_ten)
          day != null -> stringResource(R.string.ramadan_during)
          else -> stringResource(R.string.ramadan_before, dateText(state.dates.first))
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!state.isPackAdded) PlugButtonSecondary(text = stringResource(R.string.ramadan_add_pack), onClick = onAddPack)
        // Its start can be put right until its first days are over.
        if (day == null || day <= START_CHANGE_DAYS) {
          TextButton(onClick = { isChoosingStart = true }) { Text(text = stringResource(R.string.ramadan_change_start)) }
        }
      }
    }
  }
  if (isChoosingStart) {
    StartDialog(
      state = state,
      onPick = {
        isChoosingStart = false
        onShift(it)
      },
      onDismiss = { isChoosingStart = false },
    )
  }
}

// The day Ramadan starts: the Umm al-Qura calendar's, or a day either side of it.
@Composable
private fun StartDialog(state: RamadanState, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
  val calendarStart = state.dates.first - state.shift
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = stringResource(R.string.ramadan_start_title)) },
    text = {
      Column(modifier = Modifier.selectableGroup()) {
        Text(text = stringResource(R.string.ramadan_start_text), style = MaterialTheme.typography.bodyMedium)
        listOf(-1, 0, 1).forEach { shift ->
          val label = when (shift) {
            0 -> R.string.ramadan_start_calendar
            1 -> R.string.ramadan_start_later
            else -> R.string.ramadan_start_earlier
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .selectable(selected = state.shift == shift, role = Role.RadioButton, onClick = { onPick(shift) }),
          ) {
            RadioButton(selected = state.shift == shift, onClick = null)
            Text(text = stringResource(label, dateText(calendarStart + shift)), modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp))
          }
        }
      }
    },
    confirmButton = { TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.ramadan_start_close)) } },
  )
}

// "Monday, February 8".
@Composable
private fun dateText(day: Long): String =
  LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEEE, MMMM d", LocalConfiguration.current.locales[0] ?: Locale.ROOT))
