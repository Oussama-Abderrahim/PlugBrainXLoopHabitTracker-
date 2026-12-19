package app.plugbrain.android.habits.boss

import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.tracker.Tracker
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The draft: who's on offer at each rank, the rematch, the lengths and the fight picked. */
class DraftTest {
    private val allArcs = Arc.entries.toSet()

    @Test
    fun `the week ends on Saturday`() {
        // TODAY is a Wednesday.
        assertEquals(4, Draft.daysToSaturday(TODAY))
        assertEquals(7, Draft.daysToSaturday(TODAY + 4))
        assertEquals(1, Draft.daysToSaturday(TODAY + 3))
        assertEquals(listOf(3, 4, 5, 7, 10), Draft.lengths(TODAY))
        assertEquals(listOf(3, 5, 7, 10), Draft.lengths(TODAY + 4))
    }

    @Test
    fun `each rank meets its own tiers, one boss for each difficulty`() {
        val expected =
            mapOf(
                Rank.RANK_AND_FILE to listOf(Tier.RANK_AND_FILE, Tier.RANK_AND_FILE, Tier.ENFORCER),
                Rank.ENFORCER to listOf(Tier.RANK_AND_FILE, Tier.ENFORCER, Tier.ANGUIS),
                Rank.ANGUIS to listOf(Tier.ENFORCER, Tier.ANGUIS, Tier.ANGUIS),
            )
        for ((rank, tiers) in expected) {
            repeat(20) { seed ->
                val offers = Draft.offers(rank, allArcs, listOf("Prayers"), Random(seed))

                assertEquals(Difficulty.entries, offers.map { it.difficulty })
                assertEquals(tiers, offers.map { it.boss.tier })
                assertEquals(3, offers.map { it.boss.id }.distinct().size)
            }
        }
    }

    @Test
    fun `a boss that escaped comes back first, for half as much again`() {
        val lost = FightResult("walter", Difficulty.CHAMPION, won = false, day = TODAY - 1, coins = -60)

        val offers = Draft.offers(Rank.ENFORCER, allArcs, emptyList(), Random(1), lost)

        assertEquals(Offer(Roster.boss("walter")!!, Difficulty.CHAMPION, isRematch = true), offers.first())
        assertEquals(315, offers.first().prize(7))
        assertTrue(offers.drop(1).none { it.boss.id == "walter" })
    }

    @Test
    fun `no rematch after a win or a raid`() {
        val won = FightResult("walter", Difficulty.CHAMPION, won = true, day = TODAY - 1, coins = 210)
        val raid = FightResult("arianrhod", Difficulty.TITAN, won = false, day = TODAY - 1, coins = 0, isRaid = true)

        assertTrue(Draft.offers(Rank.ENFORCER, allArcs, emptyList(), Random(1), won).none { it.isRematch })
        assertTrue(Draft.offers(Rank.ENFORCER, allArcs, emptyList(), Random(1), raid).none { it.isRematch })
    }

    @Test
    fun `only bosses of the arcs finished, unless a tier has none there`() {
        repeat(20) { seed ->
            val offers = Draft.offers(Rank.ENFORCER, setOf(Arc.SKY), emptyList(), Random(seed))

            assertTrue(offers.all { it.boss.arc == Arc.SKY })
        }
    }

    @Test
    fun `each offer is weak to one of the tags, or none without tags`() {
        val offers = Draft.offers(Rank.ENFORCER, allArcs, listOf("Prayers", "Reading"), Random(3))

        assertTrue(offers.all { it.weakTo in listOf("Prayers", "Reading") })
        assertTrue(Draft.offers(Rank.ENFORCER, allArcs, emptyList(), Random(3)).all { it.weakTo == null })
    }

    @Test
    fun `the fight picked takes its health from the player's days and pays by the day`() {
        val fajr = yesNo("Fajr")
        val game = FightGame(Tracker(listOf(fajr)).done(fajr, TODAY - 28 until TODAY))
        val offer = Offer(Roster.boss("josette")!!, Difficulty.MINION, weakTo = "Prayers")

        val fight = Draft.fight(offer, TODAY, 5, game)

        // Fajr alone is 110 a day, under the least a day counts for.
        assertEquals(Fight("josette", Difficulty.MINION, TODAY, 5, health = 1_200, prize = 100, weakTo = "Prayers"), fight)
        assertEquals(TODAY + 4, fight.end)
    }

    @Test
    fun `the roster's ids are its own`() {
        assertEquals(Roster.bosses.size, Roster.bosses.map { it.id }.distinct().size)
        assertNull(Roster.boss("nobody"))
    }
}
