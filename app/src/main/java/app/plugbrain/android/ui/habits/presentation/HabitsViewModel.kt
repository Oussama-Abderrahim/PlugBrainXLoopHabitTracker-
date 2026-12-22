package app.plugbrain.android.ui.habits.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.plugbrain.android.habits.HabitSchedule
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.TimeWindow
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.journal.JournalSource
import app.plugbrain.android.habits.misses.MissLedger
import app.plugbrain.android.habits.season.Ramadan
import app.plugbrain.android.habits.season.RamadanPack
import app.plugbrain.android.habits.tracker.LoopCsvExport
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.mergedWith
import app.plugbrain.android.repository.BossStatus
import app.plugbrain.android.repository.HabitTicks
import app.plugbrain.android.repository.ShopRepository
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.stats.Journal
import app.plugbrain.android.ui.today.presentation.TodayHabits
import app.plugbrain.android.ui.today.presentation.todayHabits
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.firstDayOfWeek
import app.plugbrain.android.util.today
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Days shown for each habit, today last, as in Loop's list on a phone. */
const val VISIBLE_DAYS = 4

private const val WON_BUFFER = 8

/** The Habits tab: the last [VISIBLE_DAYS] of each habit, and the import of Loop's export. */
data class HabitsState(
  val days: List<Long>,
  val rows: List<HabitRow>,
)

/**
 * One habit in the list: its Loop color, its score from 0 to 1, and its check mark on each of the
 * days. Then how it's done: [counterTarget] taps on the counter, or null when it's ticked once done;
 * what it earns; its time of day, a reminder when to do it; when it's due; and whether it's a bonus
 * rather than a must.
 */
data class HabitRow(
  val id: String,
  val name: String,
  val color: String,
  val score: Float,
  val isNumerical: Boolean,
  val values: List<Int?>,
  val counterTarget: Int? = null,
  val rewardMinutes: Int = 0,
  val window: TimeWindow? = null,
  val schedule: HabitSchedule = HabitSchedule.EVERY_DAY,
  val isBonus: Boolean = false,
)

internal fun habitsState(tracker: Tracker, today: Long): HabitsState {
  val days = (VISIBLE_DAYS - 1 downTo 0).map { today - it }
  val setups = tracker.toHabits().associateBy { it.id }
  val rows = tracker.activeHabits.map { habit ->
    val setup = setups[habit.id]
    HabitRow(
      id = habit.id,
      name = habit.name,
      color = habit.color,
      score = tracker.score(habit.id, today).toFloat(),
      isNumerical = habit.isNumerical,
      values = days.map { tracker.value(habit.id, it) },
      counterTarget = (setup?.task as? HabitTask.Counter)?.target,
      rewardMinutes = setup?.rewardMinutes ?: 0,
      window = setup?.window,
      schedule = tracker.schedule(habit.id) ?: HabitSchedule.EVERY_DAY,
      isBonus = tracker.setup(habit.id)?.isBonus == true,
    )
  }
  return HabitsState(days, rows)
}

class HabitsViewModel(
  private val ticks: HabitTicks,
  private val repository: TrackerRepository,
  private val clock: Clock,
  private val io: CoroutineDispatcher = Dispatchers.IO,
  private val journal: Journal = Journal.None,
  private val compute: CoroutineDispatcher = Dispatchers.Default,
  misses: Flow<MissLedger> = flowOf(MissLedger()),
  bossStatus: Flow<BossStatus?> = flowOf(null),
  private val settleMisses: suspend () -> Unit = {},
  doubleBank: Flow<Boolean> = flowOf(false),
  private val shop: ShopRepository? = null,
) : ViewModel() {
  val state: StateFlow<HabitsState?> = repository.tracker
    .map { habitsState(it, clock.today()) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Where the boss game stands, for the Today screen. */
  val boss: StateFlow<BossStatus?> = bossStatus.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** Today's habits in rows by tag, with the day's stats and what the misses cost, for the Today screen. */
  val today: StateFlow<TodayHabits?> = combine(repository.tracker, misses, doubleBank) { tracker, missed, isDouble ->
    todayHabits(tracker, clock.today(), firstDayOfWeek(), missed, isDouble)
  }
    // Streaks, health and XP go through the whole history.
    .flowOn(compute)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val _won = MutableSharedFlow<GameEvent>(extraBufferCapacity = WON_BUFFER)

  /** What a tick just won (a full row, a perfect day, a new level), to celebrate once. */
  val won: SharedFlow<GameEvent> = _won

  /** A tap on one day of a habit, as in Loop: unknown, then done, then not done. A gate habit done today earns its reward. */
  fun toggle(habitId: String, day: Long) {
    viewModelScope.launch { ticks.toggle(habitId, day, JournalSource.HABITS).forEach { _won.emit(it) } }
  }

  private val _saved = MutableSharedFlow<Pair<Pass, Boolean>>(extraBufferCapacity = WON_BUFFER)

  /** Each pass bought from the quick shop to save a miss, and whether it was bought, to tell once. */
  val saved: SharedFlow<Pair<Pass, Boolean>> = _saved

  /** Saves [habitId]'s miss today, or yesterday's, with [pass], a skip or a shield, from the quick shop. */
  fun save(habitId: String, pass: Pass, isYesterday: Boolean = false) {
    val shop = shop ?: return
    viewModelScope.launch {
      val bought = when (pass) {
        Pass.SKIP -> shop.buySkip(habitId, clock.today() - if (isYesterday) 1 else 0)
        Pass.SHIELD -> shop.buyShield(habitId)
        Pass.FREE_NIGHT, Pass.DOUBLE_BANK -> false
      }
      _saved.emit(pass to bought)
    }
  }

  /** Adds Ramadan's habits the tracker doesn't have yet, from Today's Ramadan card. */
  fun addRamadanPack() {
    viewModelScope.launch {
      var added = 0
      repository.update { checks -> RamadanPack.addedTo(checks).also { added = it.habits.size - checks.habits.size } }
      journal.log(JournalEvent.RAMADAN_PACK, value = added.toLong(), source = JournalSource.TODAY)
    }
  }

  /** Moves Ramadan's start by [shift] days from the Umm al-Qura calendar's, for a month started on a local sighting. */
  fun shiftRamadan(shift: Int) {
    viewModelScope.launch {
      repository.update { it.copy(ramadanShift = shift.coerceIn(-Ramadan.MAX_SHIFT, Ramadan.MAX_SHIFT)) }
      journal.log(JournalEvent.RAMADAN_SHIFT, value = shift.toLong(), source = JournalSource.TODAY)
    }
  }

  /** A tap on a habit's tile on the Today screen: done today, or not done once it was. */
  fun flipToday(habitId: String) {
    viewModelScope.launch { ticks.flip(habitId, clock.today(), JournalSource.TODAY).forEach { _won.emit(it) } }
  }

  /** Settles the musts whose time of day ended, for a Today screen coming back into view. */
  fun settleMisses() {
    viewModelScope.launch { settleMisses.invoke() }
  }

  /**
   * Brings in the zip of Loop's "Export as CSV" from [open], then calls [onResult] with how many
   * habits it has, or null when the file isn't Loop's export. Habits made or set up here stay; see
   * [Tracker.mergedWith].
   */
  fun import(open: () -> InputStream, onResult: (Int?) -> Unit) {
    viewModelScope.launch {
      val imported = try {
        withContext(io) { open().use(LoopCsvExport::read) }
      } catch (e: IOException) {
        Timber.w(e, "Couldn't read the file")
        null
      } catch (e: IllegalArgumentException) {
        Timber.w(e, "Not a Loop export")
        null
      }
      imported?.let { loop ->
        repository.update { it.mergedWith(loop) }
        journal.log(JournalEvent.HABITS_IMPORTED, value = loop.activeHabits.size.toLong(), source = JournalSource.HABITS)
      }
      onResult(imported?.activeHabits?.size)
    }
  }
}
