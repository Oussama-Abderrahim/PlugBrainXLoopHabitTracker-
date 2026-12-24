package app.plugbrain.android.ui.today.presentation

import app.plugbrain.android.habits.Due
import app.plugbrain.android.habits.DueState
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.away.Comeback
import app.plugbrain.android.habits.away.awayOn
import app.plugbrain.android.habits.boss.Stakes
import app.plugbrain.android.habits.game.Brain
import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.misses.MissLedger
import app.plugbrain.android.habits.season.Ramadan
import app.plugbrain.android.habits.season.RamadanDates
import app.plugbrain.android.habits.season.RamadanPack
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.habitsOn
import java.time.DayOfWeek

/**
 * Today's habits, to tick at a glance like a home screen of habit widgets: in rows by tag, with how
 * much of the day is done.
 *
 * @param doneCount the must-do habits done today, of the [totalCount] due today.
 * @param bonusDone the bonus habits done today, which don't count in the total.
 * @param earnedMinutes the rewards of the habits done today.
 * @param strength the habits' average score, from 0 to 1, as Loop works it out.
 * @param needsYou the habits still due today, musts and bonuses, that are slipping or falling
 *   behind, or whose week or month needs every day left; the worst first, musts before bonuses.
 * @param brain the XP, from every habit done, and the perfect days in a row.
 * @param lostMinutes what the musts missed today, at the end of their time of day, cost.
 * @param missedYesterday the musts missed yesterday that still cost minutes, as yesterday's tiles
 *   with what each costs: a skip pass can save them still.
 */
data class TodayHabits(
  val groups: List<HabitGroup>,
  val doneCount: Int,
  val totalCount: Int,
  val earnedMinutes: Int,
  val strength: Float,
  val bonusDone: Int = 0,
  val needsYou: List<HabitTile> = emptyList(),
  val brain: Brain? = null,
  val lostMinutes: Int = 0,
  val isDoubleBank: Boolean = false,
  val missedYesterday: List<HabitTile> = emptyList(),
  val ramadan: RamadanState? = null,
  val away: AwayState? = null,
  val comeback: Comeback? = null,
) {
  /** The musts missed today, once each, for the quick shop. */
  val missedMusts: List<HabitTile> get() = groups.flatMap { it.tiles }.filter { it.isMissed && !it.isBonus }.distinctBy { it.id }
}

/** Away on [today], for its card: the [stretch] away it's in. */
data class AwayState(val stretch: LongRange, val today: Long) {
  /** The days left away, today included. */
  val daysLeft: Int get() = (stretch.last - today + 1).toInt()
}

/**
 * Ramadan on [today], for its card: the [dates] of the one on or coming within [RamadanState.AHEAD_DAYS]
 * days, moved by [shift] days from the Umm al-Qura calendar's, and whether its habits are [isPackAdded].
 */
data class RamadanState(
  val dates: RamadanDates,
  val today: Long,
  val shift: Int = 0,
  val isPackAdded: Boolean = false,
) {
  /** Ramadan's day number today, from 1, or null before it. */
  val day: Int? get() = dates.dayOf(today)

  val daysToGo: Int get() = (dates.first - today).toInt()

  val isLastTen: Boolean get() = dates.isLastTen(today)

  companion object {
    /** How long before Ramadan its card comes, to add its habits in time. */
    const val AHEAD_DAYS = 30

    /** Ramadan on [today] for [tracker], or null when it's further than [AHEAD_DAYS] days. */
    fun of(tracker: Tracker, today: Long): RamadanState? {
      val dates = Ramadan.around(today, tracker.ramadanShift)
      return RamadanState(dates, today, tracker.ramadanShift, RamadanPack.isAdded(tracker)).takeIf { dates.first - today <= AHEAD_DAYS }
    }
  }
}

/** The habits with one [tag], or of one Loop color when they have none (then [tag] is null). */
data class HabitGroup(
  val tag: String?,
  val tiles: List<HabitTile>,
)

/**
 * A habit as a tile: its Loop color and score ring, ticked once done today. [due] says whether it's
 * still due today: a habit not due, or whose week or month has all it needs, rests. Then its
 * [health], and its [streak]: days in a row, or weeks or months for a habit counted in them.
 * [isMissed] once it's marked not done today, by hand or as its time of day ended, which cost
 * [lostMinutes]. Its streak holds [shields].
 */
data class HabitTile(
  val id: String,
  val name: String,
  val color: String,
  val score: Float,
  val isDone: Boolean,
  val rewardMinutes: Int,
  val due: DueState = if (isDone) DueState.DONE else DueState.DUE,
  val isBonus: Boolean = false,
  val health: HabitHealth = HabitHealth.STEADY,
  val streak: Int = 0,
  val isMissed: Boolean = false,
  val lostMinutes: Int = 0,
  val shields: Int = 0,
) {
  val isResting: Boolean get() = !isDone && (due == DueState.MET || due == DueState.OFF)
}

/**
 * The tracker's yes/no habits on [today]. Groups are tags, then Loop colors for the habits without a
 * tag, each in the order of its first habit in the list, its habits in list order. Weeks start on
 * [firstDayOfWeek], for the habits due a few times a week. [misses] says what the ones missed cost.
 * On a [double bank day][isDoubleBank], rewards count twice.
 */
fun todayHabits(
  tracker: Tracker,
  today: Long,
  firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
  misses: MissLedger = MissLedger(),
  isDoubleBank: Boolean = false,
): TodayHabits {
  val factor = if (isDoubleBank) Stakes.DOUBLE_BANK_FACTOR else 1
  val rewards = tracker.toHabits().associate { it.id to it.rewardMinutes * factor }
  // A seasonal habit shows only in its season.
  val habits = tracker.habitsOn(today).filterNot { it.isNumerical }
  val dues = habits.associate { it.id to (tracker.due(it.id, today, firstDayOfWeek) ?: Due(DueState.DUE)) }
  val tiles = habits.map { habit ->
    val history = HabitHistory(tracker, habit.id, firstDayOfWeek)
    val streak = Streak.of(history, today)
    val value = tracker.value(habit.id, today)
    HabitTile(
      id = habit.id,
      name = habit.name.trim(),
      color = habit.color,
      score = tracker.score(habit.id, today).toFloat(),
      isDone = Checkmark.isYes(value),
      rewardMinutes = rewards[habit.id] ?: 0,
      due = dues.getValue(habit.id).state,
      isBonus = tracker.setup(habit.id)?.isBonus == true,
      health = HabitHealth.of(tracker, history, today),
      streak = streak.current,
      shields = streak.shields,
      isMissed = value == Checkmark.NO,
      lostMinutes = misses.lost(habit.id, today),
    )
  }
  val groups = habits.zip(tiles)
    .groupBy { (habit, _) -> habit.category.trim().ifEmpty { null }?.let { Group.Tag(it) } ?: Group.Color(habit.color) }
    .map { (group, members) -> HabitGroup(tag = (group as? Group.Tag)?.name, tiles = members.map { it.second }) }
  val done = tiles.filter { it.isDone }
  // The day's musts: the habits due today and the ones done anyway, without the bonus ones.
  val musts = tiles.filter { !it.isBonus && !it.isResting }
  return TodayHabits(
    groups = groups,
    doneCount = musts.count { it.isDone },
    totalCount = musts.size,
    earnedMinutes = done.sumOf { it.rewardMinutes },
    strength = if (tiles.isEmpty()) 0f else tiles.map { it.score }.average().toFloat(),
    bonusDone = done.count { it.isBonus },
    needsYou = needsYou(tiles, dues, tracker),
    brain = BrainGame(tracker, firstDayOfWeek).brain(today),
    lostMinutes = misses.lostOn(today),
    isDoubleBank = isDoubleBank,
    missedYesterday = misses.chargedOn(today - 1).mapNotNull { missed ->
      tiles.firstOrNull { it.id == missed.habitId }?.copy(isDone = false, isMissed = true, lostMinutes = missed.cost)
    },
    ramadan = RamadanState.of(tracker, today),
    away = tracker.awayOn(today)?.let { AwayState(it, today) },
    comeback = Comeback.of(tracker, today, firstDayOfWeek),
  )
}

// The habits still due today that need a push, bonuses too: falling behind, then slipping, then the
// ones whose week or month needs every day left, musts before bonuses at each step. At most a row
// of them; none missed, too late for a push.
private fun needsYou(tiles: List<HabitTile>, dues: Map<String, Due>, tracker: Tracker): List<HabitTile> =
  tiles.filter { it.due == DueState.DUE && !it.isMissed }
    .mapNotNull { tile ->
      val periodic = tracker.schedule(tile.id)?.kind !in DAY_BY_DAY
      when {
        tile.health == HabitHealth.BEHIND -> 0
        tile.health == HabitHealth.SLIPPING -> 1
        periodic && dues[tile.id]?.isUrgent == true -> 2
        else -> null
      }?.let { rank -> rank to tile }
    }
    .sortedWith(compareBy({ it.first }, { it.second.isBonus }))
    .map { it.second }
    .take(NEEDS_YOU_MAX)

private const val NEEDS_YOU_MAX = 5

// Schedules due day by day, for which every day due is urgent anyway.
private val DAY_BY_DAY = setOf(HabitSchedule.Kind.DAILY, HabitSchedule.Kind.WEEKDAYS)

// What puts habits in the same row: a tag, or, without one, the same Loop color.
private sealed interface Group {
  data class Tag(val name: String) : Group

  data class Color(val hex: String) : Group
}
