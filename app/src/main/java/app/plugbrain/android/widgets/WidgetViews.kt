package app.plugbrain.android.widgets

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import app.plugbrain.android.R
import app.plugbrain.android.habits.game.HabitHealth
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
  val missed = ContextCompat.getColor(context, R.color.widget_behind).takeIf { state?.isMissed == true }
  views.setImageViewBitmap(R.id.widget_habit_ring, checkRing(size, color, state?.score ?: 0f, state?.isDone == true, missedColor = missed))
  val name = state?.name ?: context.getString(R.string.widget_habit_missing)
  views.setTextViewText(R.id.widget_habit_name, name)
  val description = when {
    state == null -> name
    state.isDone -> context.getString(R.string.widget_habit_done, name)
    state.isMissed -> context.getString(R.string.widget_habit_missed, name)
    else -> context.getString(R.string.widget_habit_not_done, name)
  }
  // A steady habit has no dot.
  val dot = state?.health?.takeUnless { it == HabitHealth.STEADY }
  views.setViewVisibility(R.id.widget_habit_health, if (dot != null) View.VISIBLE else View.GONE)
  dot?.let { views.setImageViewResource(R.id.widget_habit_health, healthDot(it)) }
  views.setContentDescription(
    R.id.widget_habit_root,
    dot?.let { context.getString(R.string.widget_habit_described_health, description, healthWord(context, it)) } ?: description,
  )
  return views
}

/**
 * The health widget: today's musts done as a ring, the bonus habits done, up to three habits that
 * need you with their health, and the boss fought. Null [state] before the tracker is read. Its tap is set by
 * [HomeWidgets].
 */
internal fun healthWidgetViews(context: Context, state: HealthWidgetState?): RemoteViews {
  val views = RemoteViews(context.packageName, R.layout.widget_health)
  val current = state ?: HealthWidgetState(done = 0, due = 0, needsYou = emptyList())
  val size = (RING_SIZE_DP * context.resources.displayMetrics.density).roundToInt()
  val primary = ContextCompat.getColor(context, R.color.widget_primary)
  views.setImageViewBitmap(R.id.widget_health_ring, checkRing(size, primary, current.progress, isDone = false, disc = false))
  views.setTextViewText(R.id.widget_health_count, context.getString(R.string.widget_health_count, current.done, current.due))
  views.setTextViewText(
    R.id.widget_health_boss,
    when {
      current.boss != null -> context.getString(R.string.widget_health_boss, current.boss.name, current.boss.healthPercent)
      current.needsBoss -> context.getString(R.string.widget_health_pick_boss)
      else -> ""
    },
  )
  views.setViewVisibility(R.id.widget_health_bonus, if (current.bonusDone > 0) View.VISIBLE else View.GONE)
  views.setTextViewText(R.id.widget_health_bonus, context.resources.getQuantityString(R.plurals.widget_health_bonus, current.bonusDone, current.bonusDone))
  val needs = current.needsYou
  views.setTextViewText(
    R.id.widget_health_needs_label,
    when {
      needs.isNotEmpty() -> context.getString(R.string.today_needs_you)
      current.due > 0 && current.done == current.due -> context.getString(R.string.widget_health_all_done_today)
      else -> context.getString(R.string.widget_health_all_done)
    },
  )
  NeedRows.forEachIndexed { index, row ->
    val need = needs.getOrNull(index)
    views.setViewVisibility(row, if (need != null) View.VISIBLE else View.GONE)
    if (need != null) {
      views.setTextViewText(row, need.name.trim())
      views.setTextViewCompoundDrawablesRelative(row, healthDot(need.health), 0, 0, 0)
    }
  }
  val description = if (needs.isEmpty()) {
    context.getString(R.string.widget_health_described, current.done, current.due)
  } else {
    context.getString(R.string.widget_health_described_needs, current.done, current.due, needs.joinToString { it.name.trim() })
  }
  val bonus = current.bonusDone.takeIf { it > 0 }?.let { context.resources.getQuantityString(R.plurals.widget_health_described_bonus, it, it) }
  views.setContentDescription(R.id.widget_health_root, listOfNotNull(description, bonus).joinToString(" "))
  return views
}

private val NeedRows = listOf(R.id.widget_health_need1, R.id.widget_health_need2, R.id.widget_health_need3)

// The dot of a health, in the Today screen's colors.
private fun healthDot(health: HabitHealth): Int = when (health) {
  HabitHealth.THRIVING -> R.drawable.widget_dot_thriving
  HabitHealth.STEADY -> R.drawable.widget_dot_steady
  HabitHealth.SLIPPING -> R.drawable.widget_dot_slipping
  HabitHealth.BEHIND -> R.drawable.widget_dot_behind
}

private fun healthWord(context: Context, health: HabitHealth): String = context.getString(
  when (health) {
    HabitHealth.THRIVING -> R.string.today_health_thriving
    HabitHealth.STEADY -> R.string.today_health_steady
    HabitHealth.SLIPPING -> R.string.today_health_slipping
    HabitHealth.BEHIND -> R.string.today_health_behind
  },
)

/** The time bank widget, with [minutes] banked today. Taps are set by [HomeWidgets]. */
internal fun timeBankWidgetViews(context: Context, minutes: Int): RemoteViews =
  RemoteViews(context.packageName, R.layout.widget_time_bank).apply {
    setTextViewText(R.id.widget_bank_minutes, context.getString(R.string.widget_bank_minutes, minutes))
    // Below zero when a habit ticked by mistake was unticked after its minutes were spent.
    setTextViewText(R.id.widget_bank_label, context.getString(if (minutes < 0) R.string.widget_bank_owed else R.string.widget_bank_label))
  }
