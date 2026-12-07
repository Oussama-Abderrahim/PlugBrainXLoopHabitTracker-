package app.plugbrain.android.stats

import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * What's done once a day, the first time the app runs on a new day: the days that ended go into
 * the journal, then the backup is written. The blocking service calls it as windows change, so it
 * runs soon after the day starts without an alarm.
 */
class DailyStats(
  private val dayClose: DayClose,
  private val backup: BackupFolder,
  private val clock: Clock,
) {
  @Volatile
  private var lastRunDay: Long? = null

  private val scope = CoroutineScope(
    SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error -> Timber.e(error, "Daily stats failed") },
  )

  /** Runs the day's work, once a day; later calls the same day return at once. */
  fun runIfNewDay() {
    val today = clock.today()
    if (lastRunDay == today) return
    lastRunDay = today
    scope.launch {
      dayClose.closeEndedDays()
      backup.backUpIfDue()
    }
  }
}
