package app.plugbrain.android.blocking

/**
 * Decides when to show the habit gate, from window changes and each app's allowance for today. It
 * knows nothing about Android: the accessibility service feeds it package names, the saved
 * [BlockingState] and the time, then carries out the [Decision]. The gate is owed for as long as an
 * app's use today is over its allowance, so nothing about it needs saving: a restart works it out
 * again from the usage stats. The engine keeps only which app is in front and which app the last
 * gate was for.
 *
 * @param ignoredPackages windows that don't change the app in front (PlugBrain, system UI, keyboard).
 */
class BlockingEngine(
  private val usageLimit: UsageLimit,
  ignoredPackages: () -> Set<String>,
) {
  private val appOpenDetector = AppOpenDetector(ignoredPackages)

  /** The app the last gate was shown for. Its gate is owed until a habit unlocks it again. */
  var challengedApp: String? = null
    private set

  private val warningTracker = WarningTracker()

  fun onWindowChanged(packageName: String, state: BlockingState, now: Long): Decision {
    appOpenDetector.isAppOpening(packageName, state.distractiveApps)
    return if (packageName in state.limits) usageDecision(packageName, state, now) else Decision.Ignore
  }

  /**
   * Whether the app in front has a limit. Away from those apps no check is needed until one comes
   * back, so the service drops its timer rather than wake the phone for nothing.
   */
  fun isLimitedInFront(state: BlockingState): Boolean = appOpenDetector.foregroundPackage?.let { it in state.limits } ?: false

  /** When a scheduled check comes due: the decision for the app in front, if it's a distracting one. */
  fun checkUsage(state: BlockingState, now: Long): Decision {
    val foreground = appOpenDetector.foregroundPackage
    return if (foreground != null && foreground in state.limits) usageDecision(foreground, state, now) else Decision.Ignore
  }

  /**
   * An app that is still starting up can bring itself back over a gate that just opened. When the
   * gate turns out to be gone, show it again only if a distracting app over its allowance is in front.
   */
  fun shouldShowChallengeAgain(state: BlockingState, now: Long): Boolean {
    val foreground = appOpenDetector.foregroundPackage ?: return false
    return foreground in state.limits && usageLimit.minutesLeft(foreground, state, now) <= 0
  }

  /**
   * Whether the last gate is still owed: its app is still over its allowance. Used when the gate
   * closes without a habit done, such as when it's put in split screen.
   */
  fun isChallengeDue(state: BlockingState, now: Long): Boolean =
    challengedApp?.let { it in state.limits && usageLimit.minutesLeft(it, state, now) <= 0 } ?: false

  private fun usageDecision(packageName: String, state: BlockingState, now: Long): Decision {
    val usage = usageLimit.usage(packageName, state, now)
    return when {
      usage == null -> Decision.Ignore
      usage.minutesLeft <= 0 -> {
        challengedApp = packageName
        Decision.ShowChallenge(packageName)
      }
      else -> inUse(packageName, usage, state, now)
    }
  }

  // Within its allowance: the warning due now, and the next check at the gate or the next warning.
  private fun inUse(packageName: String, usage: AppUsage, state: BlockingState, now: Long): Decision.InUse {
    val check = warningTracker.check(packageName, state.today, usage, isFromUnlock(packageName, usage, state), state.warnings)
    return Decision.InUse(
      at = now,
      checkAgainInMinutes = minOf(usage.minutesLeft, check.nextInMinutes ?: Long.MAX_VALUE),
      warning = check.warning,
    )
  }

  // Whether today's allowance is an unlock's minutes rather than the daily limit.
  private fun isFromUnlock(packageName: String, usage: AppUsage, state: BlockingState): Boolean {
    val limit = state.limits[packageName] ?: return false
    return usage.allowedMinutes > limit.dailyLimitMinutes
  }
}
