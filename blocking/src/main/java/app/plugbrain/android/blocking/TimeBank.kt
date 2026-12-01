package app.plugbrain.android.blocking

/**
 * The day's time bank: minutes earned by finishing habits, to spend on apps at the gate. It empties
 * at midnight, so habits done in the morning pay for the evening, not for tomorrow.
 */
data class TimeBank(val day: Long, val minutes: Int) {
  /** The minutes there to spend on [today]; none left from another day. */
  fun balance(today: Long): Int = if (day == today) minutes else 0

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
