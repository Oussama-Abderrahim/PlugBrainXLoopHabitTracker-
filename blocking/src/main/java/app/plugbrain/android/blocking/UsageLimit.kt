package app.plugbrain.android.blocking

/** How much of each distracting app's allowance for today is left. */
class UsageLimit(private val usageSource: UsageSource) {
  /** Minutes [packageName] was used today, up to [now]. */
  fun usedMinutesToday(packageName: String, state: BlockingState, now: Long): Long =
    usageSource.minutesUsed(packages = setOf(packageName), from = state.dayStart, to = now)

  /**
   * Minutes of [packageName] use left at [now]: its daily limit, plus what habits unlocked today,
   * minus today's use. Zero or less means the gate. An app without a limit never runs out.
   */
  fun minutesLeft(packageName: String, state: BlockingState, now: Long): Long {
    val limit = state.limits[packageName] ?: return Long.MAX_VALUE
    return LimitRules.minutesLeft(limit, state.unlocks[packageName], state.today, usedMinutesToday(packageName, state, now))
  }
}
