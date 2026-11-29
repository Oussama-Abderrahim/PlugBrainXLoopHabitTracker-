package app.plugbrain.android.blocking

/** What the app should do after a window change or a scheduled check, as decided by [BlockingEngine]. */
sealed interface Decision {
  /** Not an app the rules care about. */
  data object Ignore : Decision

  /** [packageName] used up today's allowance: show the habit gate for it now. */
  data class ShowChallenge(val packageName: String) : Decision

  /** A calculator was opened during a challenge: ask whether to go back to the challenge. */
  data object CalculatorUsed : Decision

  /**
   * A distracting app is in use within its allowance: save [at] as its last use, show [warning] if
   * there is one, and check again in [checkAgainInMinutes], at the gate or the next warning.
   */
  data class InUse(val at: Long, val checkAgainInMinutes: Long, val warning: Warning? = null) : Decision
}
