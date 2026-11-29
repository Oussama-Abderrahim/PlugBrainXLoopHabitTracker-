package app.plugbrain.android.blocking

/**
 * How long a distracting app can be used each day before the habit gate, Digital Wellbeing style,
 * and how long each habit done at the gate unlocks it for.
 *
 * @param dailyLimitMinutes free use each day; 0 asks for a habit from the first open.
 * @param unlockMinutes what the first habit past the limit unlocks; each next one that day gives half.
 */
data class AppLimit(val dailyLimitMinutes: Int, val unlockMinutes: Int) {
  init {
    require(dailyLimitMinutes >= 0) { "A daily limit can't be negative, got $dailyLimitMinutes" }
    require(unlockMinutes >= 1) { "An unlock needs at least a minute, got $unlockMinutes" }
  }
}

/**
 * The habits done at one app's gate on [day] (an epoch day): [count] of them, which raised its use
 * allowed that day to [allowedMinutes].
 */
data class Unlocks(val day: Long, val count: Int, val allowedMinutes: Long)

/** The rules of a daily limit and of the unlocks past it. */
object LimitRules {
  // Halving more than this already gives the one-minute floor for any limit a user can set.
  private const val MAX_HALVINGS = 30

  /** Minutes of use allowed on [today]: the daily limit, or more once habits unlocked the app. */
  fun allowedMinutes(limit: AppLimit, unlocks: Unlocks?, today: Long): Long =
    maxOf(limit.dailyLimitMinutes.toLong(), unlocks.of(today)?.allowedMinutes ?: 0L)

  /** Minutes left on [today] after [usedMinutes] of use; zero or less means the gate. */
  fun minutesLeft(limit: AppLimit, unlocks: Unlocks?, today: Long, usedMinutes: Long): Long =
    allowedMinutes(limit, unlocks, today) - usedMinutes

  /** What the next unlock on [today] gives: the unlock minutes, halved for each unlock already done, at least one. */
  fun nextUnlockMinutes(limit: AppLimit, unlocks: Unlocks?, today: Long): Int {
    val done = unlocks.of(today)?.count ?: 0
    return (limit.unlockMinutes shr done.coerceAtMost(MAX_HALVINGS)).coerceAtLeast(1)
  }

  /** Today's unlocks once one more habit is done, after [usedMinutes] of use: its minutes count from now. */
  fun unlock(limit: AppLimit, unlocks: Unlocks?, today: Long, usedMinutes: Long): Unlocks = Unlocks(
    day = today,
    count = (unlocks.of(today)?.count ?: 0) + 1,
    allowedMinutes = usedMinutes + nextUnlockMinutes(limit, unlocks, today),
  )

  // Unlocks from another day don't count: every day starts over at the daily limit.
  private fun Unlocks?.of(today: Long): Unlocks? = this?.takeIf { it.day == today }
}
