package app.plugbrain.android.habits.season

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit

/**
 * Ramadan's habits, added with one tap: each due only in its season, in a row of their own, and
 * edited like any other once added. In Ramadan every coin a fight or the raid pays counts twice.
 */
object RamadanPack {
  const val TAG = "رمضان"
  private const val COLOR = "#5E35B1"
  const val COIN_FACTOR = 2

  /** The habits, each with how it's done and its season. */
  val habits: List<Pair<LoopHabit, HabitSetup>> = listOf(
    preset("ramadan:fasting", "🌙 الصيام", Season.RAMADAN_DAYS, reward = 30),
    preset("ramadan:tarawih", "🕌 التراويح", Season.RAMADAN_NIGHTS, reward = 20),
    preset("ramadan:juz", "📖 جزء من القرآن", Season.RAMADAN_DAYS, reward = 20),
    preset("ramadan:sadaqa", "💝 الصدقة", Season.RAMADAN_DAYS, reward = 10, isBonus = true),
    preset("ramadan:qiyam", "🌌 قيام العشر الأواخر", Season.LAST_TEN_NIGHTS, reward = 30),
  )

  /** Whether [tracker] has every habit of the pack already. */
  fun isAdded(tracker: Tracker): Boolean = habits.all { (habit, _) -> tracker.habit(habit.id) != null }

  /** [tracker] with the pack's habits it doesn't have yet, after its own; the ones it has stay as they are. */
  fun addedTo(tracker: Tracker): Tracker =
    habits.filter { (habit, _) -> tracker.habit(habit.id) == null }.fold(tracker) { added, (habit, setup) -> added.withHabit(habit, setup) }

  /** [result] with its coins doubled when it's settled in Ramadan; a debt stays as it is. */
  fun coinsOf(result: FightResult, shift: Int): FightResult =
    if (result.coins > 0 && Ramadan.on(result.day, shift) != null) result.copy(coins = result.coins * COIN_FACTOR) else result

  private fun preset(id: String, name: String, season: Season, reward: Int, isBonus: Boolean = false): Pair<LoopHabit, HabitSetup> =
    LoopHabit(name = name, type = LoopHabit.Type.YES_NO, color = COLOR, category = TAG, id = id) to
      HabitSetup(HabitTask.Confirm(name), rewardMinutes = reward, isBonus = isBonus, season = season)
}
