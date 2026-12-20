package app.plugbrain.android.ui.boss

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.FightState
import app.plugbrain.android.habits.boss.Ladder
import app.plugbrain.android.habits.boss.LimitStake
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.today.bossName
import app.plugbrain.android.ui.today.flameColor
import app.plugbrain.android.ui.today.rankName
import app.plugbrain.android.ui.today.xpColor
import app.plugbrain.android.util.appLabel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/**
 * The boss on the Today screen: during a fight, its health, the days left, today's damage and the
 * app wagered on it, and a tap opens the fight; between fights, the last fight's result and the way
 * to pick the next boss.
 */
@Composable
fun BossCard(
  status: BossStatus,
  picture: ImageBitmap?,
  onOpen: () -> Unit,
  onPickBoss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val appName = LocalAppName.current ?: LocalContext.current::appLabel
  GameSurface(onClick = if (status is BossStatus.Fighting) onOpen else onPickBoss, modifier = modifier) {
    when (status) {
      is BossStatus.Fighting -> {
        Fighting(status.state, picture)
        status.wager?.let { app ->
          Text(text = stringResource(R.string.boss_wager, appName(app)), style = MaterialTheme.typography.bodySmall, color = bossColor())
        }
      }
      is BossStatus.Between -> Between(status.result, onPickBoss)
    }
  }
}

/** The month's raid, in a card of its own. */
@Composable
fun RaidCard(raid: FightState, modifier: Modifier = Modifier) {
  GameSurface(modifier = modifier) {
    RaidRow(raid)
    Text(text = stringResource(R.string.boss_raid_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

/**
 * The player in the game: level, rank, coins and perfect days, the buff or curse on, and the way to
 * the shop, the trophies and the records.
 */
@Composable
fun GameCard(
  status: BossStatus,
  onShop: () -> Unit,
  onTrophies: () -> Unit,
  onRecords: () -> Unit,
  modifier: Modifier = Modifier,
  perfectDays: Int = 0,
) {
  GameSurface(modifier = modifier) {
    LadderLine(status.ladder, status.coins, perfectDays)
    status.stake?.let { stake ->
      Text(text = stakeText(stake, status.today), style = MaterialTheme.typography.bodySmall, color = if (stake.isBuff) MaterialTheme.colorScheme.primary else bossColor())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      GameButton(Icons.Rounded.Storefront, stringResource(R.string.boss_shop), onShop, Modifier.weight(1f))
      GameButton(Icons.Rounded.EmojiEvents, stringResource(R.string.boss_trophies), onTrophies, Modifier.weight(1f))
      GameButton(Icons.Rounded.MilitaryTech, stringResource(R.string.boss_records), onRecords, Modifier.weight(1f))
    }
  }
}

// An icon over its label, a third of the card wide.
@Composable
private fun GameButton(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 8.dp),
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = xpColor())
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = xpColor(), textAlign = TextAlign.Center)
  }
}

// A card of the game on Today, tappable when [onClick] is given.
@Composable
private fun GameSurface(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .then(if (onClick != null) Modifier.clickable(onClickLabel = stringResource(R.string.boss_open), onClick = onClick) else Modifier),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(12.dp), content = content)
  }
}

/** The name an app has under its icon; screenshots, without the apps, give their own. */
val LocalAppName = staticCompositionLocalOf<((String) -> String)?> { null }

/** The buff or curse on, the app wagered on the fight, and the way into the shop. */
@Composable
internal fun StakesRow(status: BossStatus, onShop: () -> Unit, onTrophies: (() -> Unit)? = null) {
  val context = LocalContext.current
  val appName = LocalAppName.current ?: context::appLabel
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
      status.stake?.let { stake ->
        Text(text = stakeText(stake, status.today), style = MaterialTheme.typography.bodySmall, color = if (stake.isBuff) MaterialTheme.colorScheme.primary else bossColor())
      }
      (status as? BossStatus.Fighting)?.wager?.let { app ->
        Text(text = stringResource(R.string.boss_wager, appName(app)), style = MaterialTheme.typography.bodySmall, color = bossColor())
      }
    }
    onTrophies?.let { open ->
      TextButton(onClick = open) {
        Icon(imageVector = Icons.Rounded.EmojiEvents, contentDescription = null, tint = xpColor())
        Text(text = stringResource(R.string.boss_trophies), color = xpColor(), modifier = Modifier.padding(start = 6.dp))
      }
    }
    TextButton(onClick = onShop) {
      Icon(imageVector = Icons.Rounded.Storefront, contentDescription = null, tint = xpColor())
      Text(text = stringResource(R.string.boss_shop), color = xpColor(), modifier = Modifier.padding(start = 6.dp))
    }
  }
}

/** "Victory buff: +5 min on every app, 6 days left", or a boss's curse. */
@Composable
internal fun stakeText(stake: LimitStake, today: Long): String {
  val days = stake.daysLeft(today)
  val left = if (today < stake.from) {
    pluralStringResource(R.plurals.boss_stake_from_tomorrow, days, days)
  } else {
    pluralStringResource(R.plurals.boss_stake_days, days, days)
  }
  return if (stake.isBuff) {
    stringResource(R.string.boss_buff, stake.minutes, left)
  } else {
    stringResource(R.string.boss_curse, bossName(stake.bossId), -stake.minutes, left)
  }
}

@Composable
private fun Fighting(state: FightState, picture: ImageBitmap?) {
  val fight = state.fight
  val numbers = numberFormat()
  val name = bossName(fight.bossId)
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    BossPortrait(name = name, difficulty = fight.difficulty, picture = picture, size = 48.dp)
    Column(modifier = Modifier.weight(1f)) {
      Text(text = name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
      Text(
        text = listOfNotNull(
          difficultyName(fight.difficulty),
          fight.weakTo?.let { stringResource(R.string.boss_weak_to, it) },
        ).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Text(
      text = pluralStringResource(R.plurals.boss_days_left, state.daysLeft, state.daysLeft),
      style = MaterialTheme.typography.labelLarge,
      color = bossColor(),
    )
  }
  BossHealthBar(left = state.healthLeft, health = fight.health)
  FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
    Text(
      text = stringResource(R.string.boss_health, numbers.format(state.healthLeft), numbers.format(fight.health)),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val today = state.days.lastOrNull { it.day == state.today }?.damage ?: 0
    Text(
      text = stringResource(R.string.boss_today_damage, numbers.format(today)),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.primary,
    )
  }
}

@Composable
private fun Between(result: FightResult?, onPickBoss: () -> Unit) {
  Text(text = stringResource(R.string.boss_between_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
  Text(
    text = listOfNotNull(result?.let { resultText(it) }, stringResource(R.string.boss_between_text)).joinToString(" "),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
  PlugButtonPrimary(
    text = stringResource(R.string.boss_pick),
    onClick = onPickBoss,
    modifier = Modifier.fillMaxWidth(),
  )
}

/** How a fight ended, in a sentence: "Walter fell with 2 days to spare: +262 coins." */
@Composable
internal fun resultText(result: FightResult): String {
  val name = bossName(result.bossId)
  return if (result.won) {
    pluralStringResource(R.plurals.boss_result_won, result.daysToSpare, name, result.daysToSpare, result.coins)
  } else {
    pluralStringResource(R.plurals.boss_result_lost, abs(result.coins), name, result.coins)
  }
}

/** The level and rank, the coins, the losses left before a level is lost, and the perfect days in a row. */
@Composable
internal fun LadderLine(
  ladder: Ladder,
  coins: Int,
  perfectDays: Int = 0,
) {
  val resources = LocalResources.current
  FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
    Text(
      text = listOfNotNull(
        stringResource(R.string.boss_level, ladder.level, rankName(resources, ladder.rank)),
        pluralStringResource(R.plurals.boss_coins, coins, numberFormat().format(coins)),
        ladder.lossesToDrop?.takeIf { ladder.lossStreak > 0 }?.let { pluralStringResource(R.plurals.boss_losses_to_drop, it, it) },
      ).joinToString(" · "),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (perfectDays > 0) {
      Text(
        text = pluralStringResource(R.plurals.brain_perfect_days, perfectDays, perfectDays),
        style = MaterialTheme.typography.labelLarge,
        color = flameColor(),
      )
    }
  }
}

@Composable
internal fun numberFormat(): NumberFormat = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0] ?: Locale.ROOT)
