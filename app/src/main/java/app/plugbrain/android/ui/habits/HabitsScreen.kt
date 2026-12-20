package app.plugbrain.android.ui.habits

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.habits.presentation.HabitRow
import app.plugbrain.android.ui.habits.presentation.HabitsState
import app.plugbrain.android.ui.theme.PlugBrainTheme
import app.plugbrain.android.util.firstDayOfWeek
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

// Loop shows numerical amounts multiplied by 1000.
private const val NUMERICAL_SCALE = 1000

/**
 * The habits' past days, like Loop's own list: each habit in its color with its score, and its last
 * days to tap through done and not done. A new habit and Loop's import are here too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreen(
  state: HabitsState?,
  onToggle: (habitId: String, day: Long) -> Unit,
  onImportClick: () -> Unit,
  onAddClick: () -> Unit,
  onOpenClick: (habitId: String) -> Unit,
  modifier: Modifier = Modifier,
  onClose: () -> Unit = {},
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.habits_history_title), style = MaterialTheme.typography.headlineMedium) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.habit_page_back))
          }
        },
        actions = {
          if (!state?.rows.isNullOrEmpty()) {
            IconButton(onClick = onImportClick) {
              Icon(
                imageVector = Icons.Rounded.FileDownload,
                contentDescription = stringResource(R.string.habits_import),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        text = { Text(text = stringResource(R.string.habits_new)) },
        icon = { Icon(imageVector = Icons.Rounded.Add, contentDescription = null) },
        onClick = onAddClick,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    when {
      state == null -> Unit
      state.rows.isEmpty() -> EmptyHabits(onImportClick = onImportClick, modifier = Modifier.padding(innerPadding))
      else -> LazyColumn(
        // Room at the bottom for the last habit to scroll above the "New habit" button.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        item { DaysHeader(days = state.days) }
        items(state.rows, key = { it.id }) { row ->
          HabitRowItem(row = row, days = state.days, onToggle = onToggle, onOpen = { onOpenClick(row.id) })
        }
      }
    }
  }
}

// The days above the check marks, in the same columns: "THU" over "26".
@Composable
private fun DaysHeader(days: List<Long>) {
  val locale = LocalConfiguration.current.locales[0]
  Row(modifier = Modifier.fillMaxWidth().padding(end = RowEndPadding)) {
    Spacer(modifier = Modifier.weight(1f))
    days.forEach { day ->
      val date = LocalDate.ofEpochDay(day)
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(CellWidth),
      ) {
        Text(
          text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).uppercase(locale),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = date.dayOfMonth.toString(),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun HabitRowItem(
  row: HabitRow,
  days: List<Long>,
  onToggle: (habitId: String, day: Long) -> Unit,
  onOpen: () -> Unit,
) {
  val color = loopColor(row.color) ?: MaterialTheme.colorScheme.primary
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      // At least a cell high, and taller when the name or the details need two lines.
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = RowHeight)
        .height(IntrinsicSize.Min)
        .padding(start = 12.dp, end = RowEndPadding),
    ) {
      CircularProgressIndicator(
        progress = { row.score },
        color = color,
        trackColor = color.copy(alpha = 0.2f),
        strokeWidth = 3.dp,
        gapSize = 0.dp,
        modifier = Modifier.size(20.dp),
      )
      Column(
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .clickable(onClickLabel = stringResource(R.string.habit_page_open), onClick = onOpen)
          .padding(horizontal = 12.dp, vertical = 6.dp),
      ) {
        Text(
          text = row.name,
          color = color,
          style = MaterialTheme.typography.bodyLarge,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        val details = habitDetails(row)
        if (details.isNotEmpty()) {
          Text(
            text = details,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            // Room for the schedule after a time of day.
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      row.values.forEachIndexed { index, value ->
        val day = days[index]
        CheckCell(
          value = value,
          isNumerical = row.isNumerical,
          color = color,
          description = cellDescription(value, day),
          onClick = { onToggle(row.id, day) },
        )
      }
    }
  }
}

@Composable
private fun CheckCell(
  value: Int?,
  isNumerical: Boolean,
  color: Color,
  description: String,
  onClick: () -> Unit,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .width(CellWidth)
      .height(RowHeight)
      // Amounts of numerical habits are entered in Loop for now.
      .clickable(enabled = !isNumerical, onClickLabel = stringResource(R.string.habits_change), onClick = onClick)
      .semantics { contentDescription = description },
  ) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    when {
      isNumerical && value != null && value >= 0 -> Text(
        text = (value / NUMERICAL_SCALE).toString(),
        style = MaterialTheme.typography.labelLarge,
        color = color,
      )
      value == Checkmark.YES_MANUAL -> Icon(Icons.Rounded.Check, contentDescription = null, tint = color)
      value == Checkmark.YES_AUTO -> Icon(Icons.Rounded.Check, contentDescription = null, tint = color.copy(alpha = 0.4f))
      value == Checkmark.NO -> Icon(Icons.Rounded.Close, contentDescription = null, tint = muted)
      value == Checkmark.SKIP -> Icon(Icons.Rounded.Remove, contentDescription = null, tint = muted)
      // Faint, as in Loop: an unmarked day shouldn't look louder than a marked one.
      else -> Text(text = "?", style = MaterialTheme.typography.titleMedium, color = muted.copy(alpha = 0.5f))
    }
  }
}

/** "×100 · +10 min · until 12:00 · 3× a week · bonus": how the habit is done, what it earns, and when. */
@Composable
private fun habitDetails(row: HabitRow): String =
  listOfNotNull(
    row.counterTarget?.let { stringResource(R.string.habits_row_counter, it) },
    row.rewardMinutes.takeIf { it > 0 }?.let { stringResource(R.string.habits_row_reward, it) },
    row.window?.let { timeWindowText(it) },
    scheduleText(row.schedule),
    stringResource(R.string.habits_row_bonus).takeIf { row.isBonus },
  ).joinToString(" · ")

/** "Mon, Wed, Fri", "3× a week", "2× a month", or Loop's "1 in 2 days"; null every day. */
@Composable
internal fun scheduleText(schedule: HabitSchedule): String? {
  val locale = LocalConfiguration.current.locales[0]
  val first = firstDayOfWeek(locale)
  return when (schedule.kind) {
    HabitSchedule.Kind.DAILY -> null
    HabitSchedule.Kind.WEEKDAYS ->
      schedule.weekdays.sortedBy { (it.value - first.value + DayOfWeek.entries.size) % DayOfWeek.entries.size }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, locale) }
    HabitSchedule.Kind.WEEKLY -> pluralStringResource(R.plurals.habits_row_week, schedule.times, schedule.times)
    HabitSchedule.Kind.MONTHLY -> pluralStringResource(R.plurals.habits_row_month, schedule.times, schedule.times)
    HabitSchedule.Kind.OTHER -> pluralStringResource(R.plurals.habits_row_frequency, schedule.perDays, schedule.times, schedule.perDays)
  }
}

/** "until 12:00" for a window from midnight, or "09:00–11:30", in the user's time format. */
@Composable
internal fun timeWindowText(window: TimeWindow): String {
  val format = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(LocalConfiguration.current.locales[0])
  return if (window.start == LocalTime.MIDNIGHT) {
    stringResource(R.string.habits_row_until, window.end.format(format))
  } else {
    stringResource(R.string.habits_row_window, window.start.format(format), window.end.format(format))
  }
}

@Composable
private fun cellDescription(value: Int?, day: Long): String {
  val date = LocalDate.ofEpochDay(day)
  val dayName = "${date.dayOfWeek.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])} ${date.dayOfMonth}"
  return stringResource(
    when {
      Checkmark.isYes(value) -> R.string.habits_day_done
      value == Checkmark.NO -> R.string.habits_day_not_done
      value == Checkmark.SKIP -> R.string.habits_day_skipped
      else -> R.string.habits_day_unknown
    },
    dayName,
  )
}

@Composable
private fun EmptyHabits(
  onImportClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    modifier = modifier
      .fillMaxSize()
      .padding(horizontal = 32.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.TaskAlt,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(56.dp),
    )
    Text(
      text = stringResource(R.string.habits_empty_title),
      style = MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Text(
      text = stringResource(R.string.habits_empty_description),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    PlugButtonPrimary(
      text = stringResource(R.string.habits_import),
      onClick = onImportClick,
      icon = Icons.Rounded.FileDownload,
      modifier = Modifier.fillMaxWidth(),
    )
  }
}

/** Loop's "#RRGGBB" as a color; null when it isn't one. */
internal fun loopColor(hex: String): Color? =
  hex.removePrefix("#").takeIf { it.length == RGB_HEX_LENGTH }?.toLongOrNull(radix = 16)?.let { Color(OPAQUE or it) }

private const val RGB_HEX_LENGTH = 6
private const val OPAQUE = 0xFF000000
private val CellWidth = 44.dp
private val RowHeight = 56.dp
private val RowEndPadding = 4.dp

@Preview(showSystemUi = true)
@Composable
private fun HabitsScreenPreview() {
  PlugBrainTheme(dynamicColor = false) {
    HabitsScreen(
      state = HabitsState(
        days = (20_000L..20_003L).toList(),
        rows = listOf(
          HabitRow("a", "الظهر 🕌", "#388E3C", 0.7f, false, listOf(Checkmark.NO, 2, 2, null)),
          HabitRow("b", "📿 سبحان الله وبحمده", "#1976D2", 0.07f, false, listOf(null, 2, null, null)),
        ),
      ),
      onToggle = { _, _ -> },
      onImportClick = {},
      onAddClick = {},
      onOpenClick = {},
    )
  }
}

@Preview(name = "Empty", showSystemUi = true)
@Composable
private fun HabitsScreenEmptyPreview() {
  PlugBrainTheme(dynamicColor = false) {
    HabitsScreen(state = HabitsState(emptyList(), emptyList()), onToggle = { _, _ -> }, onImportClick = {}, onAddClick = {}, onOpenClick = {})
  }
}
