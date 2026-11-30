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

  // Unlocks from another day don't count: every day starts over at the daily limit.
  private fun Unlocks?.of(today: Long): Unlocks? = this?.takeIf { it.day == today }
}
