package app.plugbrain.android.habits.stats

import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * The week in review, on Thursday evening: the seven [days] up to that Thursday, from Friday, with
 * the [week]'s report and the one [before] it, up to [TOP_WINS] [wins], the [fights] settled in it,
 * and one must to [rescue], with a change to suggest.
 */
data class WeeklyReview(
  val days: LongRange,
  val week: BrainReport,
  val before: BrainReport?,
  val wins: List<Win>,
  val fights: List<FightResult>,
  val rescue: Rescue?,
) {
  val thursday: Long get() = days.last

  companion object {
    /** The day and time the review comes. */
    val DAY: DayOfWeek = DayOfWeek.THURSDAY
    val TIME: LocalTime = LocalTime.of(20, 0)

    const val TOP_WINS = 3

    // A streak worth telling, in days.
    const val STREAK_WIN = 7

    // Points of musts kept, out of 100, that make a week better than the one before.
    const val BETTER_BY = 5

    // A must missed this often in the week needs rescuing.
    const val RESCUE_MISSES = 2

    // A counter this long or longer can be made shorter.
    const val MIN_COUNT_TO_LOWER = 4

    // How many days a week a daily must is made: a day off, and one to spare.
    const val FEWER_DAYS = 5

    /** The Thursday of the review due by [today] at [time]: today's from [TIME] on, else the last one. */
    fun latest(today: Long, time: LocalTime): Long {
      val date = LocalDate.ofEpochDay(today)
      val thursday = date.with(TemporalAdjusters.previousOrSame(DAY)).toEpochDay()
      return if (thursday == today && time < TIME) thursday - DAYS else thursday
    }

    /** The review of the week up to [thursday], on [today]; null before that week has a day. */
    @Suppress("LongParameterList") // What a review reads: the habits, the days, the journal, the fights.
    fun of(
      tracker: Tracker,
      thursday: Long,
      today: Long,
      journal: List<JournalEntry> = emptyList(),
      blockedApps: Set<String> = emptySet(),
      results: List<FightResult> = emptyList(),
      firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    ): WeeklyReview? {
      val days = thursday - DAYS + 1..thursday
      val week = BrainReport.over(tracker, ReportSpan.WEEK, days, today, journal, blockedApps, firstDayOfWeek) ?: return null
      val before = BrainReport.over(tracker, ReportSpan.WEEK, days.first - DAYS..days.first - 1, today, journal, blockedApps, firstDayOfWeek)
      val fights = results.filter { it.day in days }
      return WeeklyReview(
        days = days,
        week = week,
        before = before,
        wins = winsOf(tracker, week, before, fights, firstDayOfWeek).take(TOP_WINS),
        fights = fights,
        rescue = rescueOf(tracker, week),
      )
    }

    private fun winsOf(
      tracker: Tracker,
      week: BrainReport,
      before: BrainReport?,
      fights: List<FightResult>,
      firstDayOfWeek: DayOfWeek,
    ): List<Win> = buildList {
      fights.filter { it.won }.forEach { add(Win.BossBeaten(it.bossId, it.isRaid)) }
      val now = week.mustRate?.let { (it * PERCENT).roundToInt() }
      val then = before?.mustRate?.let { (it * PERCENT).roundToInt() }
      if (now != null && then != null && now - then >= BETTER_BY) add(Win.KeptMore(now, then))
      if (week.perfectDays > 0) add(Win.PerfectDays(week.perfectDays))
      longestStreak(tracker, week, firstDayOfWeek)?.let(::add)
      week.stronger.firstOrNull()?.let { add(Win.Stronger(it.name, (it.change * PERCENT).roundToInt())) }
      lessScreenTime(week, before)?.let(::add)
    }

    // The must with the longest streak going at the week's end, a long one.
    private fun longestStreak(tracker: Tracker, week: BrainReport, firstDayOfWeek: DayOfWeek): Win.LongStreak? =
      week.habits.filterNot { it.isBonus }
        .map { it to Streak.of(HabitHistory(tracker, it.habitId, firstDayOfWeek), week.counted.last).current }
        .filter { (_, days) -> days >= STREAK_WIN }
        .maxByOrNull { (_, days) -> days }
        ?.let { (habit, days) -> Win.LongStreak(habit.name, days) }

    // Less time in the blocked apps than the week before, when the journal covers both.
    private fun lessScreenTime(week: BrainReport, before: BrainReport?): Win.LessScreenTime? {
      val less = before?.takeIf { it.journalSince == null && week.journalSince == null }?.let { (it.blockedSeconds - week.blockedSeconds) / SECONDS_PER_MINUTE }
      return less?.takeIf { it > 0 }?.let { Win.LessScreenTime(it) }
    }

    // The must missed most, the weakest of those missed as often, missed twice at least.
    private fun rescueOf(tracker: Tracker, week: BrainReport): Rescue? =
      week.habits.filter { !it.isBonus && it.missed >= RESCUE_MISSES }
        .sortedWith(compareByDescending<HabitPeriod> { it.missed }.thenBy { it.strength })
        .firstOrNull()
        ?.let { Rescue(it.habitId, it.name, it.color, missed = it.missed, due = it.kept + it.missed, fix = fixFor(tracker, it.habitId)) }

    /**
     * A change that makes [habitId] easier to keep: an hour more for its time of day, a shorter
     * count (not a dhikr's set count, such as 33 or 100), five days a week for a daily one, or a time
     * less a week or month. Null when none fits.
     */
    fun fixFor(tracker: Tracker, habitId: String): Fix? {
      val setup = tracker.setup(habitId)
      val schedule = tracker.schedule(habitId)
      val task = setup?.task
      val longer = setup?.window?.let { window -> longer(window)?.let { Fix.LongerTime(window, it) } }
      return when {
        longer != null -> longer
        task is HabitTask.Counter && task.target >= MIN_COUNT_TO_LOWER && task.target !in SET_COUNTS -> Fix.LowerCount(task.target, lowered(task.target))
        schedule?.kind == HabitSchedule.Kind.DAILY -> Fix.FewerDays(FEWER_DAYS)
        schedule != null && schedule.kind in PERIODS && schedule.times > 1 -> Fix.FewerTimes(schedule.times, schedule.times - 1)
        else -> null
      }
    }

    // A quarter less, to the 5 below for a long count.
    private fun lowered(target: Int): Int {
      val less = target - target / QUARTER
      return (if (less >= ROUND_FROM) less / ROUND_TO * ROUND_TO else less).coerceIn(1, target - 1)
    }

    // An hour more at the end, unless that takes it round the clock.
    private fun longer(window: TimeWindow): TimeWindow? {
      val minutes = (window.end.toSecondOfDay() - window.start.toSecondOfDay()).let { if (it <= 0) it + SECONDS_PER_DAY else it } / SECONDS_PER_MINUTE
      return TimeWindow(window.start, window.end.plusHours(1)).takeIf { minutes + MINUTES_PER_HOUR < MINUTES_PER_DAY }
    }

    // The counts a dhikr is said: shortening one breaks it.
    private val SET_COUNTS = setOf(3, 7, 10, 33, 34, 99, 100, 1000)

    private val PERIODS = setOf(HabitSchedule.Kind.WEEKLY, HabitSchedule.Kind.MONTHLY)
    private const val DAYS = 7L
    private const val PERCENT = 100
    private const val SECONDS_PER_MINUTE = 60
    private const val SECONDS_PER_DAY = 24 * 60 * 60
    private const val MINUTES_PER_DAY = 24 * 60
    private const val MINUTES_PER_HOUR = 60
    private const val QUARTER = 4
    private const val ROUND_FROM = 20
    private const val ROUND_TO = 5
  }
}

/** Something that went well in the week. */
sealed interface Win {
  /** A boss beaten, or the month's raid boss. */
  data class BossBeaten(val bossId: String, val isRaid: Boolean) : Win

  /** More musts kept than the week before: [now] percent, from [before]. */
  data class KeptMore(val now: Int, val before: Int) : Win

  /** Days with every must done. */
  data class PerfectDays(val days: Int) : Win

  /** The longest streak going, of [days] in a row. */
  data class LongStreak(val name: String, val days: Int) : Win

  /** The habit that grew strongest, by [points] out of 100. */
  data class Stronger(val name: String, val points: Int) : Win

  /** Fewer [minutes] in the blocked apps than the week before. */
  data class LessScreenTime(val minutes: Long) : Win
}

/** The must to rescue: [missed] of the [due] days, or weeks, it had in the week, and a [fix] to offer. */
data class Rescue(
  val habitId: String,
  val name: String,
  val color: String,
  val missed: Int,
  val due: Int,
  val fix: Fix?,
)

/** A change that makes a habit easier to keep, offered by the review, made only once asked. */
sealed interface Fix {
  /** A counter of [from] made [to]. */
  data class LowerCount(val from: Int, val to: Int) : Fix

  /** A time of day [from] made an hour longer, [to]. */
  data class LongerTime(val from: TimeWindow, val to: TimeWindow) : Fix

  /** A daily must made [times] a week. */
  data class FewerDays(val times: Int) : Fix

  /** A must [from] times a week or month made [to]. */
  data class FewerTimes(val from: Int, val to: Int) : Fix

  /** [tracker] with [habitId] changed this way; as it was for a habit it doesn't know. */
  fun applyTo(tracker: Tracker, habitId: String): Tracker {
    val habit = tracker.habit(habitId)
    val setup = tracker.setup(habitId)
    return if (habit == null || setup == null) {
      tracker
    } else {
      when (this) {
        is LowerCount -> tracker.withHabit(habit, setup.copy(task = HabitTask.Counter(setup.task.text, to)))
        is LongerTime -> tracker.withHabit(habit, setup.copy(window = to))
        is FewerDays -> tracker.withHabit(habit.copy(frequencyNumerator = times, frequencyDenominator = HabitSchedule.WEEK), setup.copy(weekdays = emptySet()))
        is FewerTimes -> tracker.withHabit(habit.copy(frequencyNumerator = to), setup)
      }
    }
  }
}
