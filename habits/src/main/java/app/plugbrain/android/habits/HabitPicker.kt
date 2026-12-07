package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random

/**
 * Picks the habit to ask for when the apps get blocked.
 *
 * - **Not done yet.** Only habits not done today come up: a habit already done doesn't come back the
 *   same day. When none is left, there is nothing to ask.
 * - **Time slots.** A habit with a time slot (a نافلة prayer) is only asked inside it, and while its
 *   slot is open it comes before the habits without one: that's the moment for it.
 * - **Variety.** Habits come up at random, and never twice in a row when there is another.
 */
class HabitPicker(
  private val random: Random = Random.Default,
  /** Off: a habit in its open slot comes up at random with the others, instead of first. */
  private val slotHabitsFirst: Boolean = true,
) {
  /**
   * @param doneToday steps done today by habit id; habits missing from it weren't started.
   * @param time the time of day now, to tell which time slots are open.
   * @param lastHabitId the habit asked last time, to avoid asking it again right away.
   * @return null when there's no habit left to ask.
   */
  fun pick(
    habits: List<Habit>,
    doneToday: Map<String, Int>,
    time: LocalTime,
    lastHabitId: String? = null,
  ): HabitChallenge? {
    val pending = pending(habits, doneToday, time)
    val inSlot = if (slotHabitsFirst) pending.filter { it.window != null } else emptyList()
    val pool = inSlot.ifEmpty { pending }
    if (pool.isEmpty()) return null
    val habit = pool.filter { it.id != lastHabitId }.ifEmpty { pool }.random(random)
    return HabitChallenge(habit, doneToday = doneToday[habit.id] ?: 0)
  }

  /**
   * The habit after [currentId] for the gate's "Another habit": the next one in the list not done
   * today. Pressing again goes on round the list. Null when there's no other habit to switch to.
   */
  fun alternative(
    habits: List<Habit>,
    currentId: String,
    doneToday: Map<String, Int>,
    time: LocalTime,
  ): HabitChallenge? {
    val available = habits.filter { it.isInWindow(time) }
    val current = available.indexOfFirst { it.id == currentId }
    val others = if (current < 0) available else available.drop(current + 1) + available.take(current)
    val habit = others.firstOrNull { it.isPending(doneToday[it.id] ?: 0) }
    return habit?.let { HabitChallenge(it, doneToday = doneToday[it.id] ?: 0) }
  }

  private fun pending(habits: List<Habit>, doneToday: Map<String, Int>, time: LocalTime): List<Habit> =
    habits.filter { it.isInWindow(time) && it.isPending(doneToday[it.id] ?: 0) }
}
