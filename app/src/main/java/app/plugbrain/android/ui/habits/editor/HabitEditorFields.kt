package app.plugbrain.android.ui.habits.editor

import android.content.res.Resources
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.HabitColors
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.designsystem.components.listitem.PlugSelectableCard
import app.plugbrain.android.ui.designsystem.components.slider.PlugSnapSlider
import app.plugbrain.android.ui.designsystem.components.textfield.PlugTextField
import app.plugbrain.android.ui.habits.loopColor
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Minutes the reward slider snaps to and labels. */
val RewardSnapValues = listOf(0, 5, 10, 15, 20, 30, 45, 60)

/** Gate levels the level slider snaps to and labels. */
val LevelSnapValues = listOf(0, 1, 2, 3, 4, 5)

@Composable
internal fun HabitEditorFields(
  form: HabitForm,
  tags: List<String>,
  onChange: (HabitForm) -> Unit,
  modifier: Modifier = Modifier,
) {
  val resources = LocalResources.current
  Column(
    verticalArrangement = Arrangement.spacedBy(24.dp),
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
  ) {
    PlugTextField(
      value = form.name,
      onValueChange = { onChange(form.copy(name = it)) },
      label = stringResource(R.string.habit_editor_name),
      isError = form.showErrors && form.isNameMissing,
      supportingText = stringResource(R.string.habit_editor_name_missing).takeIf { form.showErrors && form.isNameMissing },
    )
    TagField(tag = form.tag, tags = tags, onChange = { onChange(form.copy(tag = it)) })
    ColorPicker(selected = form.color, onPick = { onChange(form.copy(color = it)) })
    KindPicker(isCounter = form.isCounter, onPick = { onChange(form.copy(isCounter = it)) })
    if (form.isCounter) {
      CounterFields(form = form, onChange = onChange)
    } else {
      PlugTextField(
        value = form.text,
        onValueChange = { onChange(form.copy(text = it)) },
        label = stringResource(R.string.habit_editor_what),
        placeholder = stringResource(R.string.habit_editor_what_hint),
        singleLine = false,
      )
    }
    ScheduleSection(form = form, onChange = onChange)
    TimeSection(form = form, onChange = onChange)
    SnapSection(
      title = stringResource(R.string.habit_editor_reward),
      valueText = rewardText(resources, form.rewardMinutes),
      value = form.rewardMinutes,
      snapValues = RewardSnapValues,
      onValueChange = { onChange(form.copy(rewardMinutes = it)) },
      valueDescription = { rewardText(resources, it) },
      description = stringResource(R.string.habit_editor_reward_description),
    )
    if (form.isCounter) {
      SnapSection(
        title = stringResource(R.string.habit_editor_level),
        valueText = stringResource(R.string.habit_editor_level_value, form.level),
        value = form.level,
        snapValues = LevelSnapValues,
        onValueChange = { onChange(form.copy(level = it)) },
        valueDescription = { it.toString() },
        description = stringResource(R.string.habit_editor_level_description),
      )
    }
  }
}

@Composable
internal fun SectionTitle(text: String) {
  Text(text = text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// The tag as typed, and the other habits' tags to pick with a tap.
@Composable
private fun TagField(
  tag: String,
  tags: List<String>,
  onChange: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    PlugTextField(
      value = tag,
      onValueChange = onChange,
      label = stringResource(R.string.habit_editor_tag),
      placeholder = stringResource(R.string.habit_editor_tag_hint),
      supportingText = stringResource(R.string.habit_editor_tag_description),
    )
    val others = tags.filterNot { it == tag.trim() }
    if (others.isNotEmpty()) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        others.forEach { other ->
          SuggestionChip(
            onClick = { onChange(other) },
            label = { Text(text = other) },
            colors = SuggestionChipDefaults.suggestionChipColors(labelColor = MaterialTheme.colorScheme.onSurface),
          )
        }
      }
    }
  }
}

// Loop's palette, as round swatches; the one picked has a tick.
@Composable
private fun ColorPicker(
  selected: String,
  onPick: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.habit_editor_color))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      HabitColors.forEachIndexed { index, hex ->
        val description = stringResource(R.string.habit_editor_color_option, index + 1, HabitColors.size)
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(loopColor(hex) ?: MaterialTheme.colorScheme.primary)
            .selectable(selected = hex.equals(selected, ignoreCase = true), role = Role.RadioButton, onClick = { onPick(hex) })
            .semantics { contentDescription = description },
        ) {
          if (hex.equals(selected, ignoreCase = true)) {
            Icon(imageVector = Icons.Rounded.Check, contentDescription = null, tint = Color.White)
          }
        }
      }
    }
  }
}

@Composable
private fun KindPicker(
  isCounter: Boolean,
  onPick: (isCounter: Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.habit_editor_kind))
    PlugSelectableCard(
      title = stringResource(R.string.habit_editor_counter),
      icon = Icons.Rounded.TouchApp,
      isSelected = isCounter,
      onClick = { onPick(true) },
      description = stringResource(R.string.habit_editor_counter_description),
    )
    PlugSelectableCard(
      title = stringResource(R.string.habit_editor_confirm),
      icon = Icons.Rounded.TaskAlt,
      isSelected = !isCounter,
      onClick = { onPick(false) },
      description = stringResource(R.string.habit_editor_confirm_description),
    )
  }
}

@Composable
private fun CounterFields(
  form: HabitForm,
  onChange: (HabitForm) -> Unit,
) {
  val showPhraseError = form.showErrors && form.isPhraseMissing
  val showTargetError = form.showErrors && form.isTargetInvalid
  PlugTextField(
    value = form.text,
    onValueChange = { onChange(form.copy(text = it)) },
    label = stringResource(R.string.habit_editor_phrase),
    singleLine = false,
    isError = showPhraseError,
    supportingText = stringResource(R.string.habit_editor_phrase_missing).takeIf { showPhraseError },
  )
  PlugTextField(
    value = form.target,
    onValueChange = { onChange(form.copy(target = it.filter(Char::isDigit))) },
    label = stringResource(R.string.habit_editor_target),
    keyboardType = KeyboardType.Number,
    isError = showTargetError,
    supportingText = stringResource(R.string.habit_editor_target_invalid, MAX_COUNTER_TARGET).takeIf { showTargetError },
  )
}

// A switch for a time of day, then the two times to pick.
@Composable
private fun TimeSection(
  form: HabitForm,
  onChange: (HabitForm) -> Unit,
) {
  var picking by rememberSaveable { mutableStateOf<TimeEnd?>(null) }
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.habit_editor_time))
    SwitchRow(
      title = stringResource(R.string.habit_editor_timed),
      description = stringResource(R.string.habit_editor_timed_description),
      checked = form.isTimed,
      onCheckedChange = { onChange(form.copy(isTimed = it)) },
    )
    if (form.isTimed) {
      val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        PlugButtonSecondary(
          text = stringResource(R.string.habit_editor_from, form.start.format(format)),
          onClick = { picking = TimeEnd.START },
          modifier = Modifier.weight(1f),
        )
        PlugButtonSecondary(
          text = stringResource(R.string.habit_editor_until, form.end.format(format)),
          onClick = { picking = TimeEnd.END },
          modifier = Modifier.weight(1f),
        )
      }
      if (form.showErrors && form.isWindowEmpty) {
        Text(
          text = stringResource(R.string.habit_editor_window_invalid),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
  picking?.let { end ->
    TimePickerDialog(
      time = if (end == TimeEnd.START) form.start else form.end,
      onPick = { time ->
        onChange(if (end == TimeEnd.START) form.copy(start = time) else form.copy(end = time))
        picking = null
      },
      onDismiss = { picking = null },
    )
  }
}

private enum class TimeEnd { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
  time: LocalTime,
  onPick: (LocalTime) -> Unit,
  onDismiss: () -> Unit,
) {
  val state = rememberTimePickerState(
    initialHour = time.hour,
    initialMinute = time.minute,
    is24Hour = DateFormat.is24HourFormat(LocalContext.current),
  )
  AlertDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) {
        Text(text = stringResource(R.string.habit_editor_time_ok))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.habit_editor_cancel)) }
    },
    text = { TimePicker(state = state) },
    containerColor = MaterialTheme.colorScheme.surface,
  )
}

// A setting to turn on or off: what it is, what it does, and its switch.
@Composable
internal fun SwitchRow(
  title: String,
  description: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Column(modifier = Modifier.weight(1f)) {
      Text(text = title, style = MaterialTheme.typography.bodyLarge)
      Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      // The theme sets no secondaryContainer or surfaceContainer, the switch's defaults.
      colors = SwitchDefaults.colors(
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
      ),
    )
  }
}

// A title, the value picked, a slider and what the setting does. No title inside another section.
@Composable
internal fun SnapSection(
  title: String?,
  valueText: String,
  value: Int,
  snapValues: List<Int>,
  onValueChange: (Int) -> Unit,
  valueDescription: (Int) -> String,
  description: String,
  label: (Int) -> String = { it.toString() },
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    title?.let { SectionTitle(it) }
    Text(text = valueText, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
    PlugSnapSlider(value = value, snapValues = snapValues, onValueChange = onValueChange, valueDescription = valueDescription, label = label)
    Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

// From resources rather than stringResource, so the slider's descriptions can use it too.
private fun rewardText(resources: Resources, minutes: Int): String =
  if (minutes == 0) resources.getString(R.string.habit_editor_reward_none) else resources.getString(R.string.widget_bank_minutes, minutes)
