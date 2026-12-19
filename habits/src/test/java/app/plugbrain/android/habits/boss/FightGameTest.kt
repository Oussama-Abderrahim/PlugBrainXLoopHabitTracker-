package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.game.FullRow
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.withHabit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Hits, heals and the outcome of a fight, worked out from the check marks. */
class FightGameTest {
    private val fajr = yesNo("Fajr", category = "Prayers")
    private val dhuhr = yesNo("Dhuhr", category = "Prayers")
    private val read = yesNo("Read", category = "Reading")
    private val duha = yesNo("Duha", category = "Nawafil")
    private val run = yesNo("Run", category = "Body", times = 3, perDays = 7)

    // Every habit has been tracked for a while, so each is due from the start of the fights here.
    private val tracked =
        Tracker(listOf(fajr, dhuhr, read, duha))
            .withHabit(duha, HabitSetup(HabitTask.Confirm("Duha"), isBonus = true))
            .done(fajr, listOf(TODAY - 20))
            .done(dhuhr, listOf(TODAY - 20))
            .done(read, listOf(TODAY - 20))
            .done(duha, listOf(TODAY - 20))

    private fun fight(
        start: Long,
        days: Int,
        health: Long,
        weakTo: String? = null,
        prize: Int = 90,
    ) = Fight("walter", Difficulty.CHAMPION, start, days, health, prize, weakTo)

    @Test
    fun `habits done hit for their XP, rows are critical, a perfect day is the ultimate`() {
        val tracker = tracked.done(fajr, listOf(TODAY - 1)).done(dhuhr, listOf(TODAY - 1)).done(read, listOf(TODAY - 1))

        val day = FightGame(tracker).state(fight(TODAY - 1, 3, 5_000), TODAY).days.single { it.day == TODAY - 1 }

        assertEquals(
            listOf(
                Hit.Done(fajr.id, 110, isWeakSpot = false),
                Hit.Done(dhuhr.id, 110, isWeakSpot = false),
                Hit.Done(read.id, 110, isWeakSpot = false),
                Hit.Critical(FullRow("Prayers", "Prayers", 2), 80),
                Hit.Ultimate(400),
            ),
            day.hits,
        )
        assertEquals(810, day.damage)
    }

    @Test
    fun `the weak spot's habits hit twice`() {
        val tracker = tracked.done(read, listOf(TODAY)).done(fajr, listOf(TODAY))

        val day = FightGame(tracker).state(fight(TODAY, 7, 5_000, weakTo = "Reading"), TODAY).days.single()

        assertEquals(listOf(Hit.Done(fajr.id, 110, false), Hit.Done(read.id, 220, true)), day.hits)
    }

    @Test
    fun `a must missed heals the boss once its day is over, a bonus or a weekly habit never does`() {
        // Monday: the prayers but not the reading. Tuesday: Fajr only. Today: the reading so far.
        val tracker =
            tracked
                .done(fajr, listOf(TODAY - 2, TODAY - 1)).done(dhuhr, listOf(TODAY - 2)).done(read, listOf(TODAY))

        val state = FightGame(tracker).state(fight(TODAY - 2, 3, 1_000), TODAY)

        assertEquals(listOf(Hit.Heal(read.id, 110)), state.days[0].hits.filterIsInstance<Hit.Heal>())
        assertEquals(listOf(Hit.Heal(dhuhr.id, 110), Hit.Heal(read.id, 110)), state.days[1].hits.filterIsInstance<Hit.Heal>())
        // Today isn't over: what's still undone doesn't heal yet.
        assertEquals(0, state.days[2].heals)
        // 1,000 − 300 + 110, − 110 + 220, − 110.
        assertEquals(810, state.healthLeft)
        assertEquals(FightOutcome.ONGOING, state.outcome)
        assertEquals(1, state.daysLeft)
    }

    @Test
    fun `a must counted in weeks isn't missed on a day`() {
        val tracker = Tracker(listOf(run)).done(run, listOf(TODAY - 20))

        assertEquals(emptyList(), FightGame(tracker).state(fight(TODAY - 1, 2, 5_000), TODAY).days.first().hits)
    }

    @Test
    fun `the day after a perfect day, the boss can't heal`() {
        val tracker = tracked.done(fajr, listOf(TODAY - 2, TODAY - 1)).done(dhuhr, listOf(TODAY - 2)).done(read, listOf(TODAY - 2))

        val tuesday = FightGame(tracker).state(fight(TODAY - 2, 3, 5_000), TODAY).days[1]

        assertEquals(
            listOf(Hit.Blocked(dhuhr.id, Hit.Blocked.Reason.STAGGERED), Hit.Blocked(read.id, Hit.Blocked.Reason.STAGGERED)),
            tuesday.hits.filterIsInstance<Hit.Blocked>(),
        )
        assertEquals(0, tuesday.heals)
    }

    @Test
    fun `a miss a shield takes doesn't heal the boss`() {
        // Seven days in a row earn Fajr a shield, spent on the first miss but not the second.
        val tracker = Tracker(listOf(fajr)).done(fajr, TODAY - 9..TODAY - 3)

        val days = FightGame(tracker).state(fight(TODAY - 2, 2, 5_000), TODAY).days

        assertEquals(listOf(Hit.Blocked(fajr.id, Hit.Blocked.Reason.SHIELD)), days[0].hits)
        assertEquals(listOf(Hit.Heal(fajr.id, 110)), days[1].hits)
    }

    @Test
    fun `the boss never heals above its health`() {
        val state = FightGame(tracked).state(fight(TODAY - 1, 3, 5_000), TODAY)

        assertEquals(330, state.days.single { it.day == TODAY - 1 }.heals)
        assertEquals(5_000, state.healthLeft)
    }

    @Test
    fun `the boss falls the day its health reaches zero, with the days left to spare`() {
        val tracker = tracked.done(fajr, listOf(TODAY - 2)).done(dhuhr, listOf(TODAY - 2)).done(read, listOf(TODAY - 2))

        val state = FightGame(tracker).state(fight(TODAY - 2, 7, 300, prize = 210), TODAY)

        assertEquals(FightOutcome.WON, state.outcome)
        assertEquals(TODAY - 2, state.defeatedOn)
        assertEquals(1, state.days.size)
        assertEquals(6, state.daysToSpare)
        assertEquals(
            // The prize, the debt paid back, and the coins of a row and a perfect day.
            FightResult("walter", Difficulty.CHAMPION, won = true, day = TODAY - 2, coins = 210 + 40 + 12, daysToSpare = 6),
            state.result(refund = 40),
        )
    }

    @Test
    fun `a boss standing after its last day escapes with the share of the prize it had in health`() {
        val tracker = Tracker(listOf(fajr)).done(fajr, TODAY - 3..TODAY - 1)

        val state = FightGame(tracker).state(fight(TODAY - 3, 3, 1_000, prize = 90), TODAY)

        assertEquals(FightOutcome.LOST, state.outcome)
        assertEquals(670, state.healthLeft)
        assertNull(state.defeatedOn)
        // 90 coins × 670 / 1,000 = 60.3.
        assertEquals(-60, state.result()?.coins)
    }

    @Test
    fun `a fight still on has no result`() {
        assertNull(FightGame(tracked).state(fight(TODAY, 3, 1_000), TODAY).result())
    }

    @Test
    fun `health is the average day of the last four weeks, times the days, times the difficulty`() {
        // Both prayers every day: 220 for the ticks, 80 for the row, 400 for the perfect day.
        val game = FightGame(Tracker(listOf(fajr, dhuhr)).done(fajr, TODAY - 28 until TODAY).done(dhuhr, TODAY - 28 until TODAY))

        assertEquals(700, game.averageDamage(TODAY))
        assertEquals(4_900, game.healthFor(Difficulty.CHAMPION, TODAY, 7))
        assertEquals(2_800, game.healthFor(Difficulty.MINION, TODAY, 5))
        // 6,125, to the nearest 50.
        assertEquals(6_150, game.healthFor(Difficulty.TITAN, TODAY, 7))
    }

    @Test
    fun `days without anything done bring the average down, a short history counts what it has`() {
        val short = FightGame(Tracker(listOf(fajr, dhuhr)).done(fajr, TODAY - 3 until TODAY).done(dhuhr, TODAY - 3 until TODAY))
        val gaps =
            FightGame(Tracker(listOf(fajr, dhuhr)).done(fajr, listOf(TODAY - 4, TODAY - 1)).done(dhuhr, listOf(TODAY - 4, TODAY - 1)))

        assertEquals(700, short.averageDamage(TODAY))
        assertEquals(350, gaps.averageDamage(TODAY))
    }

    @Test
    fun `without history, a default day, and never less than the least`() {
        assertEquals(FightGame.DEFAULT_DAILY_DAMAGE, FightGame(Tracker(listOf(fajr))).averageDamage(TODAY))
        assertEquals(FightGame.MIN_DAILY_DAMAGE, FightGame(Tracker(listOf(fajr)).done(fajr, listOf(TODAY - 1))).averageDamage(TODAY))
    }

    @Test
    fun `a boss can be weak to the tag of any must, not a bonus habit's`() {
        val tracker = Tracker(listOf(fajr, read, duha, run)).withHabit(duha, HabitSetup(HabitTask.Confirm("Duha"), isBonus = true))

        assertEquals(listOf("Body", "Prayers", "Reading"), FightGame(tracker).weakTags)
    }

    @Test
    fun `rows cleared and perfect days bring coins during a fight`() {
        val tracker = tracked.done(fajr, listOf(TODAY - 1)).done(dhuhr, listOf(TODAY - 1)).done(read, listOf(TODAY - 1))

        val state = FightGame(tracker).state(fight(TODAY - 1, 3, 5_000), TODAY)

        assertEquals(Coins.PER_ROW + Coins.PER_PERFECT_DAY, state.dayCoins)
    }
}
