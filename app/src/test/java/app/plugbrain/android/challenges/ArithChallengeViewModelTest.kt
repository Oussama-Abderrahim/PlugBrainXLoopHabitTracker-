package app.plugbrain.android.challenges

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import app.plugbrain.android.challenges.factory.ChallengeFactory
import app.plugbrain.android.datastore.BLOCK_INTERVAL_KEY
import app.plugbrain.android.datastore.MINIMAL_DIFFICULTY_KEY
import app.plugbrain.android.datastore.PROGRESSIVE_DIFFICULTY_KEY
import app.plugbrain.android.datastore.getProgressiveDifficulty
import app.plugbrain.android.datastore.getTimestamps
import app.plugbrain.android.datastore.setLastChallengeTime
import app.plugbrain.android.repository.MathChallengeRepository
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.ui.challenges.presentation.ArithChallengeViewModel
import app.plugbrain.android.ui.challenges.presentation.Banked
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val ONE_MINUTE = 60_000L
private const val NOW = 1_000 * ONE_MINUTE
private const val BLOCK_INTERVAL = 5
private const val MAX_DIFFICULTY = 5
private const val VIDEO = "com.example.video"

// What a math challenge earns: less than a habit, as it only comes up when no habit is left.
private const val MATH_REWARD = 5

/** Difficulty goes up with each solved challenge and back down after long breaks. */
class ArithChallengeViewModelTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var viewModel: ArithChallengeViewModel
    private val bank = FakeTimeBank()

    @Before
    fun setup() {
        dataStore = rule.dataStore
        val factory = ChallengeFactory((0..MAX_DIFFICULTY).map { level -> { LevelChallenge(level) } })
        val repository = MathChallengeRepository(dataStore, factory)
        viewModel = rule.cleared(ArithChallengeViewModel(dataStore, repository, { NOW }, bank))
        runBlocking<Unit> {
            dataStore.edit {
                it[BLOCK_INTERVAL_KEY] = BLOCK_INTERVAL
                it[MINIMAL_DIFFICULTY_KEY] = 0
            }
        }
    }

    @Test
    fun solvingAChallengeRaisesTheDifficultyAndUnlocksTheGatedApp() {
        runBlocking {
            setDifficulty(1)
            dataStore.setLastChallengeTime(NOW)
            viewModel.generateChallenge(VIDEO)
            withTimeout(5_000) { viewModel.challenge.first { it != null } }

            viewModel.unblockApps()

            // The difficulty is saved last, so everything else is saved once it changes.
            awaitValue(dataStore.getProgressiveDifficulty(), 2)
            // A math challenge banks its small reward, then spends it on the gated app.
            assertEquals(listOf(MATH_REWARD), bank.deposits)
            assertEquals(listOf(VIDEO to MATH_REWARD), bank.spent)
            val timestamps = dataStore.getTimestamps().first()
            assertEquals(NOW, timestamps.lastUnblock)
            assertEquals(NOW, timestamps.lastChallenge)
        }
    }

    @Test
    fun minutesOwedForAMissArePaidBackBeforeTheAppGetsAny() {
        runBlocking {
            bank.forMisses(-3)
            setDifficulty(1)
            dataStore.setLastChallengeTime(NOW)
            viewModel.generateChallenge(VIDEO)
            withTimeout(5_000) { viewModel.challenge.first { it != null } }

            viewModel.onSolved()
            assertEquals(Banked(MATH_REWARD, paidBack = 3), withTimeout(5_000) { viewModel.banked.first { it != null } })
            viewModel.unblockApps()

            awaitValue(dataStore.getProgressiveDifficulty(), 2)
            assertEquals(listOf(VIDEO to MATH_REWARD - 3), bank.spent)
        }
    }

    @Test
    fun aBreakShorterThanTwoIntervalsKeepsTheDifficulty() {
        runBlocking {
            setDifficulty(3)
            dataStore.setLastChallengeTime(NOW - (2 * BLOCK_INTERVAL - 1) * ONE_MINUTE)

            viewModel.decreaseDifficulty()

            assertEquals(3, dataStore.getProgressiveDifficulty().first())
        }
    }

    @Test
    fun eachBreakOfTwoIntervalsLowersTheDifficultyByOne() {
        runBlocking {
            setDifficulty(3)
            dataStore.setLastChallengeTime(NOW - 2 * (2 * BLOCK_INTERVAL) * ONE_MINUTE)

            viewModel.decreaseDifficulty()

            assertEquals(1, dataStore.getProgressiveDifficulty().first())
            assertEquals(NOW, dataStore.getTimestamps().first().lastChallenge)
        }
    }

    @Test
    fun difficultyDoesNotDropBelowTheChosenMinimum() {
        runBlocking {
            dataStore.edit { it[MINIMAL_DIFFICULTY_KEY] = 2 }
            setDifficulty(3)
            dataStore.setLastChallengeTime(NOW - 100 * BLOCK_INTERVAL * ONE_MINUTE)

            viewModel.decreaseDifficulty()

            assertEquals(2, dataStore.getProgressiveDifficulty().first())
        }
    }

    @Test
    fun theChallengeHasTheCurrentLevelAndIsNotRerolled() {
        runBlocking {
            setDifficulty(3)
            dataStore.setLastChallengeTime(NOW)

            viewModel.generateChallenge()
            val challenge = withTimeout(5_000) { viewModel.challenge.first { it != null } }
            assertEquals(3, challenge?.difficultyLevel)

            // Coming back to the challenge screen keeps the same challenge.
            setDifficulty(4)
            viewModel.generateChallenge()
            assertSame(challenge, viewModel.challenge.value)
        }
    }

    @Test
    fun aPastedAnswerGetsANewChallengeAtTheSameLevel() {
        runBlocking {
            setDifficulty(3)
            dataStore.setLastChallengeTime(NOW)
            viewModel.generateChallenge()
            val first = withTimeout(5_000) { viewModel.challenge.first { it != null } }

            viewModel.replaceChallenge()

            val second = withTimeout(5_000) { viewModel.challenge.first { it !== first } }
            assertEquals(3, second?.difficultyLevel)
            // Not a solve, so the difficulty stays.
            assertEquals(3, dataStore.getProgressiveDifficulty().first())
        }
    }

    @Test
    fun theChallengeClosesOnlyOnceTheAppIsUnlocked() {
        runBlocking {
            dataStore.setLastChallengeTime(NOW)
            viewModel.generateChallenge(VIDEO)
            withTimeout(5_000) { viewModel.challenge.first { it != null } }
            val unblockedWhenClosing = CompletableDeferred<Boolean>()

            viewModel.unblockApps {
                // MathLockService reopens the gate if the app is still over its allowance here.
                val lastUnblock = runBlocking { dataStore.getTimestamps().first().lastUnblock }
                unblockedWhenClosing.complete(bank.spent == listOf(VIDEO to MATH_REWARD) && lastUnblock == NOW)
            }

            assertTrue(withTimeout(5_000) { unblockedWhenClosing.await() })
        }
    }

    @Test
    fun solvingAtTheMaxLevelStaysAtTheMax() {
        runBlocking {
            setDifficulty(MAX_DIFFICULTY)
            val solved = CompletableDeferred<Unit>()

            viewModel.unblockApps { solved.complete(Unit) }

            withTimeout(5_000) { solved.await() }
            assertEquals(MAX_DIFFICULTY, dataStore.getProgressiveDifficulty().first())
        }
    }

    @Test
    fun theUnlockTimeShownIsWhatTheChallengeEarns() {
        runBlocking {
            dataStore.setLastChallengeTime(NOW)
            viewModel.generateChallenge(VIDEO)

            awaitValue(viewModel.rewardMinutes, MATH_REWARD)
        }
    }

    private suspend fun setDifficulty(level: Int) {
        dataStore.edit { it[PROGRESSIVE_DIFFICULTY_KEY] = level }
    }

    // unblockApps saves in the background, so wait for the value instead of reading it once.
    private suspend fun <T> awaitValue(
        flow: Flow<T>,
        expected: T,
    ) {
        withTimeout(5_000) { flow.first { it == expected } }
    }

    private class LevelChallenge(override val difficultyLevel: Int) : Challenge {
        override fun string(): String = "level $difficultyLevel"
    }
}
