package app.plugbrain.android.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getReviewSeen
import app.plugbrain.android.datastore.getReviewSent
import app.plugbrain.android.datastore.setReviewSeen
import app.plugbrain.android.datastore.setReviewSent
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.stats.Fix
import app.plugbrain.android.habits.stats.WeeklyReview
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The weekly review ([WeeklyReview]), on Thursday evening: told once in a notification, shown on
 * Today until it's opened, for two days at most, and kept in the records.
 */
@Suppress("LongParameterList") // Built once, by Koin: the review reads the habits, the journal and the fights.
class ReviewRepository(
  private val tracker: TrackerRepository,
  private val dataStore: DataStore<Preferences>,
  private val clock: Clock,
  private val journal: Journal,
  private val entries: suspend () -> List<JournalEntry>,
  private val blockedApps: Flow<Set<String>>,
  private val results: Flow<List<FightResult>>,
  private val zone: () -> ZoneId = ZoneId::systemDefault,
) {
  /** The Thursday of the review that came last: this one from 20:00, else the week before's. */
  fun latest(): Long {
    val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), zone())
    return WeeklyReview.latest(now.toLocalDate().toEpochDay(), now.toLocalTime())
  }

  /** The Thursday of the review still to open, for Today: null once it's opened, or two days old. */
  val fresh: Flow<Long?> = dataStore.getReviewSeen().map { seen -> latest().takeIf { it != seen && isFresh(it) } }

  /** The review of the week up to [thursday], kept up to date with the habits. */
  fun review(thursday: Long): Flow<WeeklyReview?> = combine(tracker.tracker, blockedApps, results) { checks, blocked, fights ->
    WeeklyReview.of(checks, thursday, clock.today(), entries(), blocked, fights, firstDayOfWeek())
  }

  /** Writes down the review of [thursday] as opened, so Today stops showing it. */
  suspend fun open(thursday: Long) {
    if (dataStore.getReviewSeen().first() != thursday) {
      dataStore.setReviewSeen(thursday)
      journal.log(JournalEvent.REVIEW_OPENED, day = thursday)
    }
  }

  /** Makes [fix] to [habitId], as the review suggested and the user asked. */
  suspend fun apply(habitId: String, fix: Fix) {
    tracker.update { fix.applyTo(it, habitId) }
    journal.log(JournalEvent.REVIEW_FIX, habit = habitId, detail = describe(fix))
  }

  /**
   * The review to tell in a notification now: the latest, while it's fresh and wasn't told or
   * opened yet, written down as told. Null when there's none.
   */
  suspend fun takeToTell(): WeeklyReview? {
    val thursday = latest()
    val told = dataStore.getReviewSent().first() == thursday || dataStore.getReviewSeen().first() == thursday
    if (told || !isFresh(thursday)) return null
    dataStore.setReviewSent(thursday)
    journal.log(JournalEvent.REVIEW_SENT, day = thursday)
    return review(thursday).first()
  }

  /** When the next review comes, in milliseconds: next Thursday at 20:00, or today's still to come. */
  fun nextAt(): Long {
    val zone = zone()
    val now = clock.now()
    val thursday = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone).toLocalDate().with(TemporalAdjusters.nextOrSame(WeeklyReview.DAY))
    val thisWeek = thursday.atTime(WeeklyReview.TIME).atZone(zone).toInstant().toEpochMilli()
    return if (thisWeek > now) thisWeek else thursday.plusWeeks(1).atTime(WeeklyReview.TIME).atZone(zone).toInstant().toEpochMilli()
  }

  private fun isFresh(thursday: Long): Boolean {
    val date = LocalDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), zone()).toLocalDate().toEpochDay()
    return date - thursday <= FRESH_DAYS
  }

  companion object {
    /** How many days after its Thursday the review stays on Today. */
    const val FRESH_DAYS = 2

    /** [fix] for the journal: "fewer_days 5", "lower_count 30>20". */
    fun describe(fix: Fix): String = when (fix) {
      is Fix.LowerCount -> "lower_count ${fix.from}>${fix.to}"
      is Fix.LongerTime -> "longer_time ${fix.from.end}>${fix.to.end}"
      is Fix.FewerDays -> "fewer_days ${fix.times}"
      is Fix.FewerTimes -> "fewer_times ${fix.from}>${fix.to}"
    }
  }
}
