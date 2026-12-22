package app.plugbrain.android.blocking

/** What the blocking rules read, copied by the app from the user's settings and saved unlocks. */
data class BlockingState(
  /** The distracting apps and their limits; empty until the saved settings are read. */
  val limits: Map<String, AppLimit> = emptyMap(),
  /** Today's unlocks by app; older days are ignored. */
  val unlocks: Map<String, Unlocks> = emptyMap(),
  /** Today as an epoch day, and when it started: today's use is counted from [dayStart]. */
  val today: Long = 0,
  val dayStart: Long = 0,
  /** When to give a heads-up before the gate and along the day's use. */
  val warnings: UsageWarnings = UsageWarnings(),
  /** Whether a boss fight is on: between fights the [limits] are all 0, and nothing is overdue. */
  val isFightOn: Boolean = true,
  /** Apps closed all day, for a wager lost: no unlock, from a habit or the bank, opens them. */
  val closedApps: Set<String> = emptySet(),
  /** Apps free for a while, for a free night: the hours, in epoch milliseconds, end excluded, don't count. */
  val freeWindows: Map<String, LongRange> = emptyMap(),
  /** What the day started owing to the time bank, which every limit is cut by today; 0 for nothing. */
  val debtCutMinutes: Int = 0,
) {
  val distractiveApps: Set<String> get() = limits.keys
}
