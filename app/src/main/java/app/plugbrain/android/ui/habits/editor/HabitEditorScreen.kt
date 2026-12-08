package app.plugbrain.android.ui.habits.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary

/**
 * Adds a habit, or edits or deletes one: its name and color, how it's done (on the counter, or away
 * from the phone and ticked), when it can be done, and what it earns. Null [form] while it loads.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditorScreen(
  form: HabitForm?,
  onChange: (HabitForm) -> Unit,
  onSave: () -> Unit,
  onDelete: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  tags: List<String> = emptyList(),
  scrollState: ScrollState = rememberScrollState(),
) {
  var isDeleting by rememberSaveable { mutableStateOf(false) }
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(if (form?.isNew == false) R.string.habit_editor_edit_title else R.string.habit_editor_new_title),
            style = MaterialTheme.typography.headlineMedium,
          )
        },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.habit_challenge_close))
          }
        },
        actions = {
          if (form?.isNew == false) {
            IconButton(onClick = { isDeleting = true }) {
              Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.habit_editor_delete),
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    bottomBar = {
      if (form != null) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .padding(16.dp),
        ) {
          PlugButtonPrimary(
            text = stringResource(if (form.isNew) R.string.habit_editor_add else R.string.habit_editor_save),
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (form != null) {
      HabitEditorFields(form = form, tags = tags, onChange = onChange, modifier = Modifier.padding(innerPadding), scrollState = scrollState)
    }
  }
  if (isDeleting && form != null) {
    DeleteHabitDialog(
      name = form.name,
      onConfirm = {
        isDeleting = false
        onDelete()
      },
      onDismiss = { isDeleting = false },
    )
  }
}

@Composable
private fun DeleteHabitDialog(
  name: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = stringResource(R.string.habit_editor_delete_title)) },
    text = { Text(text = stringResource(R.string.habit_editor_delete_message, name)) },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text(text = stringResource(R.string.habit_editor_delete), color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.habit_editor_cancel)) }
    },
    containerColor = MaterialTheme.colorScheme.surface,
  )
}
