package app.plugbrain.android.repository

import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.TaskProgress

/** Where the challenge screen gets its challenges: math problems, or the user's habits. */
interface ChallengeSource {
  /** A challenge at the current difficulty level. */
  suspend fun nextChallenge(): Challenge

  /** The highest level, which caps the difficulty that each solve raises. */
  suspend fun maxDifficulty(): Int

  /** Saves how far a habit task got, so leaving halfway resumes there. Math has nothing to save. */
  suspend fun saveProgress(challenge: HabitChallenge, progress: TaskProgress) = Unit

  /** Another challenge to switch to from [current], for the gate's "Another habit"; null when there's none. */
  suspend fun anotherChallenge(current: Challenge): Challenge? = null
}
