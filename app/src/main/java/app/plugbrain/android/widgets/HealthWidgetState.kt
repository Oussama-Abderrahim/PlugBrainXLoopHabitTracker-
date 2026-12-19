package app.plugbrain.android.widgets

import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.ui.today.presentation.TodayHabits

/** A habit the health widget names, with its health for its dot. */
data class NeedsYou(
  val name: String,
  val health: HabitHealth,
)

/** The boss fought, for the health widget: its [name] and the [healthPercent] it has left. */
data class WidgetBoss(
  val name: String,
  val healthPercent: Int,
)

/**
 * What the health widget shows: the musts [done] of the [due] today and the [bonusDone] bonus
 * habits done, up to [MAX_NEEDS] habits that need you (bonuses too), and the [boss] fought, or that
 * one [needs picking][needsBoss] between fights.
 */
data class HealthWidgetState(
  val done: Int,
  val due: Int,
  val needsYou: List<NeedsYou>,
  val boss: WidgetBoss? = null,
  val bonusDone: Int = 0,
  val needsBoss: Boolean = false,
) {
  val progress: Float get() = if (due == 0) 0f else done.toFloat() / due

  companion object {
    const val MAX_NEEDS = 3

    fun of(today: TodayHabits, boss: BossStatus? = null): HealthWidgetState = HealthWidgetState(
      done = today.doneCount,
      due = today.totalCount,
      needsYou = today.needsYou.take(MAX_NEEDS).map { NeedsYou(it.name, it.health) },
      boss = (boss as? BossStatus.Fighting)?.state?.let { state ->
        // Rounded up: a boss still standing never shows 0%.
        WidgetBoss(state.fight.boss?.name ?: state.fight.bossId, ((state.healthLeft * PERCENT + state.fight.health - 1) / state.fight.health).toInt())
      },
      bonusDone = today.bonusDone,
      needsBoss = boss is BossStatus.Between,
    )

    private const val PERCENT = 100
  }
}
