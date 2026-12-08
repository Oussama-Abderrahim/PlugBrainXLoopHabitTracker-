package app.plugbrain.android.widgets

import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.ui.today.presentation.TodayHabits

/** A habit the health widget names, with its health for its dot. */
data class NeedsYou(
  val name: String,
  val health: HabitHealth,
)

/**
 * What the health widget shows: the musts [done] of the [due] today and the [bonusDone] bonus
 * habits done, up to [MAX_NEEDS] habits that need you (bonuses too), and the Brain's [level], null
 * before any habit was done.
 */
data class HealthWidgetState(
  val done: Int,
  val due: Int,
  val needsYou: List<NeedsYou>,
  val level: Int?,
  val bonusDone: Int = 0,
) {
  val progress: Float get() = if (due == 0) 0f else done.toFloat() / due

  companion object {
    const val MAX_NEEDS = 3

    fun of(today: TodayHabits): HealthWidgetState = HealthWidgetState(
      done = today.doneCount,
      due = today.totalCount,
      needsYou = today.needsYou.take(MAX_NEEDS).map { NeedsYou(it.name, it.health) },
      level = today.brain?.takeIf { it.xp > 0 }?.level?.level,
      bonusDone = today.bonusDone,
    )
  }
}
