package app.plugbrain.android.blocking

/**
 * The time bank: minutes earned by finishing habits, to spend on apps at the gate. What's banked
 * goes when the day starts over, so habits done in the morning pay for the evening, not for
 * tomorrow. What's owed doesn't: a must missed or a reward spent then taken back stays owed until
 * the next rewards pay it back. And a day that starts owing has every limit cut by as much
 * ([owedAtStart]), all day, even once it's paid back.
 *
 * [startedOwing] is what [day] started owing, 0 for none.
 */
data class TimeBank(val day: Long, val minutes: Int, val startedOwing: Int = 0) {
  /** The minutes there to spend on [today], or below zero when the bank owes them. */
  fun balance(today: Long): Int = if (day == today) minutes else minOf(minutes, 0)

  /** What [today] started owing, 0 for none: the debt carried over from the day before. */
  fun owedAtStart(today: Long): Int = if (day == today) startedOwing else maxOf(0, -minutes)

  /** The bank once [earned] minutes are added, or taken, below zero, for a must missed. */
  fun deposit(today: Long, earned: Int): TimeBank = on(today, balance(today) + earned)

  /** The bank once [spent] minutes are taken out; null when it doesn't have that many. */
  fun withdraw(today: Long, spent: Int): TimeBank? =
    balance(today).takeIf { spent in 1..it }?.let { on(today, it - spent) }

  /**
   * The bank once a habit unticked gives back all its [minutes]. If they were spent already, the bank
   * goes below zero: the next rewards pay them back before any can be spent.
   */
  fun takeBack(today: Long, minutes: Int): TimeBank = on(today, balance(today) - minutes)

  /**
   * The bank once [change] minutes move for musts missed before [today], settled as it started: they
   * move what the day started owing too, so yesterday's misses cut today's limits, and given back,
   * they stop cutting them.
   */
  fun carried(today: Long, change: Int): TimeBank =
    TimeBank(today, balance(today) + change, (owedAtStart(today) - change).coerceAtLeast(0))

  private fun on(today: Long, minutes: Int) = TimeBank(today, minutes, owedAtStart(today))
}
