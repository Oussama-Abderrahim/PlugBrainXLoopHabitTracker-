package app.plugbrain.android.blocking

/** How much of each distracting app's allowance for today is left. */
class UsageLimit(private val usageSource: UsageSource) {
  /** Minutes [packageName] was used today, up to [now]. */
  fun usedMinutesToday(packageName: String, state: BlockingState, now: Long): Long =
    usageSource.minutesUsed(packages = setOf(packageName), from = state.dayStart, to = now)

  /** [packageName]'s use today against its daily limit plus today's unlocks; null for an app without a limit. */
  fun usage(packageName: String, state: BlockingState, now: Long): AppUsage? {
    val limit = state.limits[packageName] ?: return null
    return AppUsage(
      usedMinutes = usedMinutesToday(packageName, state, now),
      allowedMinutes = LimitRules.allowedMinutes(limit, state.unlocks[packageName], state.today),
    )
  }

  /**
   * Minutes of [packageName] use left at [now]: its daily limit, plus what habits unlocked today,
   * minus today's use. Zero or less means the gate. An app without a limit never runs out.
   */
  fun minutesLeft(packageName: String, state: BlockingState, now: Long): Long =
    usage(packageName, state, now)?.minutesLeft ?: Long.MAX_VALUE
}
