package app.plugbrain.android.ui.reminders

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.datastore.getReminderLog
import app.plugbrain.android.datastore.getReminderSettings
import app.plugbrain.android.datastore.model.ReminderSettings
import app.plugbrain.android.datastore.setReminderSettings
import app.plugbrain.android.datastore.updateReminderLog
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.today
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The reminders as the sheet shows them: their [settings], the [tags] there are to mute, the habits
 * [muted] from a reminder, and whether Android lets the app notify.
 */
data class RemindersState(
  val settings: ReminderSettings = ReminderSettings(),
  val tags: List<String> = emptyList(),
  val muted: List<MutedHabit> = emptyList(),
  val canNotify: Boolean = true,
)

/** A habit muted from a reminder, through the epoch day [until]. */
data class MutedHabit(
  val id: String,
  val name: String,
  val until: Long,
)

/**
 * The Reminders sheet's settings. [canNotify] asks Android whether the app may notify; [check]
 * shows the reminders due, once it may.
 */
class RemindersViewModel(
  private val dataStore: DataStore<Preferences>,
  tracker: TrackerRepository,
  private val clock: Clock,
  private val journal: Journal,
  private val canNotify: () -> Boolean,
  private val check: suspend () -> Unit,
) : ViewModel() {
  private val allowed = MutableStateFlow(canNotify())

  val state: StateFlow<RemindersState?> =
    combine(dataStore.getReminderSettings(), dataStore.getReminderLog(), tracker.tracker, allowed) { settings, log, checks, canNotify ->
      val today = clock.today()
      RemindersState(
        settings = settings,
        tags = checks.activeHabits.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct(),
        muted = log.mutedUntil.filterValues { it >= today }
          .mapNotNull { (id, until) -> checks.habit(id)?.let { MutedHabit(id, it.name.trim(), until) } }
          .sortedBy { it.until },
        canNotify = canNotify,
      )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

  /** Asks Android again whether the app may notify, back from its settings or its permission dialog. */
  fun refresh() {
    allowed.value = canNotify()
  }

  /** The permission was granted: the reminders already due come now. */
  fun allowed() {
    refresh()
    viewModelScope.launch { check() }
  }

  /** Saves [settings], and unmutes the habits [unmuted]. */
  fun save(settings: ReminderSettings, unmuted: Set<String>) {
    val before = state.value?.settings
    viewModelScope.launch {
      dataStore.setReminderSettings(settings)
      if (unmuted.isNotEmpty()) dataStore.updateReminderLog { it.copy(mutedUntil = it.mutedUntil - unmuted) }
      if (settings != before) journal.log(JournalEvent.REMINDERS_SET, detail = describe(settings))
      unmuted.forEach { journal.log(JournalEvent.REMINDER_UNMUTED, habit = it) }
    }
  }
}

/** [settings] in a line, for the journal: "on check_in=21:00 window slipping quiet=23:00-07:00 per_day=2". */
internal fun describe(settings: ReminderSettings): String =
  if (!settings.isOn) {
    "off"
  } else {
    listOfNotNull(
      "on",
      "check_in=${settings.checkIn ?: "off"}",
      "window".takeIf { settings.beforeWindowEnds },
      "slipping".takeIf { settings.whenSlipping },
      "quiet=${settings.quietFrom}-${settings.quietUntil}",
      "per_day=${settings.perDay}",
      settings.mutedTags.takeIf { it.isNotEmpty() }?.sorted()?.joinToString("|", prefix = "muted_tags="),
    ).joinToString(" ")
  }
