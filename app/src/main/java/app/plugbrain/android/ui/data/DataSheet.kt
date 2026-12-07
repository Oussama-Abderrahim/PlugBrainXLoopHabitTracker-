package app.plugbrain.android.ui.data

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.listitem.PlugNavigationListItem
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * What the app has written down and where it goes: the journal's size, an export now, and a folder
 * the backup is written to every day, so the data outlives the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataSheet(
  state: DataState,
  onExport: () -> Unit,
  onChooseFolder: () -> Unit,
  onTurnOffBackup: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = stringResource(R.string.data_title),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = stringResource(R.string.data_export),
    primaryCtaIcon = Icons.Rounded.FileDownload,
    primaryCtaAction = onExport,
    secondaryCtaText = if (state.backupFolder != null) stringResource(R.string.data_backup_turn_off) else null,
    secondaryCtaAction = onTurnOffBackup,
    onDismiss = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
      Text(
        text = journalText(state),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      PlugNavigationListItem(
        title = stringResource(R.string.data_backup_title),
        description = backupText(state),
        icon = Icons.Rounded.FolderOpen,
        onClick = onChooseFolder,
      )
    }
  }
}

/** "Since 7 Dec 2026", for the Limits tab; null while nothing is written down. */
@Composable
fun dataSummaryText(state: DataState?): String? {
  val firstDay = state?.firstDay ?: return null
  val since = stringResource(R.string.data_since, dateText(firstDay))
  return if (state.backupFolder != null) stringResource(R.string.data_since_backed_up, since) else since
}

@Composable
private fun journalText(state: DataState): String {
  val firstDay = state.firstDay ?: return stringResource(R.string.data_journal_empty)
  return stringResource(R.string.data_journal, dateText(firstDay)) + " " +
    pluralStringResource(R.plurals.data_entries, state.entries, state.entries)
}

@Composable
private fun backupText(state: DataState): String {
  val folder = state.backupFolder ?: return stringResource(R.string.data_backup_off)
  val last = state.lastBackup?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate() }
  return if (last == null) folder else stringResource(R.string.data_backup_last, folder, dateText(last.toEpochDay()))
}

@Composable
private fun dateText(epochDay: Long): String {
  val locale = LocalConfiguration.current.locales[0]
  return LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
}
