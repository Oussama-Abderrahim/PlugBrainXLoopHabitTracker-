package app.plugbrain.android.blocking

/**
 * Decides when to show the habit gate, from window changes and each app's allowance for today. It
 * knows nothing about Android: the accessibility service feeds it package names, the saved
 * [BlockingState] and the time, then carries out the [Decision]. The gate is owed for as long as an
 * app's use today is over its allowance, so nothing about it needs saving: a restart works it out
 * again from the usage stats. The engine keeps only which app is in front, which app the last gate
 * was for, and which calculator use was last counted.
 *
 * @param calculatorPackages known calculator apps. Only these count: matching "calc" in any package
 *   name also caught calorie counters, loan calculators and unit converters (#236).
 * @param ignoredPackages windows that don't change the app in front (PlugBrain, system UI, keyboard).
 */
class BlockingEngine(
  private val usageLimit: UsageLimit,
  private val calculatorPackages: Set<String>,
  ignoredPackages: () -> Set<String>,
) {
  private val appOpenDetector = AppOpenDetector(ignoredPackages)

  /** The app the last gate was shown for. Its gate is owed until a habit unlocks it again. */
  var challengedApp: String? = null
    private set

  private val warningTracker = WarningTracker()

  // The challenge visit (its challengeOnScreenAt) and the time of the last counted calculator use.
  private var countedCalculatorVisit: Long? = null
  private var countedCalculatorUseAt: Long? = null

  fun onWindowChanged(packageName: String, state: BlockingState, now: Long): Decision {
    appOpenDetector.isAppOpening(packageName, state.distractiveApps)
    return when {
      packageName in state.limits -> usageDecision(packageName, state, now)
      packageName in calculatorPackages && isChallengeOnScreen(state, now) && isNewCalculatorUse(state, now) -> {
        countedCalculatorVisit = state.challengeOnScreenAt
        countedCalculatorUseAt = now
        Decision.CalculatorUsed
      }
      else -> Decision.Ignore
    }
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

  /**
   * One trip from the challenge to a calculator is one use, however many windows the calculator
   * opens, and coming back to it from PlugBrain's own dialog doesn't count again. A trip is told
   * apart by when the challenge left the screen; a calculator floating over the challenge, which
   * stays on screen, counts at most once per [CHALLENGE_SWITCH_GRACE_MILLIS].
   */
  private fun isNewCalculatorUse(state: BlockingState, now: Long): Boolean {
    val lastUseAt = countedCalculatorUseAt
    return state.challengeOnScreenAt != countedCalculatorVisit &&
      (lastUseAt == null || now - lastUseAt > CHALLENGE_SWITCH_GRACE_MILLIS)
  }

  /**
   * A calculator only helps while a challenge is on screen. Nudging it any other time got in the
   * way of everyday use, such as adding up prices while shopping hours after a block (#236).
   * Switching from the challenge to a calculator goes through recents or Home first, so a challenge
   * that left the screen moments ago still counts.
   */
  private fun isChallengeOnScreen(state: BlockingState, now: Long): Boolean {
    val onScreenAt = state.challengeOnScreenAt ?: return false
    return now - onScreenAt <= CHALLENGE_SWITCH_GRACE_MILLIS && isChallengeDue(state, now)
  }

  companion object {
    /** How long after the challenge leaves the screen a calculator opening still counts as a use. */
    const val CHALLENGE_SWITCH_GRACE_MILLIS = 5_000L
  }
}
