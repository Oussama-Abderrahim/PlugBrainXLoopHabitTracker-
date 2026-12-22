package app.plugbrain.android.ui.habits.editor

import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.season.Season
import java.time.DayOfWeek
import java.time.LocalTime

/** The most a counter can count to. */
const val MAX_COUNTER_TARGET = 10_000

// Loop's blue, for a new habit.
private const val DEFAULT_COLOR = "#039BE5"
private const val DEFAULT_TARGET = 100
private const val DEFAULT_TIMES_PER_WEEK = 3
private const val DEFAULT_TIMES_PER_MONTH = 4
private val DEFAULT_WEEKDAYS = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)

/** How often a habit is due, as the editor offers it; [LOOP] keeps another frequency from Loop. */
enum class HowOften { DAILY, WEEKDAYS, WEEKLY, MONTHLY, LOOP }

/**
 * The habit editor's fields, as typed. [id] is null for a new habit. [tag] groups habits in rows on
 * the Today screen, kept as Loop's category. A counter is done here, on the counter, and the gate
 * can ask for it; otherwise the habit is done away from the phone and ticked. [howOften] picks
 * which of [weekdays], [timesPerWeek] or [timesPerMonth] apply, or Loop's [loopFrequency].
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
  val howOften: HowOften = HowOften.DAILY,
  val weekdays: Set<DayOfWeek> = DEFAULT_WEEKDAYS,
  val timesPerWeek: Int = DEFAULT_TIMES_PER_WEEK,
  val timesPerMonth: Int = DEFAULT_TIMES_PER_MONTH,
  val loopFrequency: Pair<Int, Int> = 1 to 1,
  val isBonus: Boolean = false,
  val season: Season? = null,
  val showErrors: Boolean = false,
) {
  val isNew: Boolean get() = id == null

  val isNameMissing: Boolean get() = name.isBlank()

  /** A counter needs its phrase; what to do for any other habit is optional. */
  val isPhraseMissing: Boolean get() = isCounter && text.isBlank()

  val isTargetInvalid: Boolean get() = isCounter && target.trim().toIntOrNull() !in 1..MAX_COUNTER_TARGET

  val isWindowEmpty: Boolean get() = isTimed && start == end

  val isWeekdaysMissing: Boolean get() = howOften == HowOften.WEEKDAYS && weekdays.isEmpty()

  val isValid: Boolean get() = listOf(isNameMissing, isPhraseMissing, isTargetInvalid, isWindowEmpty, isWeekdaysMissing).none { it }

  /** When the habit is due. Its frequency is what Loop keeps: set days are as many days in 7. */
  fun schedule(): HabitSchedule = when (howOften) {
    HowOften.DAILY -> HabitSchedule.EVERY_DAY
    HowOften.WEEKDAYS -> HabitSchedule(times = weekdays.size, perDays = HabitSchedule.WEEK, weekdays = weekdays)
    HowOften.WEEKLY -> HabitSchedule(times = timesPerWeek, perDays = HabitSchedule.WEEK)
    HowOften.MONTHLY -> HabitSchedule(times = timesPerMonth, perDays = HabitSchedule.MONTH)
    HowOften.LOOP -> HabitSchedule.of(loopFrequency.first, loopFrequency.second)
  }

  /** How the habit is done and what it earns, once [isValid]. */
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
      weekdays = schedule().weekdays,
      isBonus = isBonus,
      season = season,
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
        isBonus = setup.isBonus,
        season = setup.season,
      ).withSchedule(HabitSchedule.of(habit.frequencyNumerator, habit.frequencyDenominator, setup.weekdays))
    }
  }
}

// The form's schedule fields for [schedule]; the others keep their defaults, to switch to.
private fun HabitForm.withSchedule(schedule: HabitSchedule): HabitForm = when (schedule.kind) {
  HabitSchedule.Kind.DAILY -> copy(howOften = HowOften.DAILY)
  HabitSchedule.Kind.WEEKDAYS -> copy(howOften = HowOften.WEEKDAYS, weekdays = schedule.weekdays)
  HabitSchedule.Kind.WEEKLY -> copy(howOften = HowOften.WEEKLY, timesPerWeek = schedule.times)
  HabitSchedule.Kind.MONTHLY -> copy(howOften = HowOften.MONTHLY, timesPerMonth = schedule.times)
  HabitSchedule.Kind.OTHER -> copy(howOften = HowOften.LOOP, loopFrequency = schedule.times to schedule.perDays)
}
