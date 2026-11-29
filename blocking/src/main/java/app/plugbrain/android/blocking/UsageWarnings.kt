package app.plugbrain.android.blocking

/**
 * When to give a heads-up about an app's use, Digital Wellbeing style: a few minutes before its gate,
 * and at milestones of use through the day.
 *
 * @param minutesLeft minutes left before the gate that get a warning, e.g. 5 then 1.
 * @param usedEveryMinutes a warning every this many minutes of use today (20, 40, 60…); 0 for none.
 */
data class UsageWarnings(
  val minutesLeft: List<Int> = listOf(DEFAULT_FIRST_WARNING, DEFAULT_LAST_WARNING),
  val usedEveryMinutes: Int = DEFAULT_USED_EVERY_MINUTES,
) {
  companion object {
    const val DEFAULT_FIRST_WARNING = 5
    const val DEFAULT_LAST_WARNING = 1
    const val DEFAULT_USED_EVERY_MINUTES = 20
  }
}

/** A heads-up to show while [packageName] is in use. */
sealed interface Warning {
  val packageName: String

  /** [minutes] of use left before the gate. */
  data class MinutesLeft(override val packageName: String, val minutes: Long) : Warning

  /** A milestone of [minutes] of use today. */
  data class MinutesUsed(override val packageName: String, val minutes: Long) : Warning
}

/** An app's use today against what its limit and today's unlocks allow. */
data class AppUsage(val usedMinutes: Long, val allowedMinutes: Long) {
  val minutesLeft: Long get() = allowedMinutes - usedMinutes
}

/** The warning due now, if any, and the minutes until the next one can come; null when none will. */
data class WarningCheck(val warning: Warning?, val nextInMinutes: Long?)

/**
 * Remembers the warnings each app got today, so each one shows once. Minutes-left warnings start
 * over with each new allowance, since an unlock gives new minutes to count down. The user just left
 * the gate after an unlock, so nothing shows on the first check after one: the warnings it already
 * covers count as given.
 */
class WarningTracker {
  private data class Warned(
    val day: Long,
    val allowedMinutes: Long,
    // The tightest minutes-left threshold already warned for this allowance; none yet when null.
    val leftThreshold: Long?,
    // The highest milestone of use already warned today.
    val usedMilestone: Long,
  )

  private val warned = mutableMapOf<String, Warned>()

  /**
   * @param fromUnlock whether today's allowance comes from an unlock rather than the daily limit.
   */
  fun check(
    packageName: String,
    today: Long,
    usage: AppUsage,
    fromUnlock: Boolean,
    warnings: UsageWarnings,
  ): WarningCheck {
    val before = warned[packageName]?.takeIf { it.day == today }
    val isNewAllowance = before?.allowedMinutes != usage.allowedMinutes
    val warnedThreshold = if (isNewAllowance) null else before?.leftThreshold
    val left = usage.minutesLeft
    val thresholds = warnings.minutesLeft.filter { it > 0 }.map { it.toLong() }
    val notWarned = thresholds.filter { warnedThreshold == null || it < warnedThreshold }

    // The tightest threshold already reached: one warning covers the looser ones crossed with it.
    val reached = notWarned.filter { left <= it }.minOrNull()
    val silent = isNewAllowance && fromUnlock
    var warning: Warning? = reached?.takeUnless { silent }?.let { Warning.MinutesLeft(packageName, left) }

    val step = warnings.usedEveryMinutes.toLong()
    val milestone = if (step > 0) usage.usedMinutes / step * step else 0L
    val warnedMilestone = before?.usedMilestone ?: 0L
    if (milestone > warnedMilestone && warning == null && !silent) warning = Warning.MinutesUsed(packageName, milestone)

    warned[packageName] = Warned(
      day = today,
      allowedMinutes = usage.allowedMinutes,
      leftThreshold = reached ?: warnedThreshold,
      usedMilestone = maxOf(milestone, warnedMilestone),
    )

    val nextLeft = notWarned.filter { it < left }.maxOrNull()?.let { left - it }
    val nextMilestone = if (step > 0) milestone + step - usage.usedMinutes else null
    return WarningCheck(warning, listOfNotNull(nextLeft, nextMilestone).filter { it > 0 }.minOrNull())
  }
}
