package app.plugbrain.android.ui.today

import android.content.res.Resources
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.BrainLevel
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.ui.theme.Warning500
import java.text.NumberFormat

// The game's own colors beside the app's teal: gold for XP, green and amber for health.
private val XpGoldLight = Color(0xFFB77F00)
private val XpGoldDark = Color(0xFFF2B935)
private val ThrivingLight = Color(0xFF0AAC23)
private val ThrivingDark = Color(0xFF2FC94A)
private val SlippingDark = Color(0xFFFBB315)
private val BehindDark = Color(0xFFF06A6A)
private val FlameLight = Color(0xFFE5773F)
private val FlameDark = Color(0xFFF18A59)
private const val HALF = 0.5f
private const val TRACK_ALPHA = 0.2f

// The theme has no flag for dark, and a screen can force either: judged from the background.
@Composable
private fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < HALF

@Composable
internal fun xpColor(): Color = if (isDark()) XpGoldDark else XpGoldLight

@Composable
internal fun flameColor(): Color = if (isDark()) FlameDark else FlameLight

/** The dot of a habit's health, or null for a steady one, which needs none. */
@Composable
internal fun healthColor(health: HabitHealth): Color? = when (health) {
  HabitHealth.THRIVING -> if (isDark()) ThrivingDark else ThrivingLight
  HabitHealth.STEADY -> null
  HabitHealth.SLIPPING -> if (isDark()) SlippingDark else Warning500
  HabitHealth.BEHIND -> if (isDark()) BehindDark else MaterialTheme.colorScheme.error
}

/** A missed day's ✗: the red of a habit falling behind, as in a habit's calendar. */
@Composable
internal fun missedColor(): Color = healthColor(HabitHealth.BEHIND) ?: MaterialTheme.colorScheme.error

/** A habit's health in a word, so it's never told by color alone. */
@Composable
internal fun healthText(health: HabitHealth): String = stringResource(
  when (health) {
    HabitHealth.THRIVING -> R.string.today_health_thriving
    HabitHealth.STEADY -> R.string.today_health_steady
    HabitHealth.SLIPPING -> R.string.today_health_slipping
    HabitHealth.BEHIND -> R.string.today_health_behind
  },
)

/** The title of [level], the last one past the end of the list. */
fun brainTitle(resources: Resources, level: BrainLevel): String =
  resources.getStringArray(R.array.brain_titles).let { it[level.titleIndex.coerceAtMost(it.lastIndex)] }

/** What a tick won, as a toast: "Full row: Prayers. +100 XP", "Brain level 13: Disciplined". */
fun gameMessage(resources: Resources, event: GameEvent): String = when (event) {
  is FullRow -> event.tag?.let { resources.getString(R.string.game_full_row, it, event.xp) }
    ?: resources.getString(R.string.game_full_row_untagged, event.xp)
  GameEvent.PerfectDay -> resources.getString(R.string.game_perfect_day, BrainGame.PERFECT_DAY_XP)
  is GameEvent.LevelUp -> resources.getString(R.string.game_level_up, event.level, brainTitle(resources, BrainLevel(event.level, 0)))
}

/**
 * The Brain: its level and title, the XP bar to the next level, and the perfect days in a row.
 * Everything done since the day it counts from counts, Loop's history too. A tap opens the Brain
 * report.
 */
@Composable
internal fun BrainCard(
  level: BrainLevel,
  perfectDays: Int,
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
) {
  val numbers = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0])
  val gold = xpColor()
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .then(
        if (onClick != null) Modifier.clickable(onClickLabel = stringResource(R.string.brain_report_open), onClick = onClick) else Modifier,
      ),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
      FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(
          text = stringResource(R.string.brain_level, level.level, brainTitle(LocalResources.current, level)),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (perfectDays > 0) {
          Text(
            text = pluralStringResource(R.plurals.brain_perfect_days, perfectDays, perfectDays),
            style = MaterialTheme.typography.labelLarge,
            color = flameColor(),
          )
        }
      }
      LinearProgressIndicator(
        progress = { level.progress },
        color = gold,
        trackColor = gold.copy(alpha = TRACK_ALPHA),
        gapSize = 0.dp,
        drawStopIndicator = {},
        modifier = Modifier
          .fillMaxWidth()
          .height(8.dp),
      )
      Text(
        text = stringResource(
          R.string.brain_xp,
          numbers.format(level.xp - level.levelStartXp),
          numbers.format(level.nextLevelXp - level.levelStartXp),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
