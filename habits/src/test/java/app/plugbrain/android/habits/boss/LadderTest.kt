package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Level and rank: wins climb, a run of losses takes a level back. */
class LadderTest {
    private var day = TODAY

    private fun won(
        difficulty: Difficulty = Difficulty.CHAMPION,
        isRaid: Boolean = false,
    ) = FightResult("walter", difficulty, won = true, day = day++, coins = 210, isRaid = isRaid)

    private fun lost(isRaid: Boolean = false) =
        FightResult(
            "walter",
            Difficulty.CHAMPION,
            won = false,
            day = day++,
            coins = -60,
            isRaid = isRaid,
        )

    @Test
    fun `a win climbs a level, a Titan or a raid two`() {
        assertEquals(1, Ladder.of(listOf(won(Difficulty.MINION))).level)
        assertEquals(2, Ladder.of(listOf(won(Difficulty.TITAN))).level)
        assertEquals(2, Ladder.of(listOf(won(isRaid = true))).level)
    }

    @Test
    fun `the rank follows the level`() {
        assertEquals(Rank.RANK_AND_FILE, Ladder(level = 3).rank)
        assertEquals(Rank.ENFORCER, Ladder(level = 4).rank)
        assertEquals(Rank.ENFORCER, Ladder(level = 9).rank)
        assertEquals(Rank.ANGUIS, Ladder(level = 10).rank)
        assertEquals(1, Ladder(level = 3).levelsToNextRank)
        assertNull(Ladder(level = 12).levelsToNextRank)
    }

    @Test
    fun `three losses in a row cost a level, and the rank can fall with it`() {
        val ladder = Ladder.of(List(4) { won() } + List(3) { lost() })

        assertEquals(3, ladder.level)
        assertEquals(Rank.RANK_AND_FILE, ladder.rank)
        assertEquals(0, ladder.lossStreak)
    }

    @Test
    fun `a win between losses starts the count over`() {
        val ladder = Ladder.of(listOf(won(), won(), lost(), lost(), won(), lost(), lost()))

        assertEquals(3, ladder.level)
        assertEquals(2, ladder.lossStreak)
        assertEquals(1, ladder.lossesToDrop)
    }

    @Test
    fun `never below level 0, and a lost raid doesn't count`() {
        assertEquals(Ladder(0, 0), Ladder.of(List(3) { lost() }))
        assertNull(Ladder(0, 2).lossesToDrop)
        assertEquals(Ladder(2, 1), Ladder.of(listOf(won(), won(), lost(), lost(isRaid = true))))
    }

    @Test
    fun `fights count in the order they ended`() {
        val first = won()
        val second = lost()
        val third = lost()
        val fourth = lost()

        assertEquals(Ladder.of(listOf(first, second, third, fourth)), Ladder.of(listOf(fourth, second, first, third)))
    }
}
