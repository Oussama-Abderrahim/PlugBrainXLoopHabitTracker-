package app.plugbrain.android.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap

// Proportions to the picture's size, shared with the habit tiles of the Today screen.
internal const val RING_WIDTH = 0.1f
internal const val DISC_RADIUS = 0.28f
internal const val TICK_WIDTH = 0.07f
internal const val OUTLINE_WIDTH = 0.04f

// The tick's points, as fractions of the disc's radius from its center.
internal val TickPoints = listOf(-0.45f to 0.02f, -0.12f to 0.35f, 0.48f to -0.3f)

// How far a missed day's ✗ reaches from the disc's center, as a fraction of its radius.
internal const val CROSS_ARM = 0.4f

/** The ring's track and an empty disc: the habit's color, faint. */
internal const val TRACK_ALPHA = 64
private const val FULL_TURN = 360f
private const val TOP = -90f

/**
 * The habit widget's picture, after Loop's: the habit's score as a ring in its [color], around a disc
 * with a tick once it's done today, an empty circle until then, and a ✗ in [missedColor] once it's
 * missed. Without the [disc], the ring alone, for the health widget's count.
 */
internal fun checkRing(
  size: Int,
  color: Int,
  score: Float,
  isDone: Boolean,
  disc: Boolean = true,
  missedColor: Int? = null,
): Bitmap {
  val bitmap = createBitmap(size, size)
  val canvas = Canvas(bitmap)
  val stroke = size * RING_WIDTH
  val ring = RectF(stroke / 2, stroke / 2, size - stroke / 2, size - stroke / 2)
  val track = Color.argb(TRACK_ALPHA, Color.red(color), Color.green(color), Color.blue(color))
  canvas.drawOval(ring, strokePaint(track, stroke))
  if (score > 0f) canvas.drawArc(ring, TOP, FULL_TURN * score.coerceAtMost(1f), false, strokePaint(color, stroke))
  if (!disc) return bitmap
  val center = size / 2f
  val radius = size * DISC_RADIUS
  if (isDone) {
    canvas.drawCircle(center, center, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    canvas.drawPath(tick(center, radius), strokePaint(Color.WHITE, size * TICK_WIDTH))
  } else {
    canvas.drawCircle(center, center, radius, strokePaint(track, size * OUTLINE_WIDTH))
    missedColor?.let { cross ->
      val arm = radius * CROSS_ARM
      val paint = strokePaint(cross, size * TICK_WIDTH)
      canvas.drawLine(center - arm, center - arm, center + arm, center + arm, paint)
      canvas.drawLine(center - arm, center + arm, center + arm, center - arm, paint)
    }
  }
  return bitmap
}

private fun strokePaint(color: Int, width: Float) =
  Paint(Paint.ANTI_ALIAS_FLAG).apply {
    this.color = color
    style = Paint.Style.STROKE
    strokeWidth = width
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
  }

private fun tick(center: Float, radius: Float) =
  Path().apply {
    TickPoints.forEachIndexed { index, (x, y) ->
      if (index == 0) moveTo(center + x * radius, center + y * radius) else lineTo(center + x * radius, center + y * radius)
    }
  }
