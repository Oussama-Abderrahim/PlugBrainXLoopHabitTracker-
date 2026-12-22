package app.plugbrain.android.ui.habits.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.season.Season
import app.plugbrain.android.ui.designsystem.components.listitem.PlugSelectableCard
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.time.temporal.WeekFields

/** Times a week the weekly slider snaps to. */
val TimesPerWeekSnapValues = listOf(1, 2, 3, 4, 5, 6)

/** Times a month the monthly slider snaps to. */
val TimesPerMonthSnapValues = listOf(1, 2, 3, 4, 5, 6, 8, 10, 12, 15, 20)

/**
 * How often the habit is due: every day, on set days, a few times a week or a month, or Loop's own
 * frequency when it's none of those. Then whether it's a must or a bonus, and whether it's only for
 * Ramadan: its days, its nights, or the last ten nights.
 */
@Composable
internal fun ScheduleSection(
  form: HabitForm,
  onChange: (HabitForm) -> Unit,
) {
  val resources = LocalResources.current
  val locale = LocalConfiguration.current.locales[0]
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    SectionTitle(stringResource(R.string.habit_editor_schedule))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
      HowOften.entries.filter { it != HowOften.LOOP || form.howOften == HowOften.LOOP }.forEach { choice ->
        PlugSelectableCard(
          title = howOftenTitle(choice, form.loopFrequency),
          icon = howOftenIcon(choice),
          isSelected = form.howOften == choice,
          onClick = { onChange(form.copy(howOften = choice)) },
        )
      }
    }
    when (form.howOften) {
      HowOften.WEEKDAYS -> WeekdayPicker(form.weekdays, form.showErrors && form.isWeekdaysMissing) { onChange(form.copy(weekdays = it)) }
      HowOften.WEEKLY -> SnapSection(
        title = null,
        valueText = pluralStringResource(R.plurals.habit_editor_times_week, form.timesPerWeek, form.timesPerWeek),
        value = form.timesPerWeek,
        snapValues = TimesPerWeekSnapValues,
        onValueChange = { onChange(form.copy(timesPerWeek = it)) },
        valueDescription = { resources.getQuantityString(R.plurals.habit_editor_times_week, it, it) },
        description = stringResource(R.string.habit_editor_weekly_description, WeekFields.of(locale).firstDayOfWeek.getDisplayName(TextStyle.FULL, locale)),
      )
      HowOften.MONTHLY -> SnapSection(
        title = null,
        valueText = pluralStringResource(R.plurals.habit_editor_times_month, form.timesPerMonth, form.timesPerMonth),
        value = form.timesPerMonth,
        // A count from Loop the slider doesn't have stays where it is.
        snapValues = (TimesPerMonthSnapValues + form.timesPerMonth).distinct().sorted(),
        onValueChange = { onChange(form.copy(timesPerMonth = it)) },
        valueDescription = { resources.getQuantityString(R.plurals.habit_editor_times_month, it, it) },
        description = stringResource(R.string.habit_editor_monthly_description),
      )
      HowOften.DAILY, HowOften.LOOP -> Unit
    }
    SwitchRow(
      title = stringResource(R.string.habit_editor_bonus),
      description = stringResource(R.string.habit_editor_bonus_description),
      checked = form.isBonus,
      onCheckedChange = { onChange(form.copy(isBonus = it)) },
    )
    SwitchRow(
      title = stringResource(R.string.habit_editor_ramadan),
      description = stringResource(R.string.habit_editor_ramadan_description),
      checked = form.season != null,
      onCheckedChange = { onChange(form.copy(season = if (it) Season.RAMADAN_DAYS else null)) },
    )
    if (form.season != null) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
        Season.entries.forEach { season ->
          PlugSelectableCard(
            title = seasonTitle(season),
            icon = if (season == Season.RAMADAN_DAYS) Icons.Rounded.WbSunny else Icons.Rounded.Bedtime,
            isSelected = form.season == season,
            onClick = { onChange(form.copy(season = season)) },
          )
        }
      }
    }
  }
}

@Composable
private fun seasonTitle(season: Season): String = stringResource(
  when (season) {
    Season.RAMADAN_DAYS -> R.string.habit_editor_ramadan_days
    Season.RAMADAN_NIGHTS -> R.string.habit_editor_ramadan_nights
    Season.LAST_TEN_NIGHTS -> R.string.habit_editor_ramadan_last_ten
  },
)

@Composable
private fun howOftenTitle(choice: HowOften, loopFrequency: Pair<Int, Int>): String = when (choice) {
  HowOften.DAILY -> stringResource(R.string.habit_editor_daily)
  HowOften.WEEKDAYS -> stringResource(R.string.habit_editor_weekdays)
  HowOften.WEEKLY -> stringResource(R.string.habit_editor_weekly)
  HowOften.MONTHLY -> stringResource(R.string.habit_editor_monthly)
  HowOften.LOOP -> pluralStringResource(R.plurals.habit_editor_loop_frequency, loopFrequency.second, loopFrequency.first, loopFrequency.second)
}

private fun howOftenIcon(choice: HowOften) = when (choice) {
  HowOften.DAILY -> Icons.Rounded.Today
  HowOften.WEEKDAYS -> Icons.Rounded.EventRepeat
  HowOften.WEEKLY -> Icons.Rounded.DateRange
  HowOften.MONTHLY -> Icons.Rounded.CalendarMonth
  HowOften.LOOP -> Icons.Rounded.Sync
}

// The days of the week from the locale's first, as round toggles with the day's initial.
@Composable
private fun WeekdayPicker(
  selected: Set<DayOfWeek>,
  showError: Boolean,
  onChange: (Set<DayOfWeek>) -> Unit,
) {
  val locale = LocalConfiguration.current.locales[0]
  val first = WeekFields.of(locale).firstDayOfWeek
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
      List(DayOfWeek.entries.size) { first.plus(it.toLong()) }.forEach { day ->
        val isOn = day in selected
        val name = day.getDisplayName(TextStyle.FULL, locale)
        val color = if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .weight(1f)
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (isOn) MaterialTheme.colorScheme.primary else Color.Transparent)
            .border(1.dp, color, CircleShape)
            .semantics { contentDescription = name }
            .toggleable(value = isOn, role = Role.Checkbox) { onChange(if (it) selected + day else selected - day) },
        ) {
          Text(
            text = day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
            style = MaterialTheme.typography.labelLarge,
            color = if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clearAndSetSemantics { },
          )
        }
      }
    }
    if (showError) {
      Text(
        text = stringResource(R.string.habit_editor_weekdays_missing),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}
