package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random

/**
 * Picks the habit to ask for when the apps get blocked.
 *
 * - **Time slots.** A habit with a time slot (a نافلة prayer) is only asked inside it. While its slot
 *   is open and it isn't done today, it comes before everything else, whatever the level: that's
 *   the moment for it.
 * - **Today first.** Habits not done today come before any done one, so once a habit is ticked the
 *   gate moves on to another. Done ones worth another round (more تسبيح) come back only when
 *   nothing else is left; done ones that aren't (a prayer) don't come back the same day.
 * - **Level.** Among those, habits of the current difficulty level. Levels are the user's own and
 *   can have gaps, so when no habit has that level, the closest level below is used, or the lowest
 *   one when the current level is below them all.
 * - **Variety.** Habits come up at random, and never twice in a row when there is another.
 */
class HabitPicker(
  private val random: Random = Random.Default,
  /** Off: a habit in its open slot only joins the habits of its level, instead of coming first. */
  private val slotHabitsFirst: Boolean = true,
) {
  /**
   * @param doneToday steps done today by habit id; habits missing from it weren't started.
   * @param time the time of day now, to tell which time slots are open.
   * @param lastHabitId the habit asked last time, to avoid asking it again right away.
   * @return null when there's no habit left to ask, so the caller can fall back to another challenge.
   */
  fun pick(
    habits: List<Habit>,
    level: Int,
    doneToday: Map<String, Int>,
    time: LocalTime,
    lastHabitId: String? = null,
  ): HabitChallenge? {
    fun done(habit: Habit) = doneToday[habit.id] ?: 0

    val available = habits.filter { it.isInWindow(time) }
    val pending = available.filter { it.isPending(done(it)) }
    val dueInSlot = if (slotHabitsFirst) pending.filter { it.window != null } else emptyList()
    val pool = dueInSlot
      .ifEmpty { closestLevel(pending, level) }
      .ifEmpty { closestLevel(available.filter { it.isAskable(done(it)) }, level) }
    if (pool.isEmpty()) return null
    val habit = pool.filter { it.id != lastHabitId }.ifEmpty { pool }.random(random)
    return HabitChallenge(habit, doneToday = done(habit))
  }

  /**
   * The habit after [currentId] for the gate's "Another habit": the next one in the list not done
   * today, else the next one worth another round, whatever its level. Pressing again goes on round
   * the list. Null when there's no other habit to switch to.
   */
  fun alternative(
    habits: List<Habit>,
    currentId: String,
    doneToday: Map<String, Int>,
    time: LocalTime,
  ): HabitChallenge? {
    fun done(habit: Habit) = doneToday[habit.id] ?: 0

    val available = habits.filter { it.isInWindow(time) }
    val current = available.indexOfFirst { it.id == currentId }
    val others = if (current < 0) available else available.drop(current + 1) + available.take(current)
    val habit = others.firstOrNull { it.isPending(done(it)) } ?: others.firstOrNull { it.isAskable(done(it)) }
    return habit?.let { HabitChallenge(it, doneToday = done(it)) }
  }

  /** The habits of the level closest to [level]: the closest below, or the lowest one above. */
  private fun closestLevel(candidates: List<Habit>, level: Int): List<Habit> {
    val levels = candidates.map { it.level }.toSet()
    val chosen = levels.filter { it <= level }.maxOrNull() ?: levels.minOrNull()
    return candidates.filter { it.level == chosen }
  }
}

/** The highest level among [habits], which caps the progressive difficulty; null when there are none. */
fun maxLevel(habits: List<Habit>): Int? = habits.maxOfOrNull { it.level }
