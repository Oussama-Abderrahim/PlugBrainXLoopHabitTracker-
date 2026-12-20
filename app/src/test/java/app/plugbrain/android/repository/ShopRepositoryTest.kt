package app.plugbrain.android.repository

import app.plugbrain.android.datastore.settleFight
import app.plugbrain.android.habits.Habit
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightCodec
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Pass
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.Treat
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.testing.FakeTimeBank
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.ZoneOffset

// 15:00 on a day, in UTC.
private const val NOW = 20_000L * 24 * 60 * 60_000L + 15 * 60 * 60_000L

/** The shop: what coins buy, what the passes do, and when nothing is sold. */
class ShopRepositoryTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val today = epochDay(NOW)
    private var now = NOW
    private val journal = RecordingJournal()
    private val bank = FakeTimeBank(minutes = 30)
    private val fajr = LoopHabit(name = "Fajr", type = LoopHabit.Type.YES_NO, category = "Prayers")
    private val dhuhr = LoopHabit(name = "Dhuhr", type = LoopHabit.Type.YES_NO, category = "Prayers")

    // Both prayers done the last two weeks, but not today yet.
    private val tracker by lazy {
        val history =
            (today - 14 until today).fold(Tracker(listOf(fajr, dhuhr))) { checks, day ->
                checks.withValue(fajr.id, day, Checkmark.YES_MANUAL).withValue(dhuhr.id, day, Checkmark.YES_MANUAL)
            }
        TrackerRepository(File(rule.root, "tracker.csv"), starter = history.withValue(dhuhr.id, today - 14, null))
    }
    private val boss by lazy {
        BossRepository(rule.dataStore, tracker, { now }, journal, weekStart = { DayOfWeek.SUNDAY }, compute = Dispatchers.Unconfined)
    }
    private val habits = HabitRepository { listOf(Habit(fajr.id, "Fajr", HabitTask.Confirm("Fajr"), rewardMinutes = 5)) }
    private val ticks by lazy { HabitTicks(tracker, habits, rule.dataStore, bank, { now }, journal) }

    // The minutes each habit's miss cost, by habit.
    private val missed = mutableMapOf<String, Int>()
    private val shop by lazy {
        ShopRepository(
            rule.dataStore,
            boss,
            bank,
            tracker,
            ticks,
            { now },
            journal,
            weekStart = { DayOfWeek.SUNDAY },
            zone = { ZoneOffset.UTC },
            missedMinutes = { habitId, _ -> missed[habitId] ?: 0 },
        )
    }

    private suspend fun coins(amount: Int) =
        rule.dataStore.settleFight(
            FightCodec.encode(listOf(FightResult("walter", Difficulty.CHAMPION, won = true, day = today - 1, coins = amount))),
        )

    private suspend fun shields(habit: LoopHabit): Int = Streak.of(HabitHistory(tracker.current(), habit.id), today).shields

    @Test
    fun a_treat_bought_takes_its_price_off_the_coins_for_good() {
        runBlocking {
            coins(300)

            assertTrue(shop.buyTreat(Treat("Coffee out", 80)))

            assertEquals(220, boss.status.first().coins)
            assertEquals(listOf(Purchase(today, 80, name = "Coffee out")), shop.purchases.first())
            val bought = journal.entries.single { it.event == JournalEvent.BOUGHT.code }
            assertEquals(80L to "Coffee out", bought.value to bought.detail)
        }
    }

    @Test
    fun nothing_is_sold_for_more_than_the_coins_or_while_the_bank_or_the_coins_owe() {
        runBlocking {
            coins(100)
            assertFalse(shop.buyTreat(Treat("Movie night", 250)))

            bank.takeBack(40)
            assertFalse(shop.buyTreat(Treat("Coffee out", 80)))

            bank.deposit(40)
            coins(-10)
            assertFalse(shop.buyTreat(Treat("Coffee out", 80)))
            assertEquals(emptyList<Purchase>(), shop.purchases.first())
        }
    }

    @Test
    fun a_shield_bought_goes_on_the_habits_streak_up_to_the_most_it_holds() {
        runBlocking {
            coins(500)
            // Fajr has 14 days in a row: two shields, all it can hold. Dhuhr has 13: one.
            assertEquals(2, shields(fajr))
            assertEquals(1, shields(dhuhr))

            assertFalse(shop.buyShield(fajr.id))
            assertTrue(shop.buyShield(dhuhr.id))

            assertEquals(2, shields(dhuhr))
            assertEquals(500 - 120, boss.status.first().coins)
        }
    }

    @Test
    fun a_skip_pass_skips_a_must_still_due_today_only() {
        runBlocking {
            coins(500)
            tracker.update { it.withValue(fajr.id, today, Checkmark.YES_MANUAL) }

            assertFalse(shop.buySkip(fajr.id))
            assertTrue(shop.buySkip(dhuhr.id))
            assertFalse(shop.buySkip(dhuhr.id))

            assertEquals(Checkmark.SKIP, tracker.current().value(dhuhr.id, today))
            assertEquals(500 - 150, boss.status.first().coins)
        }
    }

    @Test
    fun a_free_night_once_a_night_and_not_after_its_last_call() {
        runBlocking {
            coins(1_000)

            assertTrue(shop.buyFreeNight("com.example.video"))
            assertFalse(shop.buyFreeNight("com.example.chat"))

            now = NOW + 24 * 60 * 60_000L + 7 * 60 * 60_000L + 30 * 60_000L
            assertFalse(shop.buyFreeNight("com.example.chat"))
        }
    }

    @Test
    fun a_double_bank_day_once_a_day_for_tomorrow() {
        runBlocking {
            coins(1_000)

            assertTrue(shop.buyDoubleBank())
            assertFalse(shop.buyDoubleBank())

            assertEquals(listOf(Purchase(today, 250, Pass.DOUBLE_BANK)), shop.purchases.first())
        }
    }

    @Test
    fun the_menu_saved_replaces_the_first_one() {
        runBlocking {
            assertEquals("☕ Coffee out", shop.menu.first().first().name)

            shop.setMenu(listOf(Treat("Sushi", 350)))

            assertEquals(listOf(Treat("Sushi", 350)), shop.menu.first())
        }
    }

    @Test
    fun a_miss_can_be_saved_while_the_only_debt_is_the_one_it_left() {
        runBlocking {
            coins(500)
            tracker.update { it.withValue(dhuhr.id, today, Checkmark.NO) }
            // The bank had 30, the miss took 40.
            missed[dhuhr.id] = 40
            bank.takeBack(40)

            // Anything else waits for the bank to be paid back; saving the miss doesn't.
            assertFalse(shop.buyTreat(Treat("Coffee out", 80)))
            assertTrue(shop.buySkip(dhuhr.id))
            assertEquals(Checkmark.SKIP, tracker.current().value(dhuhr.id, today))
        }
    }

    @Test
    fun a_miss_isnt_saved_on_top_of_another_debt() {
        runBlocking {
            coins(500)
            tracker.update { it.withValue(dhuhr.id, today, Checkmark.NO) }
            missed[dhuhr.id] = 10
            bank.takeBack(60)

            assertFalse(shop.buySkip(dhuhr.id))
            assertFalse(shop.buyShield(dhuhr.id))
        }
    }

    @Test
    fun a_skip_pass_saves_yesterdays_miss_but_no_earlier() {
        runBlocking {
            coins(500)
            tracker.update { it.withValue(dhuhr.id, today - 1, null) }

            assertTrue(shop.buySkip(dhuhr.id, today - 1))
            assertFalse(shop.buySkip(fajr.id, today - 2))
        }
    }
}
