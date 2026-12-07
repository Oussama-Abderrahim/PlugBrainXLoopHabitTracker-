package app.plugbrain.android.blocking

/**
 * The time bank: minutes earned by finishing habits, to spend on apps at the gate. What's banked
 * goes when the day starts over, so habits done in the morning pay for the evening, not for
 * tomorrow. What's owed doesn't: a must missed or a reward spent then taken back stays owed until
 * the next rewards pay it back.
 */
data class TimeBank(val day: Long, val minutes: Int) {
  /** The minutes there to spend on [today], or below zero when the bank owes them. */
  fun balance(today: Long): Int = if (day == today) minutes else minOf(minutes, 0)

  /** The bank once [earned] minutes are added, or taken, below zero, for a must missed. */
  fun deposit(today: Long, earned: Int): TimeBank = TimeBank(today, balance(today) + earned)

  /** The bank once [spent] minutes are taken out; null when it doesn't have that many. */
  fun withdraw(today: Long, spent: Int): TimeBank? =
    balance(today).takeIf { spent in 1..it }?.let { TimeBank(today, it - spent) }

  /**
   * The bank once a habit unticked gives back all its [minutes]. If they were spent already, the bank
   * goes below zero: the next rewards pay them back before any can be spent.
   */
  fun takeBack(today: Long, minutes: Int): TimeBank = TimeBank(today, balance(today) - minutes)
}
