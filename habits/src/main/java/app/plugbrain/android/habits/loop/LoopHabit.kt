package app.plugbrain.android.habits.loop

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitTask
import kotlin.math.ceil

/**
 * A habit as Loop Habit Tracker exports it: one row of the Habits.csv in its "Export as CSV" zip.
 * Its check marks come from the zip's Checkmarks.csv, into the [app.plugbrain.android.habits.tracker.Tracker].
 *
 * Habits made in this app are kept the same way, as yes/no habits, so they could go back to Loop.
 *
 * @param position its place in Loop's list, from 1.
 * @param color Loop's color for it, as "#RRGGBB".
 * @param id how the tracker knows it: `loop:` and its Loop name for one from Loop, the only id
 *   Habits.csv has, or `habit:` and a random id for one made here. It stays when the habit is renamed.
 */
data class LoopHabit(
  val name: String,
  val type: Type,
  val position: Int = 0,
  val color: String = "",
  val question: String = "",
  val description: String = "",
  val frequencyNumerator: Int = 1,
  val frequencyDenominator: Int = 1,
  val unit: String = "",
  /** Only numerical habits have a target. */
  val targetType: TargetType? = null,
  val targetValue: Double? = null,
  val isArchived: Boolean = false,
  val category: String = "",
  val id: String = LOOP_ID_PREFIX + name.trim(),
) {
  enum class Type { YES_NO, NUMERICAL }

  enum class TargetType { AT_LEAST, AT_MOST }

  val isNumerical: Boolean get() = type == Type.NUMERICAL

  /** Loop's frequency in a few characters: "1/1" every day, "3/7" three times a week. */
  val frequency: String get() = "$frequencyNumerator/$frequencyDenominator"

  /**
   * The habit to use as a task, or null when it can't be one: archived habits, and "at most" limits
   * such as "No more than 2 coffees", which have nothing to do.
   *
   * Yes/no habits become a confirmation and numerical "at least" ones a counter up to their target.
   * Both show the habit's question, or its name when it has none. The level is the number in the
   * Loop category ("2", "Level 2", "مستوى ٢"), so habits can be leveled from Loop itself, or
   * [defaultLevel] when the category has no number.
   */
  fun toHabit(defaultLevel: Int = 0): Habit? {
    val task = if (isArchived) null else task()
    return task?.let {
      Habit(id = id, name = name.trim(), level = level() ?: defaultLevel, task = it)
    }
  }

  private fun task(): HabitTask? {
    val text = question.trim().ifEmpty { name.trim() }
    return when (type) {
      Type.YES_NO -> HabitTask.Confirm(text)
      Type.NUMERICAL -> counterTarget()?.let { HabitTask.Counter(text = text, target = it) }
    }
  }

  private fun counterTarget(): Int? {
    val value = targetValue ?: return null
    return if (targetType == TargetType.AT_LEAST && value > 0) ceil(value).toInt() else null
  }

  private fun level(): Int? = Regex("\\d+").find(normalizeDigits(category))?.value?.toIntOrNull()

  companion object {
    /**
     * Habits.csv has no stable id, so imported habits are known by name: renaming one in Loop and
     * importing again starts its progress over.
     */
    const val LOOP_ID_PREFIX = "loop:"

    /** The id prefix of habits made in this app. */
    const val APP_ID_PREFIX = "habit:"
  }
}
