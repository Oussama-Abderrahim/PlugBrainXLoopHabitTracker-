package app.plugbrain.android.habits

import kotlin.random.Random

/**
 * Picks the habit to ask for when the apps get blocked.
 *
 * - **Level.** Habits of the current difficulty level. Levels are the user's own and can have gaps, so
 *   when no habit has that level, the closest level below is used, or the lowest one when the current
 *   level is below them all.
 * - **Today first.** Within the level, habits not done today come first, so blocks push the day's
 *   habits forward. Done ones worth another round (more تسبيح) come next. Done ones that aren't (a
 *   prayer) don't come back the same day, and their level is skipped when nothing else is left in it.
 * - **Variety.** Same-level habits come up at random, and never twice in a row when there is another.
 */
class HabitPicker(private val random: Random = Random.Default) {
  /**
   * @param doneToday steps done today by habit id; habits missing from it weren't started.
   * @param lastHabitId the habit asked last time, to avoid asking it again right away.
   * @return null when there's no habit left to ask, so the caller can fall back to another challenge.
   */
  fun pick(
    habits: List<Habit>,
    level: Int,
    doneToday: Map<String, Int>,
    lastHabitId: String? = null,
  ): HabitChallenge? {
    fun done(habit: Habit) = doneToday[habit.id] ?: 0

    val askable = habits.filter { it.isAskable(done(it)) }
    val chosenLevel = closestLevel(askable.map { it.level }.toSet(), level) ?: return null
    val atLevel = askable.filter { it.level == chosenLevel }
    val pool = atLevel.filter { it.isPending(done(it)) }.ifEmpty { atLevel }
    val habit = pool.filter { it.id != lastHabitId }.ifEmpty { pool }.random(random)
    return HabitChallenge(habit, doneToday = done(habit))
  }

  private fun closestLevel(levels: Set<Int>, level: Int): Int? =
    levels.filter { it <= level }.maxOrNull() ?: levels.minOrNull()
}

/** The highest level among [habits], which caps the progressive difficulty; null when there are none. */
fun maxLevel(habits: List<Habit>): Int? = habits.maxOfOrNull { it.level }
