package app.plugbrain.android.ui.boss.draft

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.boss.BossPortrait
import app.plugbrain.android.ui.boss.LadderLine
import app.plugbrain.android.ui.boss.bossColor
import app.plugbrain.android.ui.boss.difficultyColor
import app.plugbrain.android.ui.boss.difficultyName
import app.plugbrain.android.ui.boss.numberFormat
import app.plugbrain.android.ui.designsystem.components.button.PlugButtonPrimary
import app.plugbrain.android.ui.shop.PassChoice
import app.plugbrain.android.ui.today.xpColor

private const val CHIP_ALPHA = 0.25f

/**
 * The draft: the bosses on offer, each with its length to pick, and the health and prize that length
 * gives it. Picking one starts the fight, and opens the blocked apps again.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BossDraftScreen(
  state: DraftState?,
  pictures: Map<String, ImageBitmap>,
  onDays: (index: Int, days: Int) -> Unit,
  onPick: (index: Int) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
  onWager: (packageName: String?) -> Unit = {},
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.draft_title), style = MaterialTheme.typography.headlineSmall) },
        navigationIcon = {
          IconButton(onClick = onClose) {
            Icon(imageVector = Icons.Rounded.Close, contentDescription = stringResource(R.string.draft_close))
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (state != null) {
      LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        item(key = "intro") {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.draft_intro),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LadderLine(state.ladder, state.coins)
          }
        }
        if (state.apps.isNotEmpty()) {
          item(key = "wager") { Wager(apps = state.apps, wager = state.wager, onWager = onWager) }
        }
        itemsIndexed(state.offers, key = { _, offer -> offer.offer.boss.id }) { index, offer ->
          OfferCard(
            offer = offer,
            lengths = state.lengths,
            toSaturday = state.toSaturday,
            picture = pictures[offer.offer.boss.id],
            onDays = { onDays(index, it) },
            onPick = { onPick(index) },
          )
        }
      }
    }
  }
}

@Composable
private fun OfferCard(
  offer: DraftOffer,
  lengths: List<Int>,
  toSaturday: Int,
  picture: ImageBitmap?,
  onDays: (Int) -> Unit,
  onPick: () -> Unit,
) {
  val boss = offer.offer.boss
  val numbers = numberFormat()
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(if (offer.offer.isRematch) 2.dp else 1.dp, if (offer.offer.isRematch) xpColor() else MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BossPortrait(name = boss.name, difficulty = offer.offer.difficulty, picture = picture, size = 56.dp)
        Column(modifier = Modifier.weight(1f)) {
          Text(text = boss.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
          if (boss.title.isNotEmpty()) {
            Text(text = boss.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text(
            text = listOfNotNull(
              difficultyName(offer.offer.difficulty),
              stringResource(R.string.draft_rematch).takeIf { offer.offer.isRematch },
              offer.offer.weakTo?.let { stringResource(R.string.boss_weak_to, it) },
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelLarge,
            color = difficultyColor(offer.offer.difficulty),
          )
        }
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        lengths.forEach { days ->
          val label = pluralStringResource(R.plurals.draft_days, days, days)
          FilterChip(
            selected = offer.days == days,
            onClick = { onDays(days) },
            label = { Text(text = if (days == toSaturday) stringResource(R.string.draft_to_saturday, label) else label) },
            // The theme sets no secondaryContainer, the chip's default when selected.
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = CHIP_ALPHA),
              selectedLabelColor = MaterialTheme.colorScheme.onSurface,
            ),
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Stat(label = stringResource(R.string.draft_health), value = numbers.format(offer.health))
        Stat(label = stringResource(R.string.draft_prize), value = pluralStringResource(R.plurals.boss_coins, offer.prize, numbers.format(offer.prize)))
      }
      PlugButtonPrimary(text = stringResource(R.string.draft_fight, boss.name), onClick = onPick, modifier = Modifier.fillMaxWidth())
    }
  }
}

// An app to stake on the fight, or none: lost, it's closed all the next day.
@Composable
private fun Wager(apps: List<PassChoice>, wager: String?, onWager: (String?) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(text = stringResource(R.string.draft_wager), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    Text(
      text = stringResource(R.string.draft_wager_text),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val colors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = bossColor().copy(alpha = CHIP_ALPHA),
        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
      )
      FilterChip(selected = wager == null, onClick = { onWager(null) }, label = { Text(stringResource(R.string.draft_no_wager)) }, colors = colors)
      apps.forEach { app ->
        FilterChip(selected = wager == app.id, onClick = { onWager(app.id) }, label = { Text(app.name) }, colors = colors)
      }
    }
  }
}

@Composable
private fun Stat(label: String, value: String) {
  Column {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(text = value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
  }
}
