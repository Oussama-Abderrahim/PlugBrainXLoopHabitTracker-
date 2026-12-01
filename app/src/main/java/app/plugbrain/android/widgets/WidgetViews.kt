package app.plugbrain.android.widgets

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import app.plugbrain.android.R
import app.plugbrain.android.ui.habits.loopColor
import kotlin.math.roundToInt

// Drawn at this size, then scaled down to the widget's.
private const val RING_SIZE_DP = 64

/** The habit widget for [state], or one asking to pick a habit when it's null. Taps are set by [HomeWidgets]. */
internal fun habitWidgetViews(context: Context, state: HabitWidgetState?): RemoteViews {
  val views = RemoteViews(context.packageName, R.layout.widget_habit)
  val size = (RING_SIZE_DP * context.resources.displayMetrics.density).roundToInt()
  val primary = ContextCompat.getColor(context, R.color.widget_primary)
  val color = state?.let { loopColor(it.color)?.toArgb() } ?: primary
  views.setImageViewBitmap(R.id.widget_habit_ring, checkRing(size, color, state?.score ?: 0f, state?.isDone == true))
  val name = state?.name ?: context.getString(R.string.widget_habit_missing)
  views.setTextViewText(R.id.widget_habit_name, name)
  val description = when {
    state == null -> name
    state.isDone -> context.getString(R.string.widget_habit_done, name)
    else -> context.getString(R.string.widget_habit_not_done, name)
  }
  views.setContentDescription(R.id.widget_habit_root, description)
  return views
}

/** The time bank widget, with [minutes] banked today. Taps are set by [HomeWidgets]. */
internal fun timeBankWidgetViews(context: Context, minutes: Int): RemoteViews =
  RemoteViews(context.packageName, R.layout.widget_time_bank).apply {
    setTextViewText(R.id.widget_bank_minutes, context.getString(R.string.widget_bank_minutes, minutes))
    // Below zero when a habit ticked by mistake was unticked after its minutes were spent.
    setTextViewText(R.id.widget_bank_label, context.getString(if (minutes < 0) R.string.widget_bank_owed else R.string.widget_bank_label))
  }
