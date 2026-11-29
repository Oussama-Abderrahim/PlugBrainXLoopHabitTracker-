package app.plugbrain.android.habits

import java.time.LocalTime
import kotlin.random.Random

/**
 * Picks the habit to ask for when the apps get blocked.
 *
 * - **Time slots.** A habit with a time slot (a نافلة prayer) is only asked inside it. While its slot
 *   is open and it isn't done today, it comes before everything else, whatever the level: that's
 *   the moment for it.
 * - **Level.** Otherwise, habits of the current difficulty level. Levels are the user's own and can
 *   have gaps, so when no habit has that level, the closest level below is used, or the lowest one
 *   when the current level is below them all.
 * - **Today first.** Within the level, habits not done today come first, so blocks push the day's
 *   habits forward. Done ones worth another round (more تسبيح) come next. Done ones that aren't (a
 *   prayer) don't come back the same day, and their level is skipped when nothing else is left in it.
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
    val dueInSlot = if (slotHabitsFirst) available.filter { it.window != null && it.isPending(done(it)) } else emptyList()
    val pool = dueInSlot.ifEmpty { atLevel(available.filter { it.isAskable(done(it)) }, level, ::done) }
    if (pool.isEmpty()) return null
    val habit = pool.filter { it.id != lastHabitId }.ifEmpty { pool }.random(random)
    return HabitChallenge(habit, doneToday = done(habit))
  }

  /** The habits of the level closest to [level], the ones not done today first. */
  private fun atLevel(askable: List<Habit>, level: Int, done: (Habit) -> Int): List<Habit> {
    val levels = askable.map { it.level }.toSet()
    val chosenLevel = levels.filter { it <= level }.maxOrNull() ?: levels.minOrNull() ?: return emptyList()
    val atLevel = askable.filter { it.level == chosenLevel }
    return atLevel.filter { it.isPending(done(it)) }.ifEmpty { atLevel }
  }
}

/** The highest level among [habits], which caps the progressive difficulty; null when there are none. */
fun maxLevel(habits: List<Habit>): Int? = habits.maxOfOrNull { it.level }
