package app.plugbrain.android.habits.journal

/**
 * One line of the day journal: a tick, a gate, minutes spent, a day's screen time. The journal only
 * grows, so stats can be worked out later from what happened, not only from where things ended up.
 *
 * @param at when it was written down, in epoch milliseconds.
 * @param day the epoch day it belongs to, with the app's day start: a tick this morning for
 *   yesterday's habit is on yesterday, and so is yesterday's screen time.
 * @param event what happened: a [JournalEvent] code. Kept as text, so a journal written by a later
 *   version still reads.
 * @param value its number, in the unit the event's meaning gives, or null.
 */
data class JournalEntry(
  val at: Long,
  val day: Long,
  val event: String,
  val habit: String = "",
  val app: String = "",
  val value: Long? = null,
  val source: String = "",
  val detail: String = "",
)
