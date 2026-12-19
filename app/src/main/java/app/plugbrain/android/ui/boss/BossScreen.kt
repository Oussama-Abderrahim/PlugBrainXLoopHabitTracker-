package app.plugbrain.android.ui.boss

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.FightDay
import app.plugbrain.android.habits.boss.FightState
import app.plugbrain.android.habits.boss.Hit
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.today.bossName
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The fight's page: the boss, its health, and every hit and heal, day by day, the latest first. A
 * tap on the portrait gives the boss a picture from the gallery. Between fights, the last result and
 * the way to pick the next boss.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BossScreen(
  page: BossPage?,
  picture: ImageBitmap?,
  onPickPicture: () -> Unit,
  onPickBoss: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  onShop: () -> Unit = {},
  onTrophies: () -> Unit = {},
) {
  val fighting = page?.status as? BossStatus.Fighting
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = fighting?.let { bossName(it.state.fight.bossId) } ?: stringResource(R.string.boss_between_title),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.boss_close))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (page != null) {
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        when (val status = page.status) {
          is BossStatus.Fighting -> {
            item(key = "head") { Head(status.state, picture, onPickPicture) }
            item(key = "ladder") {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                status.raid?.let { RaidRow(it) }
                LadderLine(status.ladder, status.coins)
                StakesRow(status, onShop, onTrophies)
              }
            }
            items(status.state.days.reversed(), key = { it.day }) { day -> Day(day, page.names) }
          }
          is BossStatus.Between -> item(key = "between") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = listOfNotNull(status.result?.let { resultText(it) }, stringResource(R.string.boss_between_text)).joinToString(" "),
                style = MaterialTheme.typography.bodyLarge,
              )
              PlugButtonPrimary(text = stringResource(R.string.boss_pick), onClick = onPickBoss, modifier = Modifier.fillMaxWidth())
              status.raid?.let { RaidRow(it) }
              LadderLine(status.ladder, status.coins)
              StakesRow(status, onShop, onTrophies)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun Head(state: FightState, picture: ImageBitmap?, onPickPicture: () -> Unit) {
  val fight = state.fight
  val numbers = numberFormat()
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    BossPortrait(
      name = bossName(fight.bossId),
      difficulty = fight.difficulty,
      picture = picture,
      size = 120.dp,
      modifier = Modifier
        .clip(CircleShape)
        .clickable(onClickLabel = stringResource(R.string.boss_picture_change), onClick = onPickPicture),
    )
    fight.boss?.title?.takeIf { it.isNotEmpty() }?.let {
      Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
    Text(
      text = listOfNotNull(
        difficultyName(fight.difficulty),
        fight.weakTo?.let { stringResource(R.string.boss_weak_to, it) },
        pluralStringResource(R.plurals.boss_days_left, state.daysLeft, state.daysLeft),
      ).joinToString(" · "),
      style = MaterialTheme.typography.labelLarge,
      color = difficultyColor(fight.difficulty),
    )
    BossHealthBar(left = state.healthLeft, health = fight.health)
    Text(
      text = stringResource(R.string.boss_health, numbers.format(state.healthLeft), numbers.format(fight.health)),
      style = MaterialTheme.typography.bodyMedium,
    )
    Text(
      text = stringResource(R.string.boss_picture_hint),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

// A day of the fight: its date and totals, then each hit and heal.
@Composable
private fun Day(day: FightDay, names: Map<String, String>) {
  val numbers = numberFormat()
  val locale = LocalConfiguration.current.locales[0]
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
      Text(
        text = LocalDate.ofEpochDay(day.day).format(DateTimeFormatter.ofPattern("EEEE d MMMM", locale)),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.weight(1f),
      )
      Text(text = "−${numbers.format(day.damage)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
      if (day.heals > 0) {
        Text(text = "  +${numbers.format(day.heals)}", style = MaterialTheme.typography.titleSmall, color = bossColor())
      }
    }
    if (day.hits.isEmpty()) {
      Text(text = stringResource(R.string.boss_day_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    day.hits.forEach { hit -> HitRow(hit, names) }
  }
}

@Composable
private fun HitRow(hit: Hit, names: Map<String, String>) {
  val numbers = numberFormat()
  val name: (String) -> String = { names[it] ?: it }
  val (text, amount, color) = when (hit) {
    is Hit.Done -> Triple(
      if (hit.isWeakSpot) stringResource(R.string.boss_hit_weak_spot, name(hit.habitId)) else name(hit.habitId),
      "−${numbers.format(hit.amount)}",
      MaterialTheme.colorScheme.primary,
    )
    is Hit.Critical -> Triple(
      hit.row.tag?.let { stringResource(R.string.boss_hit_row, it) } ?: stringResource(R.string.boss_hit_row_untagged),
      "−${numbers.format(hit.amount)}",
      MaterialTheme.colorScheme.primary,
    )
    is Hit.Ultimate -> Triple(stringResource(R.string.boss_hit_perfect_day), "−${numbers.format(hit.amount)}", MaterialTheme.colorScheme.primary)
    is Hit.Heal -> Triple(stringResource(R.string.boss_hit_heal, name(hit.habitId)), "+${numbers.format(hit.amount)}", bossColor())
    is Hit.Blocked -> Triple(
      stringResource(
        if (hit.reason == Hit.Blocked.Reason.SHIELD) R.string.boss_hit_shielded else R.string.boss_hit_staggered,
        name(hit.habitId),
      ),
      "0",
      MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Text(text = text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    Text(text = amount, style = MaterialTheme.typography.bodyMedium, color = color)
  }
}
