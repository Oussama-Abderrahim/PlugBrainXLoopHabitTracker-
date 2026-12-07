package app.plugbrain.android.challenges

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import app.plugbrain.android.challenges.factory.ChallengeFactory
import app.plugbrain.android.datastore.BLOCK_APPS_TOGGLE_KEY
import app.plugbrain.android.datastore.BLOCK_INTERVAL_KEY
import app.plugbrain.android.datastore.MINIMAL_DIFFICULTY_KEY
import app.plugbrain.android.datastore.PROGRESSIVE_DIFFICULTY_KEY
import app.plugbrain.android.datastore.getHabitProgress
import app.plugbrain.android.datastore.getProgressiveDifficulty
import app.plugbrain.android.datastore.setHabitProgress
import app.plugbrain.android.datastore.setLastChallengeTime
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitChallenge
import app.plugbrain.android.habits.HabitPicker
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.repository.HabitChallengeRepository
import app.plugbrain.android.repository.HabitRepository
import app.plugbrain.android.repository.MathChallengeRepository
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.challenges.presentation.ArithChallengeViewModel
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.random.Random

private const val NOW = 1_000 * 60_000L
private const val MATH_MAX_DIFFICULTY = 5
private const val VIDEO = "com.example.video"

/** Habits on the challenge screen: the current level's habit, counted one step at a time and saved. */
class HabitChallengeViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var viewModel: ArithChallengeViewModel
    private val bank = FakeTimeBank()
    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private var habits: List<Habit> = emptyList()
    private val today = epochDay(NOW)

    @Before
    fun setup() {
        dataStore = rule.dataStore
        val clock = Clock { NOW }
        val math =
            MathChallengeRepository(
                dataStore,
                ChallengeFactory((0..MATH_MAX_DIFFICULTY).map { level -> { MathLevelChallenge(level) } }),
            )
        val repository =
            HabitChallengeRepository(
                dataStore = dataStore,
                habitRepository = HabitRepository { habits },
                math = math,
                clock = clock,
                picker = HabitPicker(Random(seed = 1)),
                tracker = tracker,
            )
        viewModel = rule.cleared(ArithChallengeViewModel(dataStore, repository, clock, bank))
        runBlocking<Unit> {
            dataStore.edit {
                it[BLOCK_INTERVAL_KEY] = 5
                it[MINIMAL_DIFFICULTY_KEY] = 0
                it[BLOCK_APPS_TOGGLE_KEY] = true
            }
            // A challenge was just solved, so no difficulty decay gets in the way.
            dataStore.setLastChallengeTime(NOW)
        }
    }

    @Test
    fun theHabitOfTheCurrentLevelResumesTodaysProgress() {
        runBlocking {
            habits = listOf(counter("light", level = 0), counter("tasbih", level = 1))
            setDifficulty(1)
            dataStore.setHabitProgress("tasbih", today, 4)

            val challenge = showChallenge()

            assertEquals("tasbih", (challenge as HabitChallenge).habit.id)
            assertEquals(4, viewModel.habitProgress.value?.count)
        }
    }

    @Test
    fun eachStepIsCountedAndSaved() {
        runBlocking {
            habits = listOf(counter("tasbih", level = 0))
            showChallenge()

            viewModel.stepHabit()
            viewModel.stepHabit()

            assertEquals(2, viewModel.habitProgress.value?.count)
            dataStore.getHabitProgress(today).awaitMatching { it == mapOf("tasbih" to 2) }
        }
    }

    @Test
    fun reachingTheTargetCompletesTheTask() {
        runBlocking {
            habits = listOf(counter("tasbih", level = 0, target = 3))
            showChallenge()

            repeat(5) { viewModel.stepHabit() }

            assertEquals(3, viewModel.habitProgress.value?.count)
            assertTrue(viewModel.habitProgress.value?.isComplete == true)
        }
    }

    @Test
    fun solvingRaisesTheDifficultyUpToTheTopHabitLevel() {
        runBlocking {
            habits = listOf(counter("a", level = 0), counter("b", level = 1), counter("c", level = 2))
            setDifficulty(2)
            val solved = CompletableDeferred<Unit>()

            viewModel.unblockApps { solved.complete(Unit) }

            withTimeout(5_000) { solved.await() }
            assertEquals(2, dataStore.getProgressiveDifficulty().first())
        }
    }

    @Test
    fun habitsTickedOnceDoneAreNeverAskedAtTheGateSoMathTakesOver() {
        runBlocking {
            habits = listOf(Habit(id = "dhuhr", name = "الظهر", level = 0, task = HabitTask.Confirm("الظهر")))

            val challenge = showChallenge()

            assertFalse(challenge is HabitChallenge)
            assertEquals(null, viewModel.habitProgress.value)
        }
    }

    @Test
    fun aHabitTickedInTheTrackerCountsAsDoneForTheGate() {
        runBlocking {
            habits = listOf(counter("loop:a", level = 0), counter("loop:b", level = 0))
            tracker.update {
                Tracker(
                    listOf(LoopHabit(name = "a", type = LoopHabit.Type.YES_NO), LoopHabit(name = "b", type = LoopHabit.Type.YES_NO)),
                ).withValue("loop:a", today, Checkmark.YES_MANUAL)
            }

            // The one not done yet comes first.
            assertEquals("loop:b", (showChallenge() as HabitChallenge).habit.id)
        }
    }

    @Test
    fun aHabitNotDueTodayComesAfterTheOnesDue() {
        runBlocking {
            habits = listOf(counter("loop:a", level = 0), counter("loop:b", level = 0))
            val weekly = LoopHabit(name = "a", type = LoopHabit.Type.YES_NO, frequencyNumerator = 1, frequencyDenominator = 7)
            tracker.update {
                // Done once this week, all it needs: it rests.
                Tracker(
                    listOf(weekly, LoopHabit(name = "b", type = LoopHabit.Type.YES_NO)),
                ).withValue("loop:a", today - 1, Checkmark.YES_MANUAL)
            }

            assertEquals("loop:b", (showChallenge() as HabitChallenge).habit.id)
        }
    }

    @Test
    fun finishingAHabitAtTheGateTicksItInTheTracker() {
        runBlocking {
            habits = listOf(counter("loop:tasbih", level = 0, target = 3))
            tracker.update { Tracker(listOf(LoopHabit(name = "tasbih", type = LoopHabit.Type.YES_NO))) }
            showChallenge()

            repeat(3) { viewModel.stepHabit() }

            tracker.tracker.awaitMatching { it.value("loop:tasbih", today) == Checkmark.YES_MANUAL }
        }
    }

    @Test
    fun finishingAHabitBanksItsRewardAndUnlockingSpendsItOnTheGatedApp() {
        runBlocking {
            habits = listOf(counter("tasbih", level = 0, target = 3))
            showChallenge(gating = VIDEO)

            repeat(3) { viewModel.stepHabit() }
            bank.balance().awaitMatching { it == Habit.DEFAULT_REWARD_MINUTES }
            val unlocked = CompletableDeferred<Unit>()
            viewModel.unblockApps { unlocked.complete(Unit) }

            withTimeout(5_000) { unlocked.await() }
            assertEquals(listOf(Habit.DEFAULT_REWARD_MINUTES), bank.deposits)
            assertEquals(listOf(VIDEO to Habit.DEFAULT_REWARD_MINUTES), bank.spent)
        }
    }

    @Test
    fun bankedTimeUnlocksTheGatedAppWithoutAHabit() {
        runBlocking {
            habits = listOf(counter("tasbih", level = 0))
            bank.deposit(25)
            showChallenge(gating = VIDEO)
            val unlocked = CompletableDeferred<Unit>()

            viewModel.useBankedTime(15) { unlocked.complete(Unit) }

            withTimeout(5_000) { unlocked.await() }
            assertEquals(listOf(VIDEO to 15), bank.spent)
            assertEquals(0, dataStore.getProgressiveDifficulty().first())
        }
    }

    @Test
    fun anotherHabitSwitchesToTheNextOneAndKeepsTheFirstOnesProgress() {
        runBlocking {
            habits = listOf(counter("a", level = 0), counter("b", level = 0))
            val first = showChallenge() as HabitChallenge
            viewModel.stepHabit()
            viewModel.canSwitch.awaitMatching { it }

            viewModel.anotherHabit()

            val second = viewModel.challenge.awaitMatching { it != first } as HabitChallenge
            assertEquals(setOf("a", "b"), setOf(first.habit.id, second.habit.id))
            dataStore.getHabitProgress(today).awaitMatching { it[first.habit.id] == 1 }
        }
    }

    @Test
    fun earningAheadBanksTheRewardWithoutAnyApp() {
        runBlocking {
            habits = listOf(counter("tasbih", level = 0, target = 2))
            showChallenge()

            repeat(2) { viewModel.stepHabit() }

            assertTrue(viewModel.isEarning)
            bank.balance().awaitMatching { it == Habit.DEFAULT_REWARD_MINUTES }
            assertEquals(emptyList<Pair<String, Int>>(), bank.spent)
        }
    }

    private suspend fun showChallenge(gating: String? = null): Challenge? {
        viewModel.generateChallenge(gating)
        return withTimeout(5_000) { viewModel.challenge.first { it != null } }
    }

    private suspend fun setDifficulty(level: Int) {
        dataStore.edit { it[PROGRESSIVE_DIFFICULTY_KEY] = level }
    }

    private fun counter(
        id: String,
        level: Int,
        target: Int = 100,
    ) = Habit(id = id, name = id, level = level, task = HabitTask.Counter(text = id, target = target))

    private class MathLevelChallenge(override val difficultyLevel: Int) : Challenge {
        override fun string(): String = "level $difficultyLevel"
    }
}
