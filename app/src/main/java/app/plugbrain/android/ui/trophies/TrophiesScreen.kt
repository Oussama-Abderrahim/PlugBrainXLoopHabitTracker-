package app.plugbrain.android.ui.trophies

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Roster
import app.plugbrain.android.ui.boss.BossPortrait
import app.plugbrain.android.ui.boss.difficultyName
import app.plugbrain.android.ui.boss.numberFormat
import app.plugbrain.android.ui.today.bossName
import app.plugbrain.android.ui.today.xpColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The trophy wall: a card for each boss and raid beaten, the newest first, with what they took. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrophiesScreen(
  trophies: Trophies?,
  pictures: Map<String, ImageBitmap>,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    topBar = {
      TopAppBar(
        title = { Text(text = stringResource(R.string.trophies_title), style = MaterialTheme.typography.headlineSmall) },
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
    if (trophies != null) {
      LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(innerPadding),
      ) {
        item(key = "count", span = { GridItemSpan(maxLineSpan) }) {
          Text(
            text = if (trophies.wins.isEmpty()) {
              stringResource(R.string.trophies_none)
            } else {
              listOf(
                pluralStringResource(R.plurals.trophies_bosses, trophies.bosses, trophies.bosses),
                pluralStringResource(R.plurals.trophies_titans, trophies.titans, trophies.titans),
                pluralStringResource(R.plurals.trophies_raids, trophies.raids, trophies.raids),
              ).joinToString(" · ")
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        items(trophies.wins, key = { "${it.bossId}:${it.day}:${it.isRaid}" }) { win ->
          TrophyCard(win, pictures[win.bossId])
        }
      }
    }
  }
}

// A boss beaten: its portrait, name and title, how hard, when, and what it brought.
@Composable
private fun TrophyCard(win: FightResult, picture: ImageBitmap?) {
  val name = bossName(win.bossId)
  val locale = LocalConfiguration.current.locales[0]
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(if (win.isRaid) 2.dp else 1.dp, if (win.isRaid) xpColor() else MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.padding(12.dp),
    ) {
      BossPortrait(name = name, difficulty = win.difficulty, picture = picture, size = 64.dp)
      Spacer(Modifier.padding(top = 4.dp))
      Text(text = name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
      Roster.boss(win.bossId)?.title?.takeIf { it.isNotEmpty() }?.let {
        Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
      }
      Text(
        text = listOf(
          if (win.isRaid) stringResource(R.string.trophies_raid) else difficultyName(win.difficulty),
          LocalDate.ofEpochDay(win.day).format(DateTimeFormatter.ofPattern("d MMM yyyy", locale)),
        ).joinToString(" · "),
        style = MaterialTheme.typography.labelMedium,
        color = xpColor(),
        textAlign = TextAlign.Center,
      )
      Text(
        text = listOfNotNull(
          pluralStringResource(R.plurals.trophies_coins, win.coins, numberFormat().format(win.coins)),
          win.daysToSpare.takeIf { it > 0 && !win.isRaid }?.let { pluralStringResource(R.plurals.trophies_to_spare, it, it) },
        ).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}
