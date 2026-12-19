package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FightCodecTest {
    @Test
    fun `a fight comes back as it was, its weak tag whatever it holds`() {
        val fight = Fight("walter", Difficulty.CHAMPION, TODAY, 7, 10_500, 210, weakTo = "Qur'an; night", isRematch = true)

        assertEquals(fight, FightCodec.decodeFight(FightCodec.encode(fight)))
        assertEquals(fight.copy(weakTo = null), FightCodec.decodeFight(FightCodec.encode(fight.copy(weakTo = null))))
    }

    @Test
    fun `results come back in order, and a line that can't be read is left out`() {
        val results =
            listOf(
                FightResult("walter", Difficulty.CHAMPION, won = true, day = TODAY - 9, coins = 210, daysToSpare = 2, weakHits = 7),
                FightResult("leonhardt", Difficulty.TITAN, won = false, day = TODAY - 2, coins = -300, isRematch = true),
                FightResult("arianrhod", Difficulty.TITAN, won = true, day = TODAY - 1, coins = 300, isRaid = true),
            )

        assertEquals(results, FightCodec.decodeResults(FightCodec.encode(results)))
        assertEquals(results.take(1), FightCodec.decodeResults(FightCodec.encode(results.take(1)) + "\nnonsense;1"))
        assertEquals(emptyList(), FightCodec.decodeResults(null))
        assertNull(FightCodec.decodeFight("walter;CHAMPION"))
        assertNull(FightCodec.decodeFight(null))
    }

    @Test
    fun `results from before weak spot hits were counted still read, with none`() {
        assertEquals(
            listOf(FightResult("walter", Difficulty.CHAMPION, won = true, day = TODAY, coins = 210, daysToSpare = 2)),
            FightCodec.decodeResults("walter;CHAMPION;1;$TODAY;210;2;0;0"),
        )
    }
}
