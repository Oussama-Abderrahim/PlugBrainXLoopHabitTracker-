package app.plugbrain.android.habits.season

import app.plugbrain.android.habits.HabitSetup
import app.plugbrain.android.habits.HabitTask
import app.plugbrain.android.habits.boss.Difficulty
import app.plugbrain.android.habits.boss.FightResult
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.misses.MissLedger
import app.plugbrain.android.habits.misses.Misses
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.TrackerCodec
import app.plugbrain.android.habits.tracker.habitsOn
import app.plugbrain.android.habits.tracker.isInSeason
import app.plugbrain.android.habits.tracker.withHabit
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RamadanTest {
    private fun day(date: String) = LocalDate.parse(date).toEpochDay()

    // Ramadan 1448 starts on Monday 8 February 2027 by the Umm al-Qura calendar, and has 29 days.
    private val first = day("2027-02-08")
    private val last = day("2027-03-08")

    @Test
    fun `Ramadan's dates come from the Umm al-Qura calendar, moved a day for a local sighting`() {
        assertEquals(RamadanDates(first, last), Ramadan.of(1448))
        assertEquals(29, Ramadan.of(1448).length)
        assertEquals(RamadanDates(first + 1, last + 1), Ramadan.of(1448, shift = 1))
        // From today, a Wednesday in December 2026, the next one is 1448's.
        assertEquals(RamadanDates(first, last), Ramadan.around(TODAY))
        assertNull(Ramadan.on(TODAY))
        assertEquals(12, Ramadan.on(first + 11)?.dayOf(first + 11))
        // The day after, Eid: the next Ramadan is a year off.
        assertEquals(Ramadan.of(1449), Ramadan.around(last + 1))
    }

    @Test
    fun `the days are Ramadan's, the nights start on the eve, the last ten on the 21st's eve`() {
        assertTrue(Ramadan.isIn(Season.RAMADAN_DAYS, first))
        assertFalse(Ramadan.isIn(Season.RAMADAN_DAYS, first - 1))
        assertTrue(Ramadan.isIn(Season.RAMADAN_DAYS, last))

        assertTrue(Ramadan.isIn(Season.RAMADAN_NIGHTS, first - 1))
        assertTrue(Ramadan.isIn(Season.RAMADAN_NIGHTS, last - 1))
        // The night after the last day is Eid's.
        assertFalse(Ramadan.isIn(Season.RAMADAN_NIGHTS, last))

        assertFalse(Ramadan.isIn(Season.LAST_TEN_NIGHTS, first + 18))
        assertTrue(Ramadan.isIn(Season.LAST_TEN_NIGHTS, first + 19))
        // 29 days: nine nights, the 21st to the 29th.
        assertEquals(9, Ramadan.of(1448).daysOf(Season.LAST_TEN_NIGHTS).count())
        assertTrue(Ramadan.of(1448).isLastTen(last - 1))
    }

    @Test
    fun `a seasonal habit is hidden, not due and never missed out of its season, and its score waits`() {
        val fasting = yesNo("Fasting")
        val tracker = Tracker(listOf(fasting)).withHabit(fasting, HabitSetup(HabitTask.Confirm("Fasting"), season = Season.RAMADAN_DAYS))
        val misses = Misses(endOf = { window, d -> window.endsOn(d, zone = ZoneOffset.UTC) }, dayEnd = { d -> at(d + 1) })

        assertTrue(tracker.habitsOn(TODAY).isEmpty())
        assertFalse(tracker.schedule(fasting.id)!!.isDueOn(TODAY))
        assertEquals(0, misses.settle(tracker, MissLedger(checkedAt = at(TODAY)), TODAY + 1, at(TODAY + 1, "08:00")).bankChange)

        assertTrue(tracker.isInSeason(fasting.id, first))
        assertEquals(-10, misses.settle(tracker, MissLedger(checkedAt = at(first)), first + 1, at(first + 1, "08:00")).bankChange)

        val kept = tracker.withValue(fasting.id, last, Checkmark.YES_MANUAL)
        assertEquals(kept.score(fasting.id, last), kept.score(fasting.id, last + 200))
    }

    @Test
    fun `the pack adds Ramadan's habits once, and its season and start are saved`() {
        val tarawih = RamadanPack.habits.single { it.first.id == "ramadan:tarawih" }
        val mine = Tracker().withHabit(tarawih.first.copy(name = "Tarawih"), tarawih.second.copy(rewardMinutes = 5))

        val added = RamadanPack.addedTo(mine).copy(ramadanShift = 1)

        assertEquals(RamadanPack.habits.size, added.habits.size)
        assertEquals("Tarawih", added.habit("ramadan:tarawih")?.name)
        assertEquals(5, added.setup("ramadan:tarawih")?.rewardMinutes)
        assertTrue(RamadanPack.isAdded(added))
        assertEquals(added, TrackerCodec.decode(TrackerCodec.encode(added)))
        assertEquals(Season.LAST_TEN_NIGHTS, TrackerCodec.decode(TrackerCodec.encode(added)).setup("ramadan:qiyam")?.season)
    }

    @Test
    fun `coins won in Ramadan count twice, a debt doesn't`() {
        val won = FightResult("walter", Difficulty.CHAMPION, won = true, day = first + 3, coins = 210)

        assertEquals(420, RamadanPack.coinsOf(won, shift = 0).coins)
        assertEquals(210, RamadanPack.coinsOf(won.copy(day = TODAY), shift = 0).coins)
        assertEquals(-50, RamadanPack.coinsOf(won.copy(won = false, coins = -50), shift = 0).coins)
    }

    private fun at(
        day: Long,
        time: String = "00:00",
    ): Long = LocalDate.ofEpochDay(day).atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC).toEpochMilli()
}
