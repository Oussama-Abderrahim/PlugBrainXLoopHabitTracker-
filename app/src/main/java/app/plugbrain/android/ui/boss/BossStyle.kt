package app.plugbrain.android.ui.boss

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightOutcome
import app.plugbrain.android.habits.boss.FightState
import app.plugbrain.android.ui.today.bossName
import app.plugbrain.android.ui.today.isDark
import app.plugbrain.android.ui.today.xpColor

// The boss's own ember red, for its health: darker on a light screen so it reads.
private val EmberLight = Color(0xFFC8401A)
private val EmberDark = Color(0xFFFF7A4D)
private const val TRACK_ALPHA = 0.2f
private const val INITIAL_SHARE = 0.42f

@Composable
internal fun bossColor(): Color = if (isDark()) EmberDark else EmberLight

/** A difficulty's color: teal for a Minion, gold for a Champion, ember for a Titan. */
@Composable
internal fun difficultyColor(difficulty: Difficulty): Color = when (difficulty) {
  Difficulty.MINION -> MaterialTheme.colorScheme.primary
  Difficulty.CHAMPION -> xpColor()
  Difficulty.TITAN -> bossColor()
}

@Composable
internal fun difficultyName(difficulty: Difficulty): String = stringResource(
  when (difficulty) {
    Difficulty.MINION -> R.string.difficulty_minion
    Difficulty.CHAMPION -> R.string.difficulty_champion
    Difficulty.TITAN -> R.string.difficulty_titan
  },
)

/**
 * A boss's portrait: the [picture] the player gave it, round, or a crest in its difficulty's color
 * with its [name]'s initial.
 */
@Composable
internal fun BossPortrait(
  name: String,
  difficulty: Difficulty,
  picture: ImageBitmap?,
  size: Dp,
  modifier: Modifier = Modifier,
) {
  if (picture != null) {
    Image(
      bitmap = picture,
      contentDescription = null,
      contentScale = ContentScale.Crop,
      modifier = modifier.size(size).clip(CircleShape),
    )
  } else {
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier.size(size).clip(CircleShape).background(difficultyColor(difficulty)),
    ) {
      Text(
        text = name.take(1),
        color = Color.Black.copy(alpha = 0.8f),
        fontWeight = FontWeight.Bold,
        fontSize = (size.value * INITIAL_SHARE).sp,
      )
    }
  }
}

/** The boss's health bar: what it has [left] of its [health]. */
@Composable
internal fun BossHealthBar(
  left: Long,
  health: Long,
  modifier: Modifier = Modifier,
) {
  val color = bossColor()
  LinearProgressIndicator(
    progress = { if (health <= 0) 0f else left.toFloat() / health },
    color = color,
    trackColor = color.copy(alpha = TRACK_ALPHA),
    gapSize = 0.dp,
    drawStopIndicator = {},
    modifier = modifier
      .fillMaxWidth()
      .height(10.dp),
  )
}

/** The month's raid in a line: its boss, a thin health bar, and the health and days left. */
@Composable
internal fun RaidRow(raid: FightState, modifier: Modifier = Modifier) {
  val left = if (raid.fight.health <= 0) 0 else ((raid.healthLeft * PERCENT + raid.fight.health - 1) / raid.fight.health).toInt()
  Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = stringResource(R.string.boss_raid, bossName(raid.fight.bossId)),
        style = MaterialTheme.typography.labelMedium,
        color = difficultyColor(raid.fight.difficulty),
        modifier = Modifier.weight(1f),
      )
      Text(
        text = if (raid.outcome == FightOutcome.WON) {
          stringResource(R.string.boss_raid_beaten)
        } else {
          pluralStringResource(R.plurals.boss_raid_left, raid.daysLeft, left.toString(), raid.daysLeft)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    BossHealthBar(left = raid.healthLeft, health = raid.fight.health, modifier = Modifier.height(4.dp))
  }
}

private const val PERCENT = 100L
