package app.plugbrain.android.ui.habits.editor

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import java.time.LocalTime

/** The most a counter can count to. */
const val MAX_COUNTER_TARGET = 10_000

// Loop's blue, for a new habit.
private const val DEFAULT_COLOR = "#039BE5"
private const val DEFAULT_TARGET = 100

/**
 * The habit editor's fields, as typed. [id] is null for a new habit. [tag] groups habits in rows on
 * the Today screen, kept as Loop's category. A counter is done here, on the counter, and the gate
 * can ask for it; otherwise the habit is done away from the phone and ticked.
 * [showErrors] once saving was tried, so a new form doesn't open full of errors.
 */
data class HabitForm(
  val id: String? = null,
  val name: String = "",
  val tag: String = "",
  val color: String = DEFAULT_COLOR,
  val isCounter: Boolean = true,
  val text: String = "",
  val target: String = DEFAULT_TARGET.toString(),
  val isTimed: Boolean = false,
  val start: LocalTime = LocalTime.MIDNIGHT,
  val end: LocalTime = LocalTime.NOON,
  val rewardMinutes: Int = Habit.DEFAULT_REWARD_MINUTES,
  val level: Int = 0,
  val showErrors: Boolean = false,
) {
  val isNew: Boolean get() = id == null

  val isNameMissing: Boolean get() = name.isBlank()

  /** A counter needs its phrase; what to do for any other habit is optional. */
  val isPhraseMissing: Boolean get() = isCounter && text.isBlank()

  val isTargetInvalid: Boolean get() = isCounter && target.trim().toIntOrNull() !in 1..MAX_COUNTER_TARGET

  val isWindowEmpty: Boolean get() = isTimed && start == end

  val isValid: Boolean get() = listOf(isNameMissing, isPhraseMissing, isTargetInvalid, isWindowEmpty).none { it }

  /** How the habit is done and what it earns, once [isValid]. Only counters have a gate level. */
  fun setup(): HabitSetup {
    val task = if (isCounter) {
      HabitTask.Counter(text = text.trim(), target = target.trim().toInt())
    } else {
      HabitTask.Confirm(text.trim().ifEmpty { name.trim() })
    }
    return HabitSetup(
      task = task,
      window = if (isTimed) TimeWindow(start, end) else null,
      rewardMinutes = rewardMinutes,
      level = if (isCounter) level else 0,
    )
  }

  companion object {
    /** The form for editing [habit], set up as [setup]. */
    fun of(habit: LoopHabit, setup: HabitSetup): HabitForm {
      val counter = setup.task as? HabitTask.Counter
      val name = habit.name.trim()
      return HabitForm(
        id = habit.id,
        name = name,
        tag = habit.category.trim(),
        color = habit.color.ifEmpty { DEFAULT_COLOR },
        isCounter = counter != null,
        // A confirmation of its own name has nothing more to say.
        text = setup.task.text.takeUnless { counter == null && it == name }.orEmpty(),
        target = (counter?.target ?: DEFAULT_TARGET).toString(),
        isTimed = setup.window != null,
        start = setup.window?.start ?: LocalTime.MIDNIGHT,
        end = setup.window?.end ?: LocalTime.NOON,
        rewardMinutes = setup.rewardMinutes,
        level = setup.level,
      )
    }
  }
}
