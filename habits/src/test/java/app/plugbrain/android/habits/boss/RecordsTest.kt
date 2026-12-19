package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.marked
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The achievements, from the fights, the check marks, the shop and the bank, since the game started. */
class RecordsTest {
    private val fajr = yesNo("Fajr")
    private val dhuhr = yesNo("Dhuhr")

    private fun win(
        day: Long,
        difficulty: Difficulty = Difficulty.CHAMPION,
        spare: Int = 0,
        coins: Int = 200,
    ) = FightResult("walter", difficulty, won = true, day = day, coins = coins, daysToSpare = spare, weakHits = 4)

    private fun loss(day: Long) = FightResult("renne", Difficulty.CHAMPION, won = false, day = day, coins = -50)

    private fun records(inputs: Records.Inputs): Map<Badge, Int> = Records.of(inputs).associate { it.badge to it.value }

    @Test
    fun `the fights count wins, Titans, raids, comebacks, clean finishes and weak spot hits`() {
        val results =
            listOf(
                win(TODAY - 30),
                loss(TODAY - 25),
                win(TODAY - 20, Difficulty.TITAN, spare = 3),
                loss(TODAY - 15),
                loss(TODAY - 12),
                win(TODAY - 5, spare = 2),
                FightResult("vita", Difficulty.TITAN, won = true, day = TODAY - 2, coins = 300, isRaid = true),
            )

        val values = records(Records.Inputs(Tracker(), results, today = TODAY))

        assertEquals(3, values[Badge.SLAYER])
        assertEquals(1, values[Badge.TITAN_HUNTER])
        assertEquals(1, values[Badge.RAIDER])
        assertEquals(2, values[Badge.COMEBACK])
        assertEquals(2, values[Badge.CLEAN_FINISH])
        // 4 on each of the 3 bosses beaten.
        assertEquals(12, values[Badge.WEAK_SPOT])
    }

    @Test
    fun `the most coins held counts what was spent, and never goes below zero`() {
        val results = listOf(win(TODAY - 10, coins = 300), win(TODAY - 5, coins = 400))
        val purchases = listOf(Purchase(TODAY - 8, 250, name = "Movie night"))

        // 300, then 50, then 450.
        assertEquals(450, records(Records.Inputs(Tracker(), results, purchases, today = TODAY))[Badge.SAVER])
        assertEquals(0, records(Records.Inputs(Tracker(), listOf(loss(TODAY - 1)), today = TODAY))[Badge.SAVER])
    }

    @Test
    fun `days before the game started don't count`() {
        // Both done for 40 days, with a miss of Dhuhr 6 days ago.
        val tracker =
            Tracker(listOf(fajr, dhuhr))
                .done(fajr, TODAY - 40 until TODAY)
                .done(dhuhr, TODAY - 40 until TODAY)
                .marked(dhuhr, TODAY - 6, Checkmark.NO)

        val since = records(Records.Inputs(tracker, emptyList(), gameStart = TODAY - 10, today = TODAY))
        val before = records(Records.Inputs(tracker, emptyList(), today = TODAY))

        // Ten days, the one with the miss not perfect.
        assertEquals(9, since[Badge.PERFECTIONIST])
        // Fajr, every day since the start.
        assertEquals(10, since[Badge.UNBROKEN])
        // Dhuhr had shields from before: the miss was taken by one.
        assertEquals(1, since[Badge.SAVED_BY_THE_SHIELD])
        assertEquals(0, before[Badge.PERFECTIONIST])
    }

    @Test
    fun `a week counts out of debt when every day it ended with the bank at zero or more`() {
        // TODAY is a Wednesday; the weeks start on Monday, the first whole one after the start on TODAY - 16.
        val ends = (TODAY - 16 until TODAY).associateWith { 10 } + (TODAY - 5 to -3)

        val values = records(Records.Inputs(Tracker(), emptyList(), bankEnds = ends, gameStart = TODAY - 17, today = TODAY))

        assertEquals(1, values[Badge.NO_DEBT])
    }

    @Test
    fun `each badge's tier and what the next one asks for`() {
        assertEquals(0, Record(Badge.SLAYER, 9).tier)
        assertEquals(10, Record(Badge.SLAYER, 9).next)
        assertEquals(2, Record(Badge.SLAYER, 30).tier)
        assertEquals(50, Record(Badge.SLAYER, 30).next)
        assertEquals(3, Record(Badge.SLAYER, 50).tier)
        assertNull(Record(Badge.SLAYER, 50).next)
    }
}
