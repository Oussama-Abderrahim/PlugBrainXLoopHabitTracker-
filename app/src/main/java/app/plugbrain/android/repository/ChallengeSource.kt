package app.plugbrain.android.repository

import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.TaskProgress

/** Where the gate gets its habits. */
interface ChallengeSource {
  /** The habit to ask for now, or null when every habit that can be done now is done today. */
  suspend fun nextChallenge(): HabitChallenge?

  /** Saves how far a habit task got, so leaving halfway resumes there. */
  suspend fun saveProgress(challenge: HabitChallenge, progress: TaskProgress) = Unit

  /** Another habit to switch to from [current], for the gate's "Another habit"; null when there's none. */
  suspend fun anotherChallenge(current: HabitChallenge): HabitChallenge? = null
}
