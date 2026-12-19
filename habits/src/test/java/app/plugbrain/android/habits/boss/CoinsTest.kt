package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals

/** Debts, what a rematch pays back, and the balance. */
class CoinsTest {
    @Test
    fun `a debt is the share of the prize the boss had in health, rounded`() {
        // Walter escaping with 3,150 of 10,500: 30% of 210.
        assertEquals(63, Coins.debt(210, 3_150, 10_500))
        assertEquals(0, Coins.debt(210, 0, 10_500))
        assertEquals(210, Coins.debt(210, 10_500, 10_500))
        // Half a coin rounds up.
        assertEquals(2, Coins.debt(3, 500, 1_000))
    }

    @Test
    fun `a rematch pays back the debt the last fight against that boss left`() {
        val results =
            listOf(
                FightResult("walter", Difficulty.CHAMPION, won = false, day = TODAY - 9, coins = -63),
                FightResult("luciola", Difficulty.CHAMPION, won = false, day = TODAY - 2, coins = -40),
            )

        assertEquals(63, Coins.debtLeftBy("walter", results))
        assertEquals(40, Coins.debtLeftBy("luciola", results))
        assertEquals(0, Coins.debtLeftBy("renne", results))
        assertEquals(0, Coins.debtLeftBy("walter", results + FightResult("walter", Difficulty.CHAMPION, true, TODAY - 1, 210)))
    }

    @Test
    fun `the balance adds the days and the fights and takes off what was spent, below zero too`() {
        val results =
            listOf(
                FightResult("walter", Difficulty.CHAMPION, won = true, day = TODAY - 9, coins = 210),
                FightResult("leonhardt", Difficulty.TITAN, won = false, day = TODAY - 2, coins = -300),
            )

        assertEquals(42 + 210 - 300 - 120, Coins.balance(42, results, spent = 120))
    }
}
