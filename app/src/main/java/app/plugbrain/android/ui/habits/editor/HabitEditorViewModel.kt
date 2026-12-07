package app.plugbrain.android.ui.habits.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.journal.JournalSource
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.TrackerTables
import app.plugbrain.android.habits.tracker.withHabit
import app.plugbrain.android.habits.tracker.withoutHabit
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.stats.Journal
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Adds a habit to the tracker, or edits or deletes one, from [HabitEditorScreen]. */
class HabitEditorViewModel(
  private val tracker: TrackerRepository,
  private val newId: () -> String = { LoopHabit.APP_ID_PREFIX + UUID.randomUUID() },
  private val journal: Journal = Journal.None,
) : ViewModel() {
  private val _form = MutableStateFlow<HabitForm?>(null)

  /** The fields, or null while they load. */
  val form: StateFlow<HabitForm?> = _form

  private val _tags = MutableStateFlow<List<String>>(emptyList())

  /** The tags other habits have, to pick from. */
  val tags: StateFlow<List<String>> = _tags

  /** Opens [habitId] for editing, or a new habit when it's null or gone. Only once, so a rotation keeps the edits. */
  fun load(habitId: String?) {
    if (_form.value != null) return
    viewModelScope.launch {
      val checks = tracker.current()
      val habit = habitId?.let(checks::habit)
      val setup = habit?.let { checks.setup(it.id) }
      _tags.value = checks.activeHabits.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct()
      _form.value = if (habit != null && setup != null) HabitForm.of(habit, setup) else HabitForm()
    }
  }

  fun edit(form: HabitForm) {
    _form.value = form
  }

  /** Saves the habit and calls [onSaved], or shows what's missing. A habit keeps its id, so its check marks stay. */
  fun save(onSaved: () -> Unit) {
    val form = _form.value ?: return
    if (!form.isValid) {
      _form.value = form.copy(showErrors = true)
      return
    }
    viewModelScope.launch {
      var saved: LoopHabit? = null
      tracker.update { checks ->
        val name = form.name.trim()
        val tag = form.tag.trim()
        val schedule = form.schedule()
        val habit = (form.id?.let(checks::habit) ?: LoopHabit(name = name, type = LoopHabit.Type.YES_NO, id = newId()))
          .copy(name = name, color = form.color, category = tag, frequencyNumerator = schedule.times, frequencyDenominator = schedule.perDays)
        saved = habit
        checks.withHabit(habit, form.setup())
      }
      saved?.let { habit ->
        val event = if (form.id == null) JournalEvent.HABIT_CREATED else JournalEvent.HABIT_EDITED
        journal.log(event, habit = habit.id, source = JournalSource.EDITOR, detail = "${habit.name}: ${TrackerTables.describe(form.setup(), habit.category, habit.frequency)}")
      }
      onSaved()
    }
  }

  /** Deletes the habit with all its check marks, then calls [onDeleted]. */
  fun delete(onDeleted: () -> Unit) {
    val id = _form.value?.id ?: return
    viewModelScope.launch {
      tracker.update { it.withoutHabit(id) }
      journal.log(JournalEvent.HABIT_DELETED, habit = id, source = JournalSource.EDITOR)
      onDeleted()
    }
  }
}
