package app.plugbrain.android.ui.applimits

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.ui.main.presentation.AppToday

/**
 * One blocked app's day, like a Digital Wellbeing row: its use against today's allowance, and its
 * limits. A lock shows once it's over, until a habit unlocks it again.
 */
@Composable
fun AppLimitItem(
  day: AppToday,
  icon: Painter,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  ListItem(
    headlineContent = { Text(text = day.app.name) },
    supportingContent = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(
          progress = { day.usedFraction },
          color = if (day.isLocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
          // The theme sets no secondaryContainer, the default track, which would show Material's lavender.
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
          gapSize = 0.dp,
          drawStopIndicator = {},
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp),
        )
        Text(
          text = stringResource(R.string.app_limit_used_of, day.usedMinutes, day.allowedMinutes),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = limitsText(day),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    leadingContent = {
      Image(
        painter = icon,
        contentDescription = null,
        modifier = Modifier.size(40.dp),
      )
    },
    trailingContent = if (day.isLocked) {
      {
        Icon(
          imageVector = Icons.Rounded.Lock,
          contentDescription = stringResource(R.string.app_limit_locked),
          tint = MaterialTheme.colorScheme.error,
        )
      }
    } else {
      null
    },
    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    modifier = modifier.clickable(onClickLabel = stringResource(R.string.app_limit_edit), onClick = onClick),
  )
}

/** "30 min a day · 10 min per habit", with today's unlocks when there were some. */
@Composable
private fun limitsText(day: AppToday): String {
  val limits = stringResource(
    R.string.app_limit_summary,
    dailyLimitText(day.limit.dailyLimitMinutes),
    pluralStringResource(R.plurals.app_limit_minutes, day.limit.unlockMinutes, day.limit.unlockMinutes),
  )
  return if (day.unlocks > 0) {
    stringResource(
      R.string.app_limit_with_unlocks,
      limits,
      pluralStringResource(R.plurals.app_limit_unlocks_today, day.unlocks, day.unlocks),
    )
  } else {
    limits
  }
}
