package app.plugbrain.android.habits.journal

/**
 * What the day journal writes down, each with the meaning of its value. The journal keeps the
 * [code]; [meaning] goes into the README of an export, so the file explains itself.
 */
enum class JournalEvent(val code: String, val meaning: String) {
  JOURNAL_STARTED("journal_started", "The journal began. Nothing before this line was written down."),

  // Habits
  TICK("tick", "A habit marked done on [day]. value: minutes it added to the time bank, 0 for another day. source: where."),
  UNTICK("untick", "A habit's done mark taken off. value: minutes taken back from the time bank."),
  MARK("mark", "Another change to a habit's day in the Habits tab. detail: cleared (not_done or skipped in older journals)."),
  HABIT_MISSED(
    "habit_missed",
    "A must with a time of day not done when it ended, on [day]. value: minutes it took from the time bank. " +
      "detail: empty, or later for a day done in time or skipped then not.",
  ),
  MISS_EXCUSED("miss_excused", "A miss's minutes given back to the time bank. value: minutes. detail: in_time (done in time, ticked late) or skipped."),
  HABIT_CREATED("habit_created", "A habit made in the app. detail: how it's set up."),
  HABIT_EDITED("habit_edited", "A habit changed. detail: how it's set up now."),
  HABIT_DELETED("habit_deleted", "A habit deleted, with its history."),
  RAMADAN_PACK("ramadan_pack", "Ramadan's habits added from Today. value: how many were new."),
  RAMADAN_SHIFT("ramadan_shift", "Ramadan's start moved from the Umm al-Qura calendar's. value: days, below zero for earlier."),
  HABITS_IMPORTED("habits_imported", "A Loop export brought in. value: habits in it."),

  // The game, as a tick won it
  FULL_ROW("full_row", "Every must of a row done on [day]. value: XP. detail: the row's tag, empty for a row of one color."),
  PERFECT_DAY("perfect_day", "Every must due on [day] done. value: XP."),
  LEVEL_UP("level_up", "A boss beaten took the player up a level. value: the level."),
  LEVEL_DOWN("level_down", "Three fights lost in a row took the player down a level. value: the level."),

  // Boss fights
  FIGHT_STARTED("fight_started", "A boss picked in the draft. value: its health. detail: boss, difficulty, days, weak tag. app: the app wagered, if one was."),
  FIGHT_WON("fight_won", "A boss beaten. value: the coins it brought. detail: the boss."),
  FIGHT_LOST("fight_lost", "A boss escaped. value: the coins the fight brought, below zero for a debt. detail: the boss."),

  RAID_STARTED("raid_started", "The month's raid began. value: its health. detail: the boss."),
  RAID_WON("raid_won", "The month's raid boss beaten. value: the coins it brought. detail: the boss."),
  RAID_LOST("raid_lost", "The month ended with the raid boss standing. detail: the boss."),

  // The shop
  BOUGHT("bought", "Something bought in the shop. value: its price in coins. detail: the pass, or the treat's name. habit or app: what a pass is for."),
  MENU_CHANGED("menu_changed", "The shop's treats were changed. value: how many there are now."),

  // Reminders
  REMINDER_SENT(
    "reminder_sent",
    "A reminder shown. detail: check_in, window_ending, slipping, behind or missed. habit: its habit, empty for the check-in. " +
      "value: the habits left today for the check-in, the minutes left for window_ending, the minutes lost for missed.",
  ),
  AWAY_SET("away_set", "Days set away, ahead or after the fact. value: how many. detail: first..last epoch days."),
  AWAY_REMOVED("away_removed", "A stretch of days away taken off. value: how many. detail: first..last epoch days."),
  AWAY_BACK("away_back", "Back early: the stretch away ends the day before."),
  BACK_ON_PACE("back_on_pace", "Three days at the pace kept before days away: the comeback made."),
  REVIEW_SENT("review_sent", "The Thursday review told in a notification. day: its Thursday."),
  REVIEW_OPENED("review_opened", "The Thursday review opened. day: its Thursday."),
  REVIEW_FIX("review_fix", "A habit changed from the review's suggestion. detail: the change, such as lower_count 30>20."),
  REMINDER_HELD("reminder_held", "A reminder due but not shown. detail: its kind, then cap (the most a day reached) or quiet (quiet hours)."),
  REMINDER_OPENED("reminder_opened", "A reminder tapped, which opened the app. detail: its kind."),
  REMINDER_MUTED("reminder_muted", "A habit's reminders muted from a reminder. value: days."),
  REMINDER_UNMUTED("reminder_unmuted", "A habit's reminders unmuted in the Reminders sheet, in older journals: mutes now end on their own."),

  // The blocking service
  SERVICE_STARTED("service_started", "The blocking service started: turned on, or brought back by Android after it stopped."),
  BLOCKING_STOPPED("blocking_stopped", "A notice that blocking stopped, so no gate could open. detail: off (turned off) or not_running."),

  // The gate
  GATE_SHOWN("gate_shown", "The gate opened over a blocked app. detail: no_habit when no habit was left to ask."),
  EARN_OPENED("earn_opened", "The gate's screen opened from the app, to earn time ahead."),
  GATE_HABIT("gate_habit", "A habit the gate asked for. detail: first, or switched for Another habit."),
  COUNTER_DONE("counter_done", "A counter finished at the gate. value: seconds from its first count on that screen."),
  GATE_UNLOCKED("gate_unlocked", "A blocked app unlocked. value: minutes. detail: habit or bank."),
  GATE_LEFT("gate_left", "Leave App tapped at the gate: walked away."),
  USAGE_WARNING("usage_warning", "A heads-up about an app's time. value: minutes. detail: left, or used today."),

  // The time bank
  BANK_DEPOSIT("bank_deposit", "Minutes added to the time bank. value: minutes."),
  BANK_TAKE_BACK("bank_take_back", "Minutes taken back from the time bank, for an untick. value: minutes."),
  BANK_SPENT("bank_spent", "Minutes moved from the time bank to an app. value: minutes."),
  OVERUSE_CHARGED(
    "overuse_charged",
    "An app's use past its allowance that the gate didn't stop, taken from the time bank once seen, below zero if short. value: minutes.",
  ),

  // A day's numbers, written once the day is over
  APP_TIME("app_time", "An app's time in the foreground that day. value: seconds."),
  APP_OPENS("app_opens", "How many times an app came to the foreground that day. value: count."),
  SCREEN_TIME("screen_time", "The screen's time on that day. value: seconds."),
  SCREEN_ONS("screen_ons", "How many times the screen turned on that day. value: count."),
  UNLOCKS("unlocks", "How many times the phone was unlocked that day. value: count."),
  BANK_END("bank_end", "The time bank when the day ended. value: minutes, below zero when owed."),

  // Settings
  LIMIT_SET("limit_set", "An app's daily limit changed, from tomorrow. value: minutes."),
  APP_BLOCKED("app_blocked", "An app added to the blocked apps."),
  APP_UNBLOCKED("app_unblocked", "An app taken off the blocked apps."),
  DAY_START_SET("day_start_set", "The time the day starts changed, from tomorrow. detail: the time."),
  REMINDERS_SET("reminders_set", "The reminders changed. detail: how they're set."),
  ;

  companion object {
    fun of(code: String): JournalEvent? = entries.firstOrNull { it.code == code }
  }
}

/** Where something was done, for the journal's source column. */
object JournalSource {
  const val TODAY = "today"
  const val HABITS = "habits"
  const val WIDGET = "widget"
  const val GATE = "gate"
  const val EARN = "earn"
  const val EDITOR = "editor"
  const val NOTIFICATION = "notification"
}
