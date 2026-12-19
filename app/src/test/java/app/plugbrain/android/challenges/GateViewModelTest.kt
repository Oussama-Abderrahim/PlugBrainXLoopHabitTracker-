package app.plugbrain.android.challenges

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.getHabitProgress
import app.plugbrain.android.datastore.setHabitProgress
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
import app.plugbrain.android.repository.TrackerRepository
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.testing.awaitMatching
import app.plugbrain.android.ui.challenges.presentation.Banked
import app.plugbrain.android.ui.challenges.presentation.GateViewModel
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import kotlin.random.Random

private const val NOW = 1_000 * 60_000L
private const val VIDEO = "com.example.video"
private const val TIMEOUT = 5_000L

/** The gate's screen: a habit not done today, counted one step at a time and saved, or none left and only the bank. */
class GateViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var viewModel: GateViewModel
    private lateinit var repository: HabitChallengeRepository
    private val bank = FakeTimeBank()
    private val tracker by lazy { TrackerRepository(File(rule.root, "tracker.csv")) }
    private var habits: List<Habit> = emptyList()
    private val today = epochDay(NOW)
    private val closed = MutableStateFlow<Set<String>>(emptySet())

    @Before
    fun setup() {
        dataStore = rule.dataStore
        val clock = Clock { NOW }
        repository =
            HabitChallengeRepository(
                dataStore = dataStore,
                habitRepository = HabitRepository { habits },
                clock = clock,
                picker = HabitPicker(Random(seed = 1)),
                tracker = tracker,
            )
        viewModel = rule.cleared(GateViewModel(repository, clock, bank, closedApps = closed))
    }

    @Test
    fun theHabitAskedResumesTodaysProgress() {
        runBlocking {
            habits = listOf(counter("tasbih"))
            dataStore.setHabitProgress("tasbih", today, 4)

            val challenge = showChallenge()

            assertEquals("tasbih", challenge.habit.id)
            assertEquals(4, viewModel.habitProgress.value?.count)
        }
    }

    @Test
    fun eachStepIsCountedAndSaved() {
        runBlocking {
            habits = listOf(counter("tasbih"))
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
            habits = listOf(counter("tasbih", target = 3))
            showChallenge()

            repeat(5) { viewModel.stepHabit() }

            assertEquals(3, viewModel.habitProgress.value?.count)
            assertTrue(viewModel.habitProgress.value?.isComplete == true)
        }
    }

    @Test
    fun aHabitDoneTodayIsNotAskedAgainSoNoneIsLeft() {
        runBlocking {
            habits = listOf(counter("tasbih", target = 3))
            dataStore.setHabitProgress("tasbih", today, 3)

            viewModel.start(VIDEO)

            viewModel.noHabitLeft.awaitMatching { it }
            assertNull(viewModel.challenge.value)
            assertNull(viewModel.habitProgress.value)
        }
    }

    @Test
    fun habitsOnlyTickedOnceDoneAreNeverAskedAtTheGate() {
        runBlocking {
            habits = listOf(Habit(id = "dhuhr", name = "الظهر", task = HabitTask.Confirm("الظهر")))

            viewModel.start(VIDEO)

            viewModel.noHabitLeft.awaitMatching { it }
        }
    }

    @Test
    fun withNoHabitLeftBankedTimeStillOpensTheApp() {
        runBlocking {
            bank.deposit(20)
            viewModel.start(VIDEO)
            viewModel.noHabitLeft.awaitMatching { it }
            val unlocked = CompletableDeferred<Unit>()

            viewModel.useBankedTime(15) { unlocked.complete(Unit) }

            withTimeout(TIMEOUT) { unlocked.await() }
            assertEquals(listOf(VIDEO to 15), bank.spent)
        }
    }

    @Test
    fun aHabitTickedInTheTrackerCountsAsDoneForTheGate() {
        runBlocking {
            habits = listOf(counter("loop:a"), counter("loop:b"))
            tracker.update {
                Tracker(
                    listOf(LoopHabit(name = "a", type = LoopHabit.Type.YES_NO), LoopHabit(name = "b", type = LoopHabit.Type.YES_NO)),
                ).withValue("loop:a", today, Checkmark.YES_MANUAL)
            }

            assertEquals("loop:b", showChallenge().habit.id)
        }
    }

    @Test
    fun aHabitNotDueTodayIsNotAsked() {
        runBlocking {
            habits = listOf(counter("loop:a"), counter("loop:b"))
            val weekly = LoopHabit(name = "a", type = LoopHabit.Type.YES_NO, frequencyNumerator = 1, frequencyDenominator = 7)
            tracker.update {
                // Done once this week, all it needs: it rests.
                Tracker(
                    listOf(weekly, LoopHabit(name = "b", type = LoopHabit.Type.YES_NO)),
                ).withValue("loop:a", today - 1, Checkmark.YES_MANUAL)
            }

            val challenge = showChallenge()

            assertEquals("loop:b", challenge.habit.id)
            assertNull(repository.anotherChallenge(challenge))
        }
    }

    @Test
    fun finishingAHabitAtTheGateTicksItInTheTracker() {
        runBlocking {
            habits = listOf(counter("loop:tasbih", target = 3))
            tracker.update { Tracker(listOf(LoopHabit(name = "tasbih", type = LoopHabit.Type.YES_NO))) }
            showChallenge()

            repeat(3) { viewModel.stepHabit() }

            tracker.tracker.awaitMatching { it.value("loop:tasbih", today) == Checkmark.YES_MANUAL }
        }
    }

    @Test
    fun finishingAHabitBanksItsRewardAndUnlockingSpendsItOnTheGatedApp() {
        runBlocking {
            habits = listOf(counter("tasbih", target = 3))
            showChallenge(gating = VIDEO)

            repeat(3) { viewModel.stepHabit() }
            bank.balance().awaitMatching { it == Habit.DEFAULT_REWARD_MINUTES }
            val unlocked = CompletableDeferred<Unit>()
            viewModel.unblockApps { unlocked.complete(Unit) }

            withTimeout(TIMEOUT) { unlocked.await() }
            assertEquals(listOf(Habit.DEFAULT_REWARD_MINUTES), bank.deposits)
            assertEquals(listOf(VIDEO to Habit.DEFAULT_REWARD_MINUTES), bank.spent)
        }
    }

    @Test
    fun minutesOwedForAMissArePaidBackBeforeTheAppGetsAny() {
        runBlocking {
            habits = listOf(counter("tasbih", target = 1))
            bank.forMisses(-3)
            showChallenge(gating = VIDEO)

            viewModel.stepHabit()
            val banked = withTimeout(TIMEOUT) { viewModel.banked.first { it != null } }
            val unlocked = CompletableDeferred<Unit>()
            viewModel.unblockApps { unlocked.complete(Unit) }

            withTimeout(TIMEOUT) { unlocked.await() }
            assertEquals(Banked(Habit.DEFAULT_REWARD_MINUTES, paidBack = 3), banked)
            assertEquals(listOf(VIDEO to Habit.DEFAULT_REWARD_MINUTES - 3), bank.spent)
        }
    }

    @Test
    fun useTheGateDidNotStopIsChargedFirstAndTheHabitPaysItBack() {
        runBlocking {
            habits = listOf(counter("tasbih", target = 1))
            bank.deposit(10)
            bank.overdue[VIDEO] = 18
            showChallenge(gating = VIDEO)

            assertEquals(18, withTimeout(TIMEOUT) { viewModel.overdueCharged.first() })
            assertEquals(-8, bank.balance().first())
            viewModel.stepHabit()
            val banked = withTimeout(TIMEOUT) { viewModel.banked.first { it != null } }
            val unlocked = CompletableDeferred<Unit>()
            viewModel.unblockApps { unlocked.complete(Unit) }

            withTimeout(TIMEOUT) { unlocked.await() }
            assertEquals(Banked(Habit.DEFAULT_REWARD_MINUTES, paidBack = 8), banked)
            assertEquals(listOf(VIDEO to Habit.DEFAULT_REWARD_MINUTES - 8), bank.spent)
        }
    }

    @Test
    fun earningAheadChargesNoApp() {
        runBlocking {
            habits = listOf(counter("tasbih"))
            bank.overdue[VIDEO] = 18

            showChallenge()

            assertEquals(emptyList<Pair<String, Int>>(), bank.charged)
        }
    }

    @Test
    fun bankedTimeUnlocksTheGatedAppWithoutAHabit() {
        runBlocking {
            habits = listOf(counter("tasbih"))
            bank.deposit(25)
            showChallenge(gating = VIDEO)
            val unlocked = CompletableDeferred<Unit>()

            viewModel.useBankedTime(15) { unlocked.complete(Unit) }

            withTimeout(TIMEOUT) { unlocked.await() }
            assertEquals(listOf(VIDEO to 15), bank.spent)
        }
    }

    @Test
    fun anotherHabitSwitchesToTheNextOneAndKeepsTheFirstOnesProgress() {
        runBlocking {
            habits = listOf(counter("a"), counter("b"))
            val first = showChallenge()
            viewModel.stepHabit()
            viewModel.canSwitch.awaitMatching { it }

            viewModel.anotherHabit()

            val second = viewModel.challenge.awaitMatching { it != first }
            assertEquals(setOf("a", "b"), setOf(first.habit.id, second?.habit?.id))
            dataStore.getHabitProgress(today).awaitMatching { it[first.habit.id] == 1 }
        }
    }

    @Test
    fun anotherHabitNeverOffersOneDoneToday() {
        runBlocking {
            habits = listOf(counter("a", target = 2), counter("b", target = 2))
            dataStore.setHabitProgress("a", today, 2)

            val challenge = showChallenge()

            assertEquals("b", challenge.habit.id)
            assertNull(repository.anotherChallenge(challenge))
        }
    }

    @Test
    fun earningAheadBanksTheRewardWithoutAnyApp() {
        runBlocking {
            habits = listOf(counter("tasbih", target = 2))
            showChallenge()

            repeat(2) { viewModel.stepHabit() }

            assertTrue(viewModel.isEarning)
            bank.balance().awaitMatching { it == Habit.DEFAULT_REWARD_MINUTES }
            assertEquals(emptyList<Pair<String, Int>>(), bank.spent)
        }
    }

    private suspend fun showChallenge(gating: String? = null): HabitChallenge {
        viewModel.start(gating)
        return withTimeout(TIMEOUT) { viewModel.challenge.first { it != null } }!!
    }

    private fun counter(
        id: String,
        target: Int = 100,
    ) = Habit(id = id, name = id, task = HabitTask.Counter(text = id, target = target))

    @Test
    fun anAppALostWagerClosedShowsAsClosedUntilItIsnt() {
        runBlocking {
            closed.value = setOf("com.example.video")

            viewModel.start("com.example.video")

            viewModel.isClosed.awaitMatching { it }
            closed.value = setOf("com.example.chat")
            viewModel.isClosed.awaitMatching { !it }
        }
    }

    @Test
    fun aDoubleBankDayShowsAndBanksTwiceTheReward() {
        runBlocking {
            bank.doubleBank.value = true
            habits = listOf(counter("tasbih", target = 1))
            val reward = habits.single().rewardMinutes
            showChallenge()

            viewModel.rewardMinutes.awaitMatching { it == 2 * reward }
            viewModel.stepHabit()
            viewModel.banked.awaitMatching { it?.minutes == 2 * reward }
            assertEquals(listOf(2 * reward), bank.deposits)
        }
    }
}
