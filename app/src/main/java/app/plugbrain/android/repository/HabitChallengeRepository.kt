package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.datastore.getHabitProgress
import app.plugbrain.android.datastore.getLastHabitId
import app.plugbrain.android.datastore.getProgressiveDifficulty
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.datastore.setLastHabitId
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitPicker
import app.plugbrain.android.habits.TaskProgress
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.maxLevel
import app.plugbrain.android.habits.timeOfDay
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.flow.first

/**
 * Challenges from the user's habits: the one [HabitPicker] picks for the current level and time of
 * day, resuming today's progress. When no habit is left to ask, a math challenge takes its place,
 * so the apps are never unlocked for nothing.
 */
class HabitChallengeRepository(
  private val dataStore: DataStore<Preferences>,
  private val habitRepository: HabitRepository,
  private val math: ChallengeSource,
  private val clock: Clock,
  private val picker: HabitPicker = HabitPicker(),
) : ChallengeSource {
  override suspend fun nextChallenge(): Challenge {
    val challenge = picker.pick(
      habits = habitRepository.habits(),
      level = dataStore.getProgressiveDifficulty().first(),
      doneToday = dataStore.getHabitProgress(today()).first(),
      time = timeOfDay(clock.now()),
      lastHabitId = dataStore.getLastHabitId().first(),
    )
    challenge?.let { dataStore.setLastHabitId(it.habit.id) }
    return challenge ?: math.nextChallenge()
  }

  override suspend fun maxDifficulty(): Int = maxLevel(habitRepository.habits()) ?: math.maxDifficulty()

  override suspend fun saveProgress(challenge: HabitChallenge, progress: TaskProgress) {
    dataStore.setHabitProgress(challenge.habit.id, today(), challenge.doneTodayWith(progress))
  }

  private fun today(): Long = epochDay(clock.now())
}
