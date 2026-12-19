package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The buff after a win, the curse after a loss, and the passes that change a day. */
class StakesTest {
    private val won = FightResult("walter", Difficulty.CHAMPION, won = true, day = TODAY - 1, coins = 210)

    @Test
    fun `a win adds five minutes to every limit for the next seven days, ten after a Titan`() {
        val stake = Stakes.limitStake(listOf(won))

        assertEquals(LimitStake("walter", 5, from = TODAY, until = TODAY + 6), stake)
        assertEquals(7, stake?.daysLeft(TODAY))
        assertEquals(0, Stakes.limitMinutes(listOf(won), TODAY - 1))
        assertEquals(5, Stakes.limitMinutes(listOf(won), TODAY + 6))
        assertEquals(0, Stakes.limitMinutes(listOf(won), TODAY + 7))
        assertEquals(10, Stakes.limitMinutes(listOf(won.copy(difficulty = Difficulty.TITAN)), TODAY))
    }

    @Test
    fun `a loss takes five minutes off, from the morning it escapes`() {
        val lost = FightResult("luciola", Difficulty.MINION, won = false, day = TODAY - 1, coins = -40)

        assertEquals(-5, Stakes.limitMinutes(listOf(lost), TODAY))
        assertFalse(Stakes.limitStake(listOf(lost))!!.isBuff)
    }

    @Test
    fun `the newest replaces the last, and a raid leaves neither`() {
        val lost = FightResult("luciola", Difficulty.MINION, won = false, day = TODAY - 3, coins = -40)
        val raid = FightResult("arianrhod", Difficulty.TITAN, won = true, day = TODAY - 1, coins = 300, isRaid = true)

        assertEquals(5, Stakes.limitMinutes(listOf(lost, won), TODAY))
        assertEquals(5, Stakes.limitMinutes(listOf(lost, won, raid), TODAY))
        assertNull(Stakes.limitStake(listOf(raid)))
        assertNull(Stakes.limitStake(emptyList()))
    }

    @Test
    fun `a double bank day bought today doubles tomorrow's rewards`() {
        val purchases = listOf(Purchase(TODAY - 1, 250, Pass.DOUBLE_BANK))

        assertTrue(Stakes.isDoubleBank(purchases, TODAY))
        assertFalse(Stakes.isDoubleBank(purchases, TODAY - 1))
        assertEquals(30, Stakes.reward(15, purchases, TODAY))
        assertEquals(15, Stakes.reward(15, purchases, TODAY + 1))
    }

    @Test
    fun `a free night is for the app it was bought for, that day`() {
        val purchases = listOf(Purchase(TODAY, 200, Pass.FREE_NIGHT, target = "com.example.video"))

        assertEquals("com.example.video", Stakes.freeNight(purchases, TODAY))
        assertNull(Stakes.freeNight(purchases, TODAY + 1))
    }
}
