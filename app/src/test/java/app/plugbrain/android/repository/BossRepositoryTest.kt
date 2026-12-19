package app.plugbrain.android.repository

import app.plugbrain.android.datastore.addPurchase
import app.plugbrain.android.datastore.getClosedApp
import app.plugbrain.android.datastore.getFightEnd
import app.plugbrain.android.datastore.getFightResults
import app.plugbrain.android.datastore.getGameStart
import app.plugbrain.android.datastore.getRaid
import app.plugbrain.android.datastore.getWager
import app.plugbrain.android.datastore.settleFight
import app.plugbrain.android.datastore.startFight
import app.plugbrain.android.datastore.startRaid
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.Fight
import app.plugbrain.android.habits.boss.FightCodec
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.boss.Purchase
import app.plugbrain.android.habits.boss.Raids
import app.plugbrain.android.habits.boss.Rank
import app.plugbrain.android.habits.boss.ShopCodec
import app.plugbrain.android.habits.boss.Tier
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.habits.loop.LoopHabit
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.testing.RecordingJournal
import app.plugbrain.android.testing.ViewModelTestRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.DayOfWeek

private const val NOW = 20_000L * 24 * 60 * 60_000L + 15 * 60 * 60_000L

/** The fights kept: picked from the draft, followed tick by tick, settled once over. */
class BossRepositoryTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private val today = epochDay(NOW)
    private val journal = RecordingJournal()
    private val fajr = LoopHabit(name = "Fajr", type = LoopHabit.Type.YES_NO, category = "Prayers")
    private val dhuhr = LoopHabit(name = "Dhuhr", type = LoopHabit.Type.YES_NO, category = "Prayers")

    // Both prayers every day of the last four weeks: 700 damage a day.
    private val tracker by lazy {
        val history = (today - 28 until today).fold(Tracker(listOf(fajr, dhuhr))) { checks, day -> checks.done(day) }
        TrackerRepository(File(rule.root, "tracker.csv"), starter = history)
    }
    private val repository by lazy {
        BossRepository(rule.dataStore, tracker, { NOW }, journal, weekStart = { DayOfWeek.SUNDAY }, compute = Dispatchers.Unconfined)
    }

    private fun Tracker.done(day: Long): Tracker =
        withValue(
            fajr.id,
            day,
            Checkmark.YES_MANUAL,
        ).withValue(dhuhr.id, day, Checkmark.YES_MANUAL)

    private suspend fun fight(fight: Fight) = rule.dataStore.startFight(FightCodec.encode(fight), fight.end)

    // What settling did to the fight, without the month's raid it starts.
    private suspend fun fightEvents(): List<GameEvent> = repository.settle().filterNot { it is GameEvent.RaidStarted }

    private suspend fun results(): List<FightResult> = FightCodec.decodeResults(rule.dataStore.getFightResults().first())

    @Test
    fun picking_a_boss_starts_its_fight_with_health_from_the_last_four_weeks() {
        runBlocking {
            val offers = repository.offers()
            val champion = offers.single { it.difficulty == Difficulty.CHAMPION }

            repository.pick(champion, days = 7)

            assertEquals(listOf(Tier.RANK_AND_FILE, Tier.RANK_AND_FILE, Tier.ENFORCER), offers.map { it.boss.tier })
            val status = repository.status.first() as BossStatus.Fighting
            assertEquals(700L * 7, status.state.fight.health)
            assertEquals(210, status.state.fight.prize)
            assertEquals(today + 6, rule.dataStore.getFightEnd().first())
            assertEquals(JournalEvent.FIGHT_STARTED.code, journal.events.single())
        }
    }

    @Test
    fun the_draft_is_the_same_all_day_and_a_second_pick_changes_nothing() {
        runBlocking {
            val offers = repository.offers()
            assertEquals(offers, repository.offers())

            repository.pick(offers[0], days = 3)
            repository.pick(offers[1], days = 10)

            assertEquals(offers[0].boss.id, (repository.status.first() as BossStatus.Fighting).state.fight.bossId)
        }
    }

    @Test
    fun the_tick_that_brings_the_boss_down_settles_the_fight_and_closes_the_apps() {
        runBlocking {
            fight(Fight("walter", Difficulty.CHAMPION, today, 7, health = 500, prize = 210))
            tracker.update { it.done(today) }

            val events = fightEvents()

            // 210 for the boss, 2 for the prayers' row and 10 for the perfect day.
            assertEquals(listOf(GameEvent.BossBeaten("walter", 222, daysToSpare = 6), GameEvent.LevelUp(1)), events)
            assertEquals(
                listOf(FightResult("walter", Difficulty.CHAMPION, won = true, day = today, coins = 222, daysToSpare = 6)),
                results(),
            )
            assertNull(rule.dataStore.getFightEnd().first())
            val status = repository.status.first() as BossStatus.Between
            assertEquals(1, status.ladder.level)
            assertEquals(222, status.coins)
            assertTrue(journal.events.containsAll(listOf(JournalEvent.FIGHT_WON.code, JournalEvent.LEVEL_UP.code)))
        }
    }

    @Test
    fun a_boss_still_standing_after_its_last_day_escapes_the_next_morning_with_a_debt() {
        runBlocking {
            // Three days, Fajr alone each day: 330 of 3,000.
            fight(Fight("luciola", Difficulty.CHAMPION, today - 3, 3, health = 3_000, prize = 90))
            tracker.update {
                    checks ->
                (today - 3 until today).fold(
                    checks,
                ) { c, day -> c.withValue(fajr.id, day, Checkmark.YES_MANUAL).withValue(dhuhr.id, day, null) }
            }

            // Seen as over before it's settled, with the result it will settle to.
            val pending = (repository.status.first() as BossStatus.Between).result!!
            val events = fightEvents()

            // Most of its health left: most of the 90 owed.
            assertTrue(pending.coins in -89..-60)
            assertEquals(listOf(GameEvent.BossEscaped("luciola", pending.coins)), events)
            assertEquals(pending, results().single())
            assertEquals(emptyList<GameEvent>(), fightEvents())
        }
    }

    @Test
    fun a_fight_still_on_isnt_settled() {
        runBlocking {
            fight(Fight("walter", Difficulty.CHAMPION, today, 7, health = 50_000, prize = 210))

            assertEquals(emptyList<GameEvent>(), fightEvents())
            assertEquals(today + 6, rule.dataStore.getFightEnd().first())
        }
    }

    @Test
    fun a_rematch_won_pays_back_the_debt_the_boss_left() {
        runBlocking {
            rule.dataStore.settleFight(
                FightCodec.encode(listOf(FightResult("walter", Difficulty.CHAMPION, won = false, day = today - 1, coins = -63))),
            )
            fight(Fight("walter", Difficulty.CHAMPION, today, 7, health = 100, prize = 315, isRematch = true))
            tracker.update { it.done(today) }

            repository.settle()

            assertEquals(315 + 63 + 12, results().last().coins)
            assertEquals(-63 + 315 + 63 + 12, repository.status.first().coins)
        }
    }

    @Test
    fun a_third_loss_in_a_row_takes_a_level_down() {
        runBlocking {
            val history =
                listOf(
                    FightResult("josette", Difficulty.MINION, won = true, day = today - 30, coins = 100),
                    FightResult("kyle", Difficulty.MINION, won = false, day = today - 20, coins = -10),
                    FightResult("vulcan", Difficulty.MINION, won = false, day = today - 10, coins = -10),
                )
            rule.dataStore.settleFight(FightCodec.encode(history))
            fight(Fight("scarlet", Difficulty.MINION, today - 3, 3, health = 50_000, prize = 60))

            val events = fightEvents()

            assertEquals(GameEvent.LevelDown(0), events.last())
            assertEquals(Rank.RANK_AND_FILE, repository.status.first().ladder.rank)
            assertTrue(JournalEvent.LEVEL_DOWN.code in journal.events)
        }
    }

    @Test
    fun a_fight_lost_with_an_app_wagered_closes_it_the_morning_it_escapes() {
        runBlocking {
            val offer = repository.offers().first()
            repository.pick(offer, days = 3, wager = "com.example.video")
            assertEquals("com.example.video", (repository.status.first() as BossStatus.Fighting).wager)

            // Three days on, without a habit done: the boss escapes.
            val later =
                BossRepository(
                    rule.dataStore,
                    tracker,
                    { NOW + 3 * 24 * 60 * 60_000L },
                    journal,
                    weekStart = { DayOfWeek.SUNDAY },
                    compute = Dispatchers.Unconfined,
                )
            later.settle()

            assertEquals("com.example.video" to today + 3, rule.dataStore.getClosedApp().first())
            assertNull(rule.dataStore.getWager().first())
            val status = later.status.first()
            assertEquals(-5, status.stake?.minutes)
        }
    }

    @Test
    fun a_fight_won_with_an_app_wagered_closes_nothing_and_leaves_a_buff() {
        runBlocking {
            rule.dataStore.startFight(
                FightCodec.encode(Fight("walter", Difficulty.TITAN, today, 7, health = 500, prize = 315)),
                today + 6,
                wager = "com.example.video",
            )
            tracker.update { it.done(today) }

            repository.settle()

            assertNull(rule.dataStore.getClosedApp().first())
            assertEquals(10, repository.status.first().stake?.minutes)
        }
    }

    @Test
    fun the_coins_spent_in_the_shop_come_off_the_coins_held() {
        runBlocking {
            rule.dataStore.settleFight(
                FightCodec.encode(listOf(FightResult("josette", Difficulty.MINION, won = true, day = today - 1, coins = 100))),
            )
            rule.dataStore.addPurchase(ShopCodec.encodePurchases(listOf(Purchase(today, 80, name = "Coffee out"))))

            assertEquals(20, repository.status.first().coins)
        }
    }

    @Test
    fun the_months_raid_starts_once_the_game_has_begun_and_only_once() {
        runBlocking {
            assertEquals(emptyList<GameEvent>(), repository.settle())
            assertNull(rule.dataStore.getRaid().first())

            fight(Fight("walter", Difficulty.CHAMPION, today, 7, health = 50_000, prize = 210))
            val events = repository.settle()

            val raid = FightCodec.decodeFight(rule.dataStore.getRaid().first())!!
            assertEquals(listOf(GameEvent.RaidStarted(raid.bossId)), events)
            // The first raid starts today, for the days left in the month.
            assertEquals(today, raid.start)
            assertEquals(Raids.monthOf(today).atEndOfMonth().toEpochDay(), raid.end)
            assertEquals(raid.bossId, repository.status.first().raid?.fight?.bossId)
            assertEquals(emptyList<GameEvent>(), repository.settle())
        }
    }

    @Test
    fun a_raid_won_pays_its_prize_and_two_levels_and_no_other_comes_that_month() {
        runBlocking {
            fight(Fight("walter", Difficulty.CHAMPION, today, 7, health = 50_000, prize = 210))
            rule.dataStore.startRaid(FightCodec.encode(Fight("vita", Difficulty.TITAN, today, 5, health = 500, prize = Raids.PRIZE)))
            tracker.update { it.done(today) }

            val events = repository.settle()

            assertEquals(listOf(GameEvent.RaidWon("vita", 300), GameEvent.LevelUp(2)), events)
            assertEquals(listOf(true), results().map { it.isRaid })
            assertNull(rule.dataStore.getRaid().first())
            val status = repository.status.first()
            assertEquals(2, status.ladder.level)
            // 300 for the raid, 12 for the fight's row and perfect day so far.
            assertEquals(312, status.coins)
            assertTrue(JournalEvent.RAID_WON.code in journal.events)
        }
    }

    @Test
    fun a_raid_lost_costs_nothing() {
        runBlocking {
            rule.dataStore.settleFight(
                FightCodec.encode(listOf(FightResult("josette", Difficulty.MINION, won = true, day = today - 5, coins = 100))),
            )
            rule.dataStore.startRaid(
                FightCodec.encode(Fight("vita", Difficulty.TITAN, today - 3, 3, health = 1_000_000, prize = Raids.PRIZE)),
            )

            val events = repository.settle()

            assertEquals(listOf(GameEvent.RaidLost("vita")), events)
            val status = repository.status.first()
            assertEquals(1, status.ladder.level)
            assertEquals(100, status.coins)
        }
    }

    @Test
    fun the_game_starts_with_the_first_fight_picked() {
        runBlocking {
            assertNull(repository.gameStart.first())

            repository.pick(repository.offers().first(), days = 5)

            assertEquals(today, rule.dataStore.getGameStart().first())
        }
    }
}
