package app.plugbrain.android.blocking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val TODAY = 20_000L

class TimeBankTest {
    @Test
    fun `habits add their minutes to today's bank`() {
        val bank = TimeBank(TODAY, 0).deposit(TODAY, 10).deposit(TODAY, 15)

        assertEquals(25, bank.balance(TODAY))
    }

    @Test
    fun `spending takes minutes out, never more than there are`() {
        val bank = TimeBank(TODAY, 25)

        assertEquals(TimeBank(TODAY, 15), bank.withdraw(TODAY, 10))
        assertNull(bank.withdraw(TODAY, 26))
        assertNull(bank.withdraw(TODAY, 0))
    }

    @Test
    fun `taking back a reward takes all of it, below zero once it was spent`() {
        assertEquals(TimeBank(TODAY, 10), TimeBank(TODAY, 25).takeBack(TODAY, 15))
        assertEquals(TimeBank(TODAY, -10), TimeBank(TODAY, 5).takeBack(TODAY, 15))
    }

    @Test
    fun `minutes owed are paid back by the next rewards before any can be spent`() {
        val owing = TimeBank(TODAY, -10)

        assertNull(owing.withdraw(TODAY, 1))
        assertEquals(TimeBank(TODAY, 5), owing.deposit(TODAY, 15))
    }

    @Test
    fun `minutes owed stay owed when the day starts over`() {
        val owing = TimeBank(TODAY - 1, -10)

        assertEquals(-10, owing.balance(TODAY))
        assertEquals(TimeBank(TODAY, 5), owing.deposit(TODAY, 15))
        assertEquals(TimeBank(TODAY, -25), owing.deposit(TODAY, -15))
    }

    @Test
    fun `what's banked goes at midnight`() {
        val yesterday = TimeBank(TODAY - 1, 40)

        assertEquals(0, yesterday.balance(TODAY))
        assertEquals(TimeBank(TODAY, 10), yesterday.deposit(TODAY, 10))
        assertNull(yesterday.withdraw(TODAY, 5))
    }
}
