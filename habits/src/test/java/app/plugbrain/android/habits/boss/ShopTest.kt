package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The shop: open or closed, what can be paid, and its purchases and menu as text. */
class ShopTest {
    @Test
    fun `the shop is closed while coins or the time bank are owed`() {
        assertTrue(Shop.isOpen(coins = 0, bankMinutes = 0))
        assertFalse(Shop.isOpen(coins = -1, bankMinutes = 30))
        assertFalse(Shop.isOpen(coins = 500, bankMinutes = -5))
        assertTrue(Shop.canPay(120, coins = 120, bankMinutes = 0))
        assertFalse(Shop.canPay(121, coins = 120, bankMinutes = 0))
        assertFalse(Shop.canPay(80, coins = 120, bankMinutes = -1))
    }

    @Test
    fun `purchases read back the same, a treat's name whatever it holds`() {
        val purchases =
            listOf(
                Purchase(TODAY - 2, 80, name = "☕ Coffee out; with a friend"),
                Purchase(TODAY - 1, 120, Pass.SHIELD, target = "loop:Fajr"),
                Purchase(TODAY, 200, Pass.FREE_NIGHT, target = "com.example.video"),
                Purchase(TODAY, 250, Pass.DOUBLE_BANK),
            )

        assertEquals(purchases, ShopCodec.decodePurchases(ShopCodec.encodePurchases(purchases)))
        assertEquals(650, Shop.spent(purchases))
    }

    @Test
    fun `unreadable lines are left out`() {
        val text = "$TODAY;80;TREAT;;Coffee\nnot a purchase\n$TODAY;x;SHIELD;loop:Fajr;\n$TODAY;50;MYSTERY;;"

        assertEquals(listOf(Purchase(TODAY, 80, name = "Coffee")), ShopCodec.decodePurchases(text))
        assertEquals(emptyList(), ShopCodec.decodePurchases(null))
    }

    @Test
    fun `the menu reads back the same, and the first menu stands until one is saved`() {
        val menu = listOf(Treat("Sushi; a big plate", 350), Treat("Cinema", 250))

        assertEquals(menu, ShopCodec.decodeMenu(ShopCodec.encodeMenu(menu)))
        assertEquals(Shop.FIRST_MENU, ShopCodec.decodeMenu(null))
        assertEquals(emptyList(), ShopCodec.decodeMenu(""))
        assertEquals(listOf(Treat("Tea", 40)), ShopCodec.decodeMenu("40;Tea\n0;Free\nabc;Bad\n30;"))
    }
}
