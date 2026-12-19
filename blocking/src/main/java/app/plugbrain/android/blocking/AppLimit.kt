package app.plugbrain.android.blocking

/**
 * How long a distracting app can be used each day before the habit gate, Digital Wellbeing style.
 * Past it, minutes from the time bank, earned by habits, unlock it again.
 *
 * @param dailyLimitMinutes free use each day; 0 asks for a habit from the first open.
 */
data class AppLimit(val dailyLimitMinutes: Int) {
  init {
    require(dailyLimitMinutes >= 0) { "A daily limit can't be negative, got $dailyLimitMinutes" }
  }
}

/**
 * The minutes given to one app on [day] (an epoch day): [count] times, which raised its use allowed
 * that day to [allowedMinutes].
 */
data class Unlocks(val day: Long, val count: Int, val allowedMinutes: Long)

/** The rules of a daily limit and of the minutes given past it. */
object LimitRules {
  /**
   * Each app's limit on [today]: its own while a boss fight is on, until the fight's last day
   * [fightEnd], with [extraMinutes] more, or fewer, from a victory buff or a boss's curse; none at
   * all between fights, so picking the next boss starts the day's free use. An app [closed] all day,
   * for a wager lost, has none either.
   */
  fun todaysLimits(
    limits: Map<String, DayLocked<AppLimit>>,
    today: Long,
    fightEnd: Long?,
    extraMinutes: Int = 0,
    closed: Set<String> = emptySet(),
  ): Map<String, AppLimit> = limits.mapValues { (app, limit) ->
    when {
      !isFightOn(today, fightEnd) || app in closed -> NO_FIGHT
      else -> AppLimit((limit.on(today).dailyLimitMinutes + extraMinutes).coerceAtLeast(0))
    }
  }

  /** Whether a fight ending on [fightEnd] is still on, [today]. */
  fun isFightOn(today: Long, fightEnd: Long?): Boolean = fightEnd != null && today <= fightEnd

  private val NO_FIGHT = AppLimit(0)

  /** Minutes of use allowed on [today]: the daily limit, or more once minutes were given to the app. */
  fun allowedMinutes(limit: AppLimit, unlocks: Unlocks?, today: Long): Long =
    maxOf(limit.dailyLimitMinutes.toLong(), unlocks.of(today)?.allowedMinutes ?: 0L)

  /** Minutes left on [today] after [usedMinutes] of use; zero or less means the gate. */
  fun minutesLeft(limit: AppLimit, unlocks: Unlocks?, today: Long, usedMinutes: Long): Long =
    allowedMinutes(limit, unlocks, today) - usedMinutes

  /**
   * Today's unlocks once [minutes] are given to the app after [usedMinutes] of use: they come on
   * top of what was still left, or count from now when nothing was.
   */
  fun allocate(limit: AppLimit, unlocks: Unlocks?, today: Long, usedMinutes: Long, minutes: Int): Unlocks = Unlocks(
    day = today,
    count = (unlocks.of(today)?.count ?: 0) + 1,
    allowedMinutes = maxOf(allowedMinutes(limit, unlocks, today), usedMinutes) + minutes,
  )

  /**
   * Minutes [usedMinutes] went past what was allowed on [today]: use the gate didn't stop, as when
   * Android held the service back. A minute past is only the gate coming up a moment late, and
   * isn't counted ([OVERDUE_GRACE_MINUTES]).
   */
  fun overdueMinutes(limit: AppLimit, unlocks: Unlocks?, today: Long, usedMinutes: Long): Long =
    (usedMinutes - allowedMinutes(limit, unlocks, today)).takeIf { it > OVERDUE_GRACE_MINUTES } ?: 0L

  /**
   * Today's unlocks once the [overdueMinutes] are paid for: the allowance goes up to [usedMinutes],
   * so the same minutes aren't charged twice. It isn't an unlock, so the count stays.
   */
  fun overduePaid(limit: AppLimit, unlocks: Unlocks?, today: Long, usedMinutes: Long): Unlocks = Unlocks(
    day = today,
    count = unlocks.of(today)?.count ?: 0,
    allowedMinutes = maxOf(allowedMinutes(limit, unlocks, today), usedMinutes),
  )

  /** Minutes past the allowance that aren't charged: the gate comes up a moment after the limit. */
  const val OVERDUE_GRACE_MINUTES = 1L

  // Unlocks from another day don't count: every day starts over at the daily limit.
  private fun Unlocks?.of(today: Long): Unlocks? = this?.takeIf { it.day == today }
}
