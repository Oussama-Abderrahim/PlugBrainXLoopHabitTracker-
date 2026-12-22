package app.plugbrain.android.repository

import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.Unlocks
import app.plugbrain.android.blocking.UsageLimit
import app.plugbrain.android.blocking.UsageSource
import app.plugbrain.android.datastore.DEFAULT_DAILY_LIMIT_MINUTES
import app.plugbrain.android.datastore.addDistractiveApp
import app.plugbrain.android.datastore.addPurchase
import app.plugbrain.android.datastore.getAppUnlocks
import app.plugbrain.android.datastore.settleFight
import app.plugbrain.android.datastore.startFight
import app.plugbrain.android.datastore.takeBackFromTimeBank
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightCodec
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.util.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

private const val DAY = 24 * 60 * 60_000L
private const val NOW = 20_000L * DAY + 15 * 60 * 60_000L
private const val VIDEO = "com.example.video"
private const val LIMIT = DEFAULT_DAILY_LIMIT_MINUTES

/** Use past an app's allowance that the gate didn't stop is charged once seen: from the bank, into debt if short. */
class AppLimitsRepositoryTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private var usedMinutes = 0L
    private val journal = RecordingJournal()
    private val today = epochDay(NOW)

    // A boss fight on: between fights there's no allowance to go past.
    @Before
    fun fightOn() {
        runBlocking { rule.dataStore.startFight("walter", end = today + 3) }
    }

    private val repository by lazy {
        AppLimitsRepository(rule.dataStore, UsageLimit(UsageSource { _, _, _ -> usedMinutes }), Clock { NOW }, journal)
    }

    @Test
    fun useTheGateDidNotStopIsTakenFromTheBankIntoDebtOnce() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            repository.deposit(10)
            usedMinutes = LIMIT + 18L

            assertEquals(18, repository.chargeOverdue(VIDEO))
            assertEquals(0, repository.chargeOverdue(VIDEO))

            assertEquals(-8, repository.balance().first())
            assertEquals(Unlocks(today, count = 0, allowedMinutes = LIMIT + 18L), unlocks())
            val charge = journal.entries.single { it.event == JournalEvent.OVERUSE_CHARGED.code }
            assertEquals(VIDEO to 18L, charge.app to charge.value)
        }
    }

    @Test
    fun aMinutePastIsTheGatesDelayAndIsNotCharged() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            usedMinutes = LIMIT + 1L

            assertEquals(emptyMap<String, Int>(), repository.chargeAllOverdue())
            assertEquals(0, repository.balance().first())
        }
    }

    @Test
    fun minutesSpentAtALateGateComeAfterTheOverdue() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            repository.deposit(40)
            usedMinutes = LIMIT + 18L

            assertTrue(repository.spendOn(VIDEO, 10))

            assertEquals(40 - 18 - 10, repository.balance().first())
            assertEquals(Unlocks(today, count = 1, allowedMinutes = LIMIT + 18L + 10), unlocks())
        }
    }

    @Test
    fun aLateGateCantSpendWhatTheOverdueTook() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            repository.deposit(20)
            usedMinutes = LIMIT + 18L

            assertFalse(repository.spendOn(VIDEO, 10))

            assertEquals(2, repository.balance().first())
        }
    }

    @Test
    fun anAppBlockedPastItsLimitIsNotChargedForTheUseBefore() {
        runBlocking {
            usedMinutes = LIMIT + 25L
            rule.dataStore.addDistractiveApp(VIDEO)

            repository.startLimit(VIDEO)

            assertEquals(emptyMap<String, Int>(), repository.chargeAllOverdue())
            usedMinutes += 5
            assertEquals(mapOf(VIDEO to 5), repository.chargeAllOverdue())
        }
    }

    @Test
    fun betweenBossFightsNothingIsOverdue() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            rule.dataStore.settleFight("")
            usedMinutes = LIMIT + 18L

            assertEquals(emptyMap<String, Int>(), repository.chargeAllOverdue())
            assertEquals(0, repository.balance().first())
        }
    }

    private suspend fun unlocks(): Unlocks? = rule.dataStore.getAppUnlocks().first()[VIDEO]

    @Test
    fun aVictoryBuffAddsToEveryLimitAndACurseTakesOff() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            val won = FightResult("walter", Difficulty.CHAMPION, won = true, day = today - 1, coins = 210)
            rule.dataStore.settleFight(FightCodec.encode(listOf(won)))
            rule.dataStore.startFight("renne", end = today + 3)

            assertEquals(AppLimit(LIMIT + 5), repository.blockingState().first().limits[VIDEO])

            rule.dataStore.settleFight(FightCodec.encode(listOf(won, won.copy(won = false, coins = -50))))
            rule.dataStore.startFight("renne", end = today + 3)

            assertEquals(AppLimit(LIMIT - 5), repository.blockingState().first().limits[VIDEO])
        }
    }

    @Test
    fun aDayStartedOwingCutsEveryLimitByTheDebtAllDay() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            rule.dataStore.takeBackFromTimeBank(today - 1, 6)

            assertEquals(AppLimit(LIMIT - 6), repository.blockingState().first().limits[VIDEO])
            assertEquals(6, repository.blockingState().first().debtCutMinutes)

            // Paid back today, the cut stays until tomorrow.
            repository.deposit(20)
            assertEquals(14, repository.balance().first())
            assertEquals(AppLimit(LIMIT - 6), repository.blockingState().first().limits[VIDEO])

            // Today's misses cut tomorrow's limits, not today's; yesterday's, settled today, today's.
            repository.forMisses(-10)
            assertEquals(AppLimit(LIMIT - 6), repository.blockingState().first().limits[VIDEO])
            repository.forPastMisses(-5)
            assertEquals(AppLimit(LIMIT - 11), repository.blockingState().first().limits[VIDEO])

            // A debt bigger than the limit leaves nothing, never less.
            rule.dataStore.takeBackFromTimeBank(today, 500)
            val tomorrow = AppLimitsRepository(rule.dataStore, UsageLimit(UsageSource { _, _, _ -> 0L }), Clock { NOW + DAY }, journal)
            assertEquals(AppLimit(0), tomorrow.blockingState().first().limits[VIDEO])
        }
    }

    @Test
    fun anAppAWagerLostClosedCantBeBoughtTimeNorIsCharged() {
        runBlocking {
            rule.dataStore.addDistractiveApp(VIDEO)
            rule.dataStore.startFight("walter", end = today - 1, wager = VIDEO)
            rule.dataStore.settleFight("", closed = VIDEO to today)
            rule.dataStore.startFight("renne", end = today + 3)
            repository.deposit(30)
            usedMinutes = LIMIT + 20L

            val state = repository.blockingState().first()
            assertEquals(setOf(VIDEO), state.closedApps)
            assertEquals(AppLimit(0), state.limits[VIDEO])
            assertFalse(repository.spendOn(VIDEO, 10))
            assertEquals(0, repository.chargeOverdue(VIDEO))
            assertEquals(30, repository.balance().first())
        }
    }

    @Test
    fun aDoubleBankDayBoughtYesterdayDoublesTodaysRewards() {
        runBlocking {
            assertEquals(15, repository.reward(15))

            rule.dataStore.addPurchase(ShopCodec.encodePurchases(listOf(Purchase(today - 1, 250, Pass.DOUBLE_BANK))))

            assertEquals(30, repository.reward(15))
            assertTrue(repository.isDoubleBank().first())
        }
    }
}
