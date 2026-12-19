package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.tracker.Tracker
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The monthly raid: who, from when, how much health, and what it settles to. */
class RaidTest {
    private val fajr = yesNo("Fajr")
    private val dhuhr = yesNo("Dhuhr")

    // Both done every day of the four weeks before: 10 + 10 + 2 × 40 (the row) + 400 a day.
    private val tracker = Tracker(listOf(fajr, dhuhr)).done(fajr, TODAY - 40 until TODAY).done(dhuhr, TODAY - 40 until TODAY)
    private val game = FightGame(tracker)
    private val firstOfMonth = LocalDate.parse("2026-12-01").toEpochDay()

    @Test
    fun `the first raid starts today, with the days left in the month`() {
        val raid = Raids.raid(TODAY, Rank.RANK_AND_FILE, isFirst = true, lastBossId = null, game)

        // December 9 to 31.
        assertEquals(TODAY, raid.start)
        assertEquals(23, raid.days)
        assertEquals(game.averageDamage(TODAY) * 23, raid.health)
        assertEquals(Raids.PRIZE, raid.prize)
        assertEquals(Tier.ENFORCER, raid.boss?.tier)
    }

    @Test
    fun `later raids start on the first of the month, from the top tier open, not last month's boss`() {
        val raid = Raids.raid(TODAY, Rank.ENFORCER, isFirst = false, lastBossId = null, game)
        val again = Raids.raid(TODAY, Rank.ENFORCER, isFirst = false, lastBossId = raid.bossId, game)

        assertEquals(firstOfMonth, raid.start)
        assertEquals(31, raid.days)
        assertEquals(Tier.ANGUIS, raid.boss?.tier)
        assertNotEquals(raid.bossId, again.bossId)
    }

    @Test
    fun `one raid a month`() {
        val won = FightResult("vita", Difficulty.TITAN, won = true, day = TODAY - 1, coins = 300, isRaid = true)

        assertTrue(Raids.isSettled(listOf(won), TODAY))
        assertFalse(Raids.isSettled(listOf(won), firstOfMonth + 31))
        assertFalse(Raids.isSettled(listOf(won.copy(isRaid = false)), TODAY))
    }

    @Test
    fun `a raid won pays its prize and no more, a raid lost costs nothing`() {
        val raid = Fight("vita", Difficulty.TITAN, firstOfMonth, 31, health = 500, prize = Raids.PRIZE)

        val won = game.state(raid, TODAY).raidResult()
        assertEquals(
            FightResult("vita", Difficulty.TITAN, won = true, day = firstOfMonth, coins = 300, daysToSpare = 30, isRaid = true),
            won,
        )
        assertNull(game.state(raid.copy(health = 1_000_000), TODAY).raidResult())
        val lost = game.state(raid.copy(health = 1_000_000), firstOfMonth + 31).raidResult()
        assertEquals(FightResult("vita", Difficulty.TITAN, won = false, day = firstOfMonth + 30, coins = 0, isRaid = true), lost)
    }
}
