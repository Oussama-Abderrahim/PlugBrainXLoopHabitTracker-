package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.datastore.getHabitProgress
import app.plugbrain.android.datastore.getLastHabitId
import app.plugbrain.android.datastore.getProgressiveDifficulty
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.datastore.setLastHabitId
import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitPicker
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.journal.JournalSource
import app.plugbrain.android.habits.maxLevel
import app.plugbrain.android.habits.timeOfDay
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.first

/**
 * Challenges from the user's habits: the one [HabitPicker] picks for the current level and time of
 * day, resuming today's progress. When no habit is left to ask, a math challenge takes its place,
 * so the apps are never unlocked for nothing.
 *
 * The habit [tracker] and the gate share their check marks: a habit ticked in the tracker today
 * counts as done for the gate, and one finished at the gate is ticked in the tracker.
 */
class HabitChallengeRepository(
  private val dataStore: DataStore<Preferences>,
  private val habitRepository: HabitRepository,
  private val math: ChallengeSource,
  private val clock: Clock,
  private val picker: HabitPicker = HabitPicker(),
  private val tracker: TrackerRepository? = null,
  private val journal: Journal = Journal.None,
) : ChallengeSource {
  override suspend fun nextChallenge(): Challenge {
    val habits = habitRepository.gateHabits()
    val today = today()
    val challenge = picker.pick(
      habits = habits,
      level = dataStore.getProgressiveDifficulty().first(),
      doneToday = withTrackerChecks(dataStore.getHabitProgress(today).first(), habits, today),
      time = timeOfDay(clock.now()),
      lastHabitId = dataStore.getLastHabitId().first(),
    )
    challenge?.let { dataStore.setLastHabitId(it.habit.id) }
    return challenge ?: math.nextChallenge()
  }

  override suspend fun anotherChallenge(current: Challenge): Challenge? {
    val habits = habitRepository.gateHabits()
    val today = today()
    val doneToday = withTrackerChecks(dataStore.getHabitProgress(today).first(), habits, today)
    return (current as? HabitChallenge)?.let { picker.alternative(habits, it.habit.id, doneToday, timeOfDay(clock.now())) }
  }

  override suspend fun maxDifficulty(): Int = maxLevel(habitRepository.gateHabits()) ?: math.maxDifficulty()

  override suspend fun saveProgress(challenge: HabitChallenge, progress: TaskProgress) {
    val today = today()
    val doneToday = challenge.doneTodayWith(progress)
    dataStore.setHabitProgress(challenge.habit.id, today, doneToday)
    if (doneToday >= challenge.habit.task.target) tick(challenge.habit, today)
  }

  // A habit done in the tracker today is done for the gate too, and so is one not due today: off its
  // days, or its week or month has all it needs. A counter can still come back for another round.
  private suspend fun withTrackerChecks(progress: Map<String, Int>, habits: List<Habit>, today: Long): Map<String, Int> {
    val checks = tracker?.current() ?: return progress
    val done = habits.filter { checks.due(it.id, today, firstDayOfWeek())?.state in NOT_PENDING }
    return progress + done.associate { it.id to maxOf(progress[it.id] ?: 0, it.task.target) }
  }

  // Only habits the tracker knows, from the Loop import, and not already marked done today.
  // The gate banks the reward itself, once the habit is done.
  private suspend fun tick(habit: Habit, today: Long) {
    var ticked = false
    tracker?.update { checks ->
      val known = checks.habit(habit.id) != null
      ticked = known && !Checkmark.isYes(checks.value(habit.id, today))
      if (ticked) checks.withValue(habit.id, today, Checkmark.YES_MANUAL) else checks
    }
    if (ticked) journal.log(JournalEvent.TICK, habit = habit.id, value = habit.rewardMinutes.toLong(), source = JournalSource.GATE, day = today)
  }

  private fun today(): Long = clock.today()

  private companion object {
    val NOT_PENDING = setOf(DueState.DONE, DueState.MET, DueState.OFF)
  }
}
