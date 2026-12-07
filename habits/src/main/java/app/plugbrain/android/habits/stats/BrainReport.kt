package app.plugbrain.android.habits.stats

import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Outcome
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Tracker
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** How long a Brain report looks back. */
enum class ReportSpan { WEEK, MONTH }

/** The week, from [firstDayOfWeek], or the month holding [day]. */
fun reportPeriod(span: ReportSpan, day: Long, firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY): LongRange {
  val date = LocalDate.ofEpochDay(day)
  return when (span) {
    ReportSpan.WEEK -> date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).toEpochDay().let { it..it + DAYS_IN_WEEK - 1 }
    ReportSpan.MONTH -> date.withDayOfMonth(1).toEpochDay()..date.with(TemporalAdjusters.lastDayOfMonth()).toEpochDay()
  }
}

private const val DAYS_IN_WEEK = 7

/**
 * One habit over a report's days: the days it was [done], its days (or weeks, or months) [kept] and
 * [missed], and its strength at the end and just before.
 */
data class HabitPeriod(
  val habitId: String,
  val name: String,
  val color: String,
  val isBonus: Boolean,
  val done: Int,
  val kept: Int,
  val missed: Int,
  val strength: Float,
  val strengthBefore: Float,
) {
  val change: Float get() = strength - strengthBefore
}

/**
 * A week or a month of the Brain, from the check marks and the journal:
 *
 * - The habits: [habitsDone] ticks, the musts' days (or weeks, or months) [mustsKept] of
 *   [mustsKept] + [mustsMissed], [bonusDone] bonus ticks, the mean strength at the end and before.
 * - The game: the [xp] earned, [perfectDays], [fullRows].
 * - The time bank and the gate, from the journal: minutes [earned][minutesEarned],
 *   [spent][minutesSpent] and [lost][minutesLost] to musts missed, gates [shown][gatesShown],
 *   [left][gatesLeft] and [unlocked][gatesUnlocked].
 * - Time on the phone, from the days closed in the journal: [blockedSeconds] in the blocked apps,
 *   [screenSeconds] on the screen over [screenDays] days.
 *
 * Only the days up to today count: [counted] is [days] cut at today. [journalSince] is the journal's
 * first day, when it began after [days] did, so its numbers cover less.
 */
data class BrainReport(
  val span: ReportSpan,
  val days: LongRange,
  val today: Long,
  val habitsDone: Int,
  val mustsKept: Int,
  val mustsMissed: Int,
  val bonusDone: Int,
  val strength: Float,
  val strengthBefore: Float,
  val xp: Long,
  val perfectDays: Int,
  val fullRows: Int,
  val minutesEarned: Long,
  val minutesSpent: Long,
  val gatesShown: Int,
  val gatesLeft: Int,
  val gatesUnlocked: Int,
  val blockedSeconds: Long,
  val screenSeconds: Long,
  val screenDays: Int,
  val journalSince: Long?,
  val habits: List<HabitPeriod>,
  val minutesLost: Long = 0,
) {
  val counted: LongRange get() = days.first..minOf(days.last, today)
  val isCurrent: Boolean get() = today in days
  val mustsDue: Int get() = mustsKept + mustsMissed

  /** The share of the musts kept, from 0 to 1, or null when none was due. */
  val mustRate: Float? get() = mustsDue.takeIf { it > 0 }?.let { mustsKept.toFloat() / it }

  /** Up to [TOP] habits that grew stronger, the most first. */
  val stronger: List<HabitPeriod> get() = habits.filter { it.change >= MIN_CHANGE }.sortedByDescending { it.change }.take(TOP)

  /** Up to [TOP] habits that grew weaker, the most first. */
  val weaker: List<HabitPeriod> get() = habits.filter { it.change <= -MIN_CHANGE }.sortedBy { it.change }.take(TOP)

  companion object {
    const val TOP = 3

    // A point of strength: less is noise.
    const val MIN_CHANGE = 0.01f

    /**
     * The [span] holding [day], on [today], with the [journal] and the [blockedApps] (package names)
     * for the time spent. Null before the period starts, or for a period after today's.
     */
    fun of(
      tracker: Tracker,
      span: ReportSpan,
      day: Long,
      today: Long,
      journal: List<JournalEntry> = emptyList(),
      blockedApps: Set<String> = emptySet(),
      firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): BrainReport? {
      val days = reportPeriod(span, day, firstDayOfWeek)
      if (days.first > today) return null
      val counted = days.first..minOf(days.last, today)
      val habits = tracker.activeHabits.filterNot { it.isNumerical }.map { habit ->
        periodOf(tracker, habit, HabitHistory(tracker, habit.id, firstDayOfWeek), counted, today)
      }
      val musts = habits.filterNot { it.isBonus }
      val game = BrainGame(tracker, firstDayOfWeek)
      val gameDays = counted.map(game::day)
      val entries = journal.filter { it.day in counted }
      val journalSince = journal.firstOrNull()?.day?.takeIf { it > days.first }
      return BrainReport(
        span = span,
        days = days,
        today = today,
        habitsDone = habits.sumOf { it.done },
        mustsKept = musts.sumOf { it.kept },
        mustsMissed = musts.sumOf { it.missed },
        bonusDone = habits.filter { it.isBonus }.sumOf { it.done },
        strength = habits.map { it.strength }.average().toFloatOrZero(),
        strengthBefore = habits.map { it.strengthBefore }.average().toFloatOrZero(),
        xp = gameDays.sumOf { it.xp.toLong() },
        perfectDays = gameDays.count { it.isPerfect },
        fullRows = gameDays.sumOf { it.fullRows.size },
        minutesEarned = entries.sum(JournalEvent.BANK_DEPOSIT) - entries.sum(JournalEvent.BANK_TAKE_BACK),
        minutesSpent = entries.sum(JournalEvent.BANK_SPENT),
        minutesLost = entries.sum(JournalEvent.HABIT_MISSED) - entries.sum(JournalEvent.MISS_EXCUSED),
        gatesShown = entries.count(JournalEvent.GATE_SHOWN),
        gatesLeft = entries.count(JournalEvent.GATE_LEFT),
        gatesUnlocked = entries.count(JournalEvent.GATE_UNLOCKED),
        blockedSeconds = entries.filter { it.app in blockedApps }.sum(JournalEvent.APP_TIME),
        screenSeconds = entries.sum(JournalEvent.SCREEN_TIME),
        screenDays = entries.filter { it.event == JournalEvent.SCREEN_TIME.code }.map { it.day }.distinct().size,
        journalSince = journalSince,
        habits = habits,
      )
    }

    // A period counts where it ends, a week of a weekly habit in the month it ends in; the one still
    // running counts in the report of today.
    private fun periodOf(tracker: Tracker, habit: LoopHabit, history: HabitHistory, counted: LongRange, today: Long): HabitPeriod {
      val outcomes = history.datedOutcomes(today).filter { it.days.last in counted || (today in it.days && today in counted) }
      return HabitPeriod(
        habitId = habit.id,
        name = habit.name.trim(),
        color = habit.color,
        isBonus = tracker.setup(habit.id)?.isBonus == true,
        done = counted.count(history::isDone),
        kept = outcomes.count { it.outcome == Outcome.KEPT },
        missed = outcomes.count { it.outcome == Outcome.MISSED },
        strength = tracker.score(habit.id, counted.last).toFloat(),
        strengthBefore = tracker.score(habit.id, counted.first - 1).toFloat(),
      )
    }

    private fun List<JournalEntry>.sum(event: JournalEvent): Long = filter { it.event == event.code }.sumOf { it.value ?: 0 }

    private fun List<JournalEntry>.count(event: JournalEvent): Int = count { it.event == event.code }

    private fun Double.toFloatOrZero(): Float = if (isNaN()) 0f else toFloat()
  }
}
