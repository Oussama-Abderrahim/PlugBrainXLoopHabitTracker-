package app.plugbrain.android.ui.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Badge
import app.plugbrain.android.habits.boss.Record
import app.plugbrain.android.habits.stats.BrainReport
import app.plugbrain.android.habits.stats.ReportSpan
import app.plugbrain.android.ui.boss.numberFormat
import app.plugbrain.android.ui.today.isDark
import app.plugbrain.android.ui.today.xpColor
import kotlin.math.roundToInt

private val Bronze = Color(0xFFB0703A)
private val SilverLight = Color(0xFF8E9399)
private val SilverDark = Color(0xFFC4C8CC)
private const val EMPTY_ALPHA = 0.15f
private const val PERCENT = 100

/** "Achievements", with the way to the trophy wall. */
@Composable
internal fun AchievementsTitle(onTrophies: () -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(
      text = stringResource(R.string.records_achievements),
      style = MaterialTheme.typography.titleMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
    TextButton(onClick = onTrophies) {
      Icon(imageVector = Icons.Rounded.EmojiEvents, contentDescription = null, tint = xpColor())
      Text(text = stringResource(R.string.boss_trophies), color = xpColor(), modifier = Modifier.padding(start = 6.dp))
    }
  }
}

/** Two achievements side by side, as tall as the taller. */
@Composable
internal fun BadgeRow(records: List<Record>) {
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
    records.forEach { BadgeCard(it, modifier = Modifier.weight(1f).fillMaxHeight()) }
    if (records.size == 1) Box(Modifier.weight(1f))
  }
}

// An achievement: its name, what it counts, how far, and its bronze, silver and gold.
@Composable
private fun BadgeCard(record: Record, modifier: Modifier = Modifier) {
  val numbers = numberFormat()
  val tierColor = tierColor(record.tier)
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, tierColor ?: MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(12.dp)) {
      Text(text = badgeName(record.badge), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      Text(text = badgeText(record.badge), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(
        text = record.next?.let { stringResource(R.string.records_progress, numbers.format(record.value), numbers.format(it)) }
          ?: numbers.format(record.value),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (tier in 1..record.badge.tiers.size) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(6.dp)
              .background(
                color = if (record.tier >= tier) tierColor(tier)!! else MaterialTheme.colorScheme.onSurface.copy(alpha = EMPTY_ALPHA),
                shape = RoundedCornerShape(3.dp),
              ),
          )
        }
      }
    }
  }
}

@Composable
private fun tierColor(tier: Int): Color? = when (tier) {
  0 -> null
  1 -> Bronze
  2 -> if (isDark()) SilverDark else SilverLight
  else -> xpColor()
}

@Composable
private fun badgeName(badge: Badge): String = stringResource(
  when (badge) {
    Badge.SLAYER -> R.string.badge_slayer
    Badge.TITAN_HUNTER -> R.string.badge_titan_hunter
    Badge.RAIDER -> R.string.badge_raider
    Badge.COMEBACK -> R.string.badge_comeback
    Badge.CLEAN_FINISH -> R.string.badge_clean_finish
    Badge.WEAK_SPOT -> R.string.badge_weak_spot
    Badge.PERFECTIONIST -> R.string.badge_perfectionist
    Badge.UNBROKEN -> R.string.badge_unbroken
    Badge.SAVED_BY_THE_SHIELD -> R.string.badge_saved_by_the_shield
    Badge.SAVER -> R.string.badge_saver
    Badge.ON_THE_UP -> R.string.badge_on_the_up
    Badge.NO_DEBT -> R.string.badge_no_debt
  },
)

@Composable
private fun badgeText(badge: Badge): String = stringResource(
  when (badge) {
    Badge.SLAYER -> R.string.badge_slayer_text
    Badge.TITAN_HUNTER -> R.string.badge_titan_hunter_text
    Badge.RAIDER -> R.string.badge_raider_text
    Badge.COMEBACK -> R.string.badge_comeback_text
    Badge.CLEAN_FINISH -> R.string.badge_clean_finish_text
    Badge.WEAK_SPOT -> R.string.badge_weak_spot_text
    Badge.PERFECTIONIST -> R.string.badge_perfectionist_text
    Badge.UNBROKEN -> R.string.badge_unbroken_text
    Badge.SAVED_BY_THE_SHIELD -> R.string.badge_saved_by_the_shield_text
    Badge.SAVER -> R.string.badge_saver_text
    Badge.ON_THE_UP -> R.string.badge_on_the_up_text
    Badge.NO_DEBT -> R.string.badge_no_debt_text
  },
)

/** Whether [report] is ahead of [previous], the week or month before, on the musts kept. */
@Composable
internal fun Verdict(report: BrainReport, previous: BrainReport?) {
  val now = report.mustRate?.let { (it * PERCENT).roundToInt() } ?: return
  val before = previous?.mustRate?.let { (it * PERCENT).roundToInt() } ?: return
  val period = stringResource(if (report.span == ReportSpan.WEEK) R.string.records_week_before else R.string.records_month_before)
  val (text, color) = when {
    now > before -> stringResource(R.string.records_ahead, period, now, before) to MaterialTheme.colorScheme.primary
    now < before -> stringResource(R.string.records_behind, period, now, before) to MaterialTheme.colorScheme.error
    else -> stringResource(R.string.records_level, period, now) to MaterialTheme.colorScheme.onSurface
  }
  Surface(shape = RoundedCornerShape(12.dp), color = color.copy(alpha = EMPTY_ALPHA), modifier = Modifier.fillMaxWidth()) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(12.dp))
  }
}
