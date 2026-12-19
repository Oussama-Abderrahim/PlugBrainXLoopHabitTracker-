package app.plugbrain.android.habits.tracker

import app.plugbrain.android.habits.Due
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.loop.LoopHabit
import java.time.DayOfWeek

/** Loop's check mark values, kept as Loop stores them so they can go back to it. A day without one is unknown. */
object Checkmark {
  const val NO = 0

  /** Done by the frequency, not that day: Loop fills these in for habits that aren't daily. */
  const val YES_AUTO = 1
  const val YES_MANUAL = 2
  const val SKIP = 3

  fun isYes(value: Int?): Boolean = value == YES_MANUAL || value == YES_AUTO
}

/**
 * The habits, from Loop Habit Tracker or made here, their check marks by habit id and epoch day, and
 * how each is done in the app ([setups], for the habits set up here). [shields] are the days a
 * shield was bought in the shop for a habit, by habit id. Immutable: every change returns a new one.
 */
data class Tracker(
  val habits: List<LoopHabit> = emptyList(),
  val entries: Map<String, Map<Long, Int>> = emptyMap(),
  val setups: Map<String, HabitSetup> = emptyMap(),
  val shields: Map<String, List<Long>> = emptyMap(),
) {
  /** The habits to show, in Loop's order: archived ones stay saved but hidden. */
  val activeHabits: List<LoopHabit> get() = habits.filterNot { it.isArchived }.sortedBy { it.position }

  fun habit(id: String): LoopHabit? = habits.firstOrNull { it.id == id }

  /** How [id] is done in the app: as set up here, or its default until then. Null for an unknown habit. */
  fun setup(id: String): HabitSetup? = habit(id)?.let(::setupOf)

  /** The active habits as tasks, with their setups, in the list's order. */
  fun toHabits(): List<Habit> = activeHabits.map { setupOf(it).habitOf(it.id, it.name.trim()) }

  private fun setupOf(habit: LoopHabit): HabitSetup = setups[habit.id] ?: HabitSetup.defaultFor(habit)

  /** When [id] is due: its Loop frequency, or the weekdays set here. Null for an unknown habit. */
  fun schedule(id: String): HabitSchedule? =
    habit(id)?.let { HabitSchedule.of(it.frequencyNumerator, it.frequencyDenominator, setupOf(it).weekdays) }

  /** Where [habitId] stands on [day], with weeks starting on [firstDayOfWeek]. Null for an unknown habit. */
  fun due(habitId: String, day: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): Due? =
    schedule(habitId)?.on(day, { value(habitId, it) }, firstDayOfWeek)

  /** [habitId]'s check mark on [day], or null when unknown. */
  fun value(habitId: String, day: Long): Int? = entries[habitId]?.get(day)

  /** With [habitId]'s check mark on [day] set to [value], or cleared when null. */
  fun withValue(habitId: String, day: Long, value: Int?): Tracker {
    val days = entries[habitId].orEmpty()
    val changed = if (value == null) days - day else days + (day to value)
    return copy(entries = entries + (habitId to changed))
  }

  /**
   * A tap on a yes/no day: done, then skipped (a day off that excuses a miss and keeps a streak),
   * then not done again. A no, as Loop marks one, counts as not done: a tap makes it done.
   */
  fun toggled(habitId: String, day: Long): Tracker {
    val next = when (value(habitId, day)) {
      Checkmark.YES_MANUAL -> Checkmark.SKIP
      Checkmark.SKIP -> null
      else -> Checkmark.YES_MANUAL
    }
    return withValue(habitId, day, next)
  }

  /** [habitId]'s score on [today], from 0 to 1, as Loop works it out. */
  fun score(habitId: String, today: Long): Double {
    val habit = habit(habitId) ?: return 0.0
    return HabitScore.compute(habit, entries[habitId].orEmpty(), today)
  }
}

/** [habitId]'s score on each of [days], oldest first. */
fun Tracker.scores(habitId: String, days: LongRange): List<Double> {
  val habit = habit(habitId) ?: return List(days.count()) { 0.0 }
  return HabitScore.series(habit, entries[habitId].orEmpty(), days)
}
