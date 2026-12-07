package app.plugbrain.android.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plugbrain.android.R
import app.plugbrain.android.habits.DueState
import app.plugbrain.android.ui.habits.loopColor
import app.plugbrain.android.ui.today.presentation.HabitTile
import app.plugbrain.android.widgets.CROSS_ARM
import app.plugbrain.android.widgets.DISC_RADIUS
import app.plugbrain.android.widgets.OUTLINE_WIDTH
import app.plugbrain.android.widgets.RING_WIDTH
import app.plugbrain.android.widgets.TICK_WIDTH
import app.plugbrain.android.widgets.TRACK_ALPHA
import app.plugbrain.android.widgets.TickPoints

private const val FULL_TURN = 360f
private const val TOP = -90f
private const val OPAQUE = 255f
private const val RESTING_ALPHA = 0.45f
private const val MIN_STREAK_SHOWN = 2

/**
 * One habit as a tile, like its home-screen widget: the score ring in its color, a tick once done
 * today or a ✗ once missed, and its name, faded when it isn't due today; a dot for its health and a
 * flame with its streak. A tap ticks or unticks today; holding it opens the habit's page.
 */
@Composable
internal fun HabitTileItem(
  tile: HabitTile,
  onToggle: () -> Unit,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val color = loopColor(tile.color) ?: MaterialTheme.colorScheme.primary
  val dueText = when {
    tile.isDone -> stringResource(R.string.today_state_done)
    tile.isMissed && tile.lostMinutes > 0 -> stringResource(R.string.today_state_missed_lost, tile.lostMinutes)
    tile.isMissed -> stringResource(R.string.today_state_missed)
    tile.due == DueState.MET -> stringResource(R.string.today_state_met)
    tile.due == DueState.OFF -> stringResource(R.string.today_state_off)
    else -> stringResource(R.string.today_state_not_done)
  }
  val streakText = pluralStringResource(R.plurals.today_streak, tile.streak, tile.streak).takeIf { tile.streak >= MIN_STREAK_SHOWN }
  val dot = healthColor(tile.health)
  // A steady habit has no dot, and nothing to say about it.
  val state = listOfNotNull(dueText, healthText(tile.health).takeIf { dot != null }, streakText).joinToString(". ")
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Box {
      TileContent(tile = tile, color = color, state = state, onToggle = onToggle, onOpen = onOpen)
      // Health and streak, in the corners: a dot when it isn't steady, a flame from 2 in a row.
      dot?.let {
        Box(
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
            .size(7.dp)
            .background(it, CircleShape),
        )
      }
      streakText?.let {
        Text(
          text = stringResource(R.string.today_flame, tile.streak),
          style = MaterialTheme.typography.labelSmall,
          color = flameColor(),
          maxLines = 1,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .clearAndSetSemantics { },
        )
      }
    }
  }
}

@Composable
private fun TileContent(
  tile: HabitTile,
  color: Color,
  state: String,
  onToggle: () -> Unit,
  onOpen: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
    modifier = Modifier
      .combinedClickable(
        onClickLabel = stringResource(if (tile.isDone) R.string.today_untick else R.string.today_tick),
        onClick = onToggle,
        onLongClickLabel = stringResource(R.string.habit_page_open),
        onLongClick = onOpen,
      )
      .semantics {
        role = Role.Checkbox
        stateDescription = state
      }
      .padding(horizontal = 4.dp, vertical = 10.dp)
      // A habit not due today stays to tick, quieter.
      .alpha(if (tile.isResting) RESTING_ALPHA else 1f),
  ) {
    HabitRing(
      color = color,
      score = tile.score,
      isDone = tile.isDone,
      missedColor = if (tile.isMissed) missedColor() else null,
      modifier = Modifier.size(44.dp),
    )
    Text(
      text = tile.name,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
      // Two lines always, so the tiles of a row have the same height.
      minLines = 2,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

// The home-screen widget's picture, drawn in Compose: the same proportions as its bitmap.
@Composable
private fun HabitRing(
  color: Color,
  score: Float,
  isDone: Boolean,
  missedColor: Color?,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val side = size.minDimension
    val stroke = side * RING_WIDTH
    val track = color.copy(alpha = TRACK_ALPHA / OPAQUE)
    val ringSize = Size(side - stroke, side - stroke)
    val ringStart = Offset(stroke / 2, stroke / 2)
    drawArc(color = track, startAngle = 0f, sweepAngle = FULL_TURN, useCenter = false, topLeft = ringStart, size = ringSize, style = Stroke(stroke))
    if (score > 0f) {
      drawArc(
        color = color,
        startAngle = TOP,
        sweepAngle = FULL_TURN * score.coerceAtMost(1f),
        useCenter = false,
        topLeft = ringStart,
        size = ringSize,
        style = Stroke(stroke, cap = StrokeCap.Round),
      )
    }
    val radius = side * DISC_RADIUS
    if (isDone) {
      drawCircle(color = color, radius = radius)
      val tick = Path().apply {
        TickPoints.forEachIndexed { index, (x, y) ->
          if (index == 0) moveTo(center.x + x * radius, center.y + y * radius) else lineTo(center.x + x * radius, center.y + y * radius)
        }
      }
      drawPath(tick, color = Color.White, style = Stroke(side * TICK_WIDTH, cap = StrokeCap.Round, join = StrokeJoin.Round))
    } else {
      drawCircle(color = track, radius = radius, style = Stroke(side * OUTLINE_WIDTH))
      missedColor?.let { cross ->
        val arm = radius * CROSS_ARM
        drawLine(cross, center + Offset(-arm, -arm), center + Offset(arm, arm), strokeWidth = side * TICK_WIDTH, cap = StrokeCap.Round)
        drawLine(cross, center + Offset(-arm, arm), center + Offset(arm, -arm), strokeWidth = side * TICK_WIDTH, cap = StrokeCap.Round)
      }
    }
  }
}
