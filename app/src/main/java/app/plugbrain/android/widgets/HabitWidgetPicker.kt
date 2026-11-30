package app.plugbrain.android.widgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.designsystem.components.listitem.PlugNavigationListItem

/**
 * Picks the habit a new widget ticks, from the tracker's yes/no habits. The gate's habits say what a
 * tick earns. Null [choices] while they load.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitWidgetPicker(
  choices: List<HabitChoice>?,
  onPick: (habitId: String) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.widget_picker_title), style = MaterialTheme.typography.headlineMedium) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.habit_challenge_close))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    when {
      choices == null -> Unit
      choices.isEmpty() -> Text(
        text = stringResource(R.string.widget_picker_empty),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .padding(innerPadding)
          .padding(32.dp),
      )
      else -> LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        item {
          Text(
            text = stringResource(R.string.widget_picker_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
          )
        }
        items(choices, key = { it.habitId }) { choice ->
          PlugNavigationListItem(
            title = choice.name,
            icon = Icons.Rounded.TaskAlt,
            onClick = { onPick(choice.habitId) },
            description = choice.rewardMinutes?.let { stringResource(R.string.widget_picker_reward, it) },
          )
        }
      }
    }
  }
}
