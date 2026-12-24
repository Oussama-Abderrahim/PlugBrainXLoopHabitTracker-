package app.plugbrain.android.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.away.Away
import app.plugbrain.android.habits.away.Comeback
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonSecondary
import app.plugbrain.android.ui.today.presentation.AwayState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val AWAY_ALPHA = 0.10f
private const val PERCENT = 100
private val SkyLight = Color(0xFF039BE5)
private val SkyDark = Color(0xFF81D4FA)
private val SproutLight = Color(0xFF388E3C)
private val SproutDark = Color(0xFFA5D6A7)

/**
 * Away now: until when, that the musts still cost their minutes while streaks wait, "I'm back" to
 * end it today, and Change for the days away.
 */
@Composable
internal fun AwayCard(
  state: AwayState,
  onBack: () -> Unit,
  onChange: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val color = if (isDark()) SkyDark else SkyLight
  TintedCard(color, modifier) {
    Text(text = stringResource(R.string.away_until, longDate(state.stretch.last)), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    Text(text = stringResource(R.string.away_text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      PlugButtonSecondary(text = stringResource(R.string.away_back), onClick = onBack)
      TextButton(onClick = onChange) { Text(text = stringResource(R.string.away_change)) }
    }
  }
}

/**
 * The comeback week after days away: which day of it, the days at the pace kept before leaving (three
 * make it), what today needs, and the streaks that waited. A word to get going on its first day.
 */
@Composable
internal fun ComebackCard(
  comeback: Comeback,
  doneToday: Int,
  dueToday: Int,
  modifier: Modifier = Modifier,
) {
  val color = if (isDark()) SproutDark else SproutLight
  TintedCard(color, modifier) {
    Text(
      text = stringResource(R.string.comeback_title, comeback.day, Away.COMEBACK_DAYS),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
    PaceBar(comeback.daysOnPace, color)
    Text(
      text = when {
        comeback.isBackOnPace -> stringResource(R.string.comeback_done)
        comeback.day == 1 && comeback.daysOnPace == 0 -> stringResource(R.string.comeback_first)
        else -> pluralStringResource(
          R.plurals.comeback_progress,
          comeback.daysOnPace,
          comeback.daysOnPace,
          Comeback.DAYS_TO_PACE,
          (comeback.pace * PERCENT).roundToInt(),
          doneToday,
          if (dueToday > 0) Comeback.needed(dueToday, comeback.pace) else 0,
        )
      },
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (comeback.held.isNotEmpty()) {
      val resources = LocalResources.current
      val held = comeback.held.joinToString(", ") { resources.getQuantityString(R.plurals.welcome_streak, it.days, isolated(it.name), it.days) }
      Text(text = stringResource(R.string.comeback_held, held), style = MaterialTheme.typography.bodySmall, color = color)
    }
  }
}

// The days at pace so far, of the three the comeback asks for.
@Composable
private fun PaceBar(daysOnPace: Int, color: Color) {
  Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().clearAndSetSemantics {}) {
    repeat(Comeback.DAYS_TO_PACE) { index ->
      Box(
        modifier = Modifier
          .weight(1f)
          .height(6.dp)
          .background(if (index < daysOnPace) color else color.copy(alpha = AWAY_ALPHA * 2), RoundedCornerShape(3.dp)),
      )
    }
  }
}

@Composable
private fun TintedCard(color: Color, modifier: Modifier, content: @Composable () -> Unit) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = color.copy(alpha = AWAY_ALPHA),
    border = BorderStroke(1.dp, color),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) { content() }
  }
}

/** [text] kept apart from what's around it, so an Arabic name doesn't pull in the number after it. */
internal fun isolated(text: String): String = "\u2068$text\u2069"

// "Sunday, December 28".
@Composable
private fun longDate(day: Long): String =
  LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("EEEE, MMMM d", LocalConfiguration.current.locales[0] ?: Locale.ROOT))
