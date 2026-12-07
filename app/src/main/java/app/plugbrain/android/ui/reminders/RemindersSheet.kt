package app.plugbrain.android.ui.reminders

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonTertiary
import app.plugbrain.android.ui.designsystem.components.sheetdrawer.PlugBottomSheetDrawer
import app.plugbrain.android.ui.designsystem.components.slider.PlugSnapSlider
import app.plugbrain.android.ui.habits.editor.SectionTitle
import app.plugbrain.android.ui.habits.editor.SnapSection
import app.plugbrain.android.ui.habits.editor.SwitchRow
import app.plugbrain.android.ui.today.healthColor
import java.time.LocalTime

// The times to pick, as quarter hours after midnight: the slider goes in quarters between the hours.
private val CheckInQuarters = (17..23).map { it * QUARTERS_PER_HOUR }
private val QuietFromQuarters = (20..25).map { it * QUARTERS_PER_HOUR }
private val QuietUntilQuarters = (4..10).map { it * QUARTERS_PER_HOUR }
private val PerDayValues = (1..5).toList()
private const val CHIP_ALPHA = 0.16f

/**
 * The reminders: on or off, which ones, the evening check-in's time, the most a day, the quiet hours,
 * the tags to remind about, and the habits muted from a reminder. Nothing is saved until [onSave],
 * with the habits unmuted. [onAllow] asks Android to let the app notify.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersSheet(
  state: RemindersState,
  onSave: (ReminderSettings, Set<String>) -> Unit,
  onAllow: () -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
  sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
) {
  var settings by remember { mutableStateOf(state.settings) }
  var unmuted by remember { mutableStateOf(emptySet<String>()) }
  PlugBottomSheetDrawer(
    title = {
      Text(
        text = stringResource(R.string.reminders_title),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
      )
    },
    primaryCtaText = stringResource(R.string.app_limit_sheet_save),
    primaryCtaAction = { onSave(settings, unmuted) },
    secondaryCtaText = null,
    onDismiss = onDismiss,
    sheetState = sheetState,
    modifier = modifier,
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(20.dp),
      modifier = Modifier
        .weight(1f, fill = false)
        .verticalScroll(rememberScrollState()),
    ) {
      SwitchRow(
        title = stringResource(R.string.reminders_on),
        description = pluralStringResource(R.plurals.reminders_on_description, settings.perDay, settings.perDay),
        checked = settings.isOn,
        onCheckedChange = { settings = settings.copy(isOn = it) },
      )
      if (settings.isOn && !state.canNotify) NotAllowed(onAllow)
      if (settings.isOn) {
        KindsSection(settings) { settings = it }
        PerDaySection(settings) { settings = it }
        QuietSection(settings) { settings = it }
        if (state.tags.isNotEmpty()) TagsSection(state.tags, settings) { settings = it }
        val muted = state.muted.filterNot { it.id in unmuted }
        if (muted.isNotEmpty()) MutedSection(muted) { unmuted = unmuted + it }
      }
    }
  }
}

/** "Off", "Check-in at 21:00, at most 2 a day", for the Limits tab; null until it's known. */
@Composable
fun remindersSummaryText(state: RemindersState?): String? {
  val settings = state?.settings ?: return null
  val checkIn = settings.checkIn
  return when {
    !settings.isOn -> stringResource(R.string.reminders_off)
    !state.canNotify -> stringResource(R.string.reminders_not_allowed)
    checkIn != null -> pluralStringResource(R.plurals.reminders_summary_check_in, settings.perDay, timeText(checkIn), settings.perDay)
    else -> pluralStringResource(R.plurals.reminders_summary, settings.perDay, settings.perDay)
  }
}

@Composable
private fun NotAllowed(onAllow: () -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = stringResource(R.string.reminders_not_allowed_description),
      style = MaterialTheme.typography.bodyMedium,
      // The theme's error red is too dark to read on the dark surface.
      color = healthColor(HabitHealth.BEHIND) ?: MaterialTheme.colorScheme.error,
    )
    PlugButtonSecondary(text = stringResource(R.string.reminders_allow), onClick = onAllow, modifier = Modifier.fillMaxWidth())
  }
}

// Which reminders, and the check-in's time under its switch.
@Composable
private fun KindsSection(
  settings: ReminderSettings,
  onChange: (ReminderSettings) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SwitchRow(
      title = stringResource(R.string.reminders_check_in),
      description = stringResource(R.string.reminders_check_in_description),
      checked = settings.checkIn != null,
      onCheckedChange = { onChange(settings.copy(checkIn = if (it) ReminderSettings.DEFAULT_CHECK_IN else null)) },
    )
    settings.checkIn?.let { time ->
      val format = timeFormat()
      val hours = hourFormat()
      SnapSection(
        title = null,
        valueText = time.format(format),
        value = quarterOf(time, CheckInQuarters),
        snapValues = CheckInQuarters,
        onValueChange = { onChange(settings.copy(checkIn = timeOf(it))) },
        valueDescription = { timeOf(it).format(format) },
        label = { timeOf(it).format(hours) },
        description = stringResource(R.string.reminders_check_in_time_description),
      )
    }
    SwitchRow(
      title = stringResource(R.string.reminders_window),
      description = stringResource(R.string.reminders_window_description),
      checked = settings.beforeWindowEnds,
      onCheckedChange = { onChange(settings.copy(beforeWindowEnds = it)) },
    )
    SwitchRow(
      title = stringResource(R.string.reminders_slipping),
      description = stringResource(R.string.reminders_slipping_description),
      checked = settings.whenSlipping,
      onCheckedChange = { onChange(settings.copy(whenSlipping = it)) },
    )
  }
}

@Composable
private fun PerDaySection(
  settings: ReminderSettings,
  onChange: (ReminderSettings) -> Unit,
) {
  SnapSection(
    title = stringResource(R.string.reminders_per_day),
    valueText = pluralStringResource(R.plurals.reminders_per_day_value, settings.perDay, settings.perDay),
    value = settings.perDay,
    snapValues = PerDayValues,
    onValueChange = { onChange(settings.copy(perDay = it)) },
    valueDescription = { it.toString() },
    description = stringResource(
      if (settings.checkIn != null) R.string.reminders_per_day_check_in_description else R.string.reminders_per_day_description,
    ),
  )
}

// From and until, each on its slider: the start in the evening or the night, the end in the morning.
@Composable
private fun QuietSection(
  settings: ReminderSettings,
  onChange: (ReminderSettings) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    SectionTitle(stringResource(R.string.reminders_quiet))
    Text(
      text = stringResource(R.string.reminders_quiet_value, timeText(settings.quietFrom), timeText(settings.quietUntil)),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.primary,
    )
    QuietSlider(R.string.reminders_quiet_from, settings.quietFrom, QuietFromQuarters) { onChange(settings.copy(quietFrom = it)) }
    QuietSlider(R.string.reminders_quiet_until, settings.quietUntil, QuietUntilQuarters) { onChange(settings.copy(quietUntil = it)) }
    Text(
      text = stringResource(R.string.reminders_quiet_description),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun QuietSlider(
  @StringRes title: Int,
  time: LocalTime,
  quarters: List<Int>,
  onChange: (LocalTime) -> Unit,
) {
  val format = timeFormat()
  val hours = hourFormat()
  Column {
    Text(text = stringResource(title), style = MaterialTheme.typography.bodyMedium)
    PlugSnapSlider(
      value = quarterOf(time, quarters),
      snapValues = quarters,
      onValueChange = { onChange(timeOf(it)) },
      valueDescription = { timeOf(it).format(format) },
      label = { timeOf(it).format(hours) },
    )
  }
}

// A chip per tag, on while it's reminded about.
@Composable
private fun TagsSection(
  tags: List<String>,
  settings: ReminderSettings,
  onChange: (ReminderSettings) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.reminders_tags))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      tags.forEach { tag ->
        val isOn = tag !in settings.mutedTags
        FilterChip(
          selected = isOn,
          onClick = { onChange(settings.copy(mutedTags = if (isOn) settings.mutedTags + tag else settings.mutedTags - tag)) },
          label = { Text(text = tag) },
          // The theme sets no secondaryContainer, the chip's default when selected.
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = CHIP_ALPHA),
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
          ),
        )
      }
    }
    Text(
      text = stringResource(R.string.reminders_tags_description),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun MutedSection(
  muted: List<MutedHabit>,
  onUnmute: (String) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    SectionTitle(stringResource(R.string.reminders_muted))
    muted.forEach { habit ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Text(text = habit.name, style = MaterialTheme.typography.bodyLarge)
          Text(
            text = stringResource(R.string.reminders_muted_until, dateText(habit.until)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        PlugButtonTertiary(text = stringResource(R.string.reminders_unmute), onClick = { onUnmute(habit.id) })
      }
    }
  }
}
