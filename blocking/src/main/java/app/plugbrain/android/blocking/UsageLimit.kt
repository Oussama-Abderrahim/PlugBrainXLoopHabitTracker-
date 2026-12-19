package app.plugbrain.android.blocking

/** How much of each distracting app's allowance for today is left. */
class UsageLimit(private val usageSource: UsageSource) {
  /** Minutes [packageName] was used today, up to [now], leaving out its free night's hours. */
  fun usedMinutesToday(packageName: String, state: BlockingState, now: Long): Long {
    val used = usageSource.minutesUsed(packages = setOf(packageName), from = state.dayStart, to = now)
    val free = state.freeWindows[packageName]?.let { window ->
      val from = maxOf(window.first, state.dayStart)
      val until = minOf(window.last + 1, now)
      if (until > from) usageSource.minutesUsed(setOf(packageName), from, until) else 0L
    } ?: 0L
    return (used - free).coerceAtLeast(0)
  }

  /**
   * [packageName]'s use today against its daily limit plus today's unlocks; null for an app without
   * a limit. An app closed all day has nothing allowed; one in its free night has until the night ends.
   */
  fun usage(packageName: String, state: BlockingState, now: Long): AppUsage? {
    val limit = state.limits[packageName] ?: return null
    val used = usedMinutesToday(packageName, state, now)
    val window = state.freeWindows[packageName]?.takeIf { now in it && packageName !in state.closedApps }
    val allowed = when {
      packageName in state.closedApps -> 0L
      window != null -> used + (window.last + 1 - now + MINUTE - 1) / MINUTE
      else -> LimitRules.allowedMinutes(limit, state.unlocks[packageName], state.today)
    }
    return AppUsage(usedMinutes = used, allowedMinutes = allowed)
  }

  /**
   * Minutes of [packageName] use left at [now]: its daily limit, plus what habits unlocked today,
   * minus today's use. Zero or less means the gate. An app without a limit never runs out.
   */
  fun minutesLeft(packageName: String, state: BlockingState, now: Long): Long =
    usage(packageName, state, now)?.minutesLeft ?: Long.MAX_VALUE

  private companion object {
    const val MINUTE = 60_000L
  }
}
