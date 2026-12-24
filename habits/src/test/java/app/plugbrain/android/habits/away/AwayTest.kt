package app.plugbrain.android.habits.away

import app.plugbrain.android.habits.game.BrainGame
import app.plugbrain.android.habits.game.GameEvent
import app.plugbrain.android.habits.game.HabitHealth
import app.plugbrain.android.habits.game.HabitHistory
import app.plugbrain.android.habits.game.Streak
import app.plugbrain.android.habits.game.TODAY
import app.plugbrain.android.habits.game.done
import app.plugbrain.android.habits.game.yesNo
import app.plugbrain.android.habits.misses.MissLedger
import app.plugbrain.android.habits.misses.Misses
import app.plugbrain.android.habits.tracker.Checkmark
import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.TrackerCodec
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AwayTest {
    private val fajr = yesNo("Fajr")
    private val walk = yesNo("Walk")

    // Done every day for 20 days, then a trip of four days, and back two days ago.
    private val trip = TODAY - 5..TODAY - 2
    private val before = TODAY - 25 until trip.first
    private val tracker =
        Tracker(listOf(fajr, walk))
            .done(fajr, before.toList() + (TODAY - 1..TODAY))
            .done(walk, before.toList() + (TODAY - 1..TODAY))
            .let {
                    checks ->
                trip.fold(checks) { marked, day -> marked.withValue(fajr.id, day, Checkmark.NO).withValue(walk.id, day, Checkmark.NO) }
            }

    private fun streak(
        checks: Tracker,
        today: Long = TODAY,
    ) = Streak.of(HabitHistory(checks, fajr.id), today).current

    @Test
    fun `days can be set away two weeks back at most, and two months long at most`() {
        assertTrue(Away.canSet(TODAY - 14..TODAY, TODAY))
        assertFalse(Away.canSet(TODAY - 15..TODAY, TODAY))
        assertTrue(Away.canSet(TODAY + 1..TODAY + 60, TODAY))
        assertFalse(Away.canSet(TODAY + 1..TODAY + 61, TODAY))
        assertFalse(Away.canSet(TODAY..TODAY - 1, TODAY))
    }

    @Test
    fun `stretches overlapping or touching are joined, and back cuts the one on`() {
        val joined = Away.added(listOf(1L..3L, 10L..12L), 4L..6L)
        assertEquals(listOf(1L..6L, 10L..12L), joined)
        assertEquals(listOf(1L..12L), Away.added(joined, 5L..9L))
        assertEquals(listOf(1L..3L, 10L..10L), Away.backOn(listOf(1L..3L, 10L..12L), 11))
        assertEquals(listOf(1L..3L), Away.backOn(listOf(1L..3L, 10L..12L), 10))
    }

    @Test
    fun `days away don't break a streak, even set after the fact`() {
        // Without them, the trip broke it: only the two days back count.
        assertEquals(2, streak(tracker))

        val away = tracker.withAway(trip)
        assertEquals(22, streak(away))
        assertEquals(away, TrackerCodec.decode(TrackerCodec.encode(away)))
    }

    @Test
    fun `a must missed away still costs its minutes`() {
        val away = Tracker(listOf(walk)).withAway(TODAY..TODAY)
        val misses = Misses(endOf = { window, day -> window.endsOn(day, zone = ZoneOffset.UTC) }, dayEnd = { at(it + 1) })

        assertEquals(-10, misses.settle(away, MissLedger(checkedAt = at(TODAY)), TODAY + 1, at(TODAY + 1)).bankChange)
    }

    @Test
    fun `strength and health wait through days away`() {
        val away = tracker.withAway(trip)

        assertEquals(away.score(fajr.id, trip.first - 1), away.score(fajr.id, trip.last), 1e-9)
        assertNotEquals(tracker.score(fajr.id, trip.first - 1), tracker.score(fajr.id, trip.last))
        // Away for two weeks and not done since: absent, but not while it was away.
        val long = Tracker(listOf(fajr)).done(fajr, (TODAY - 40..TODAY - 16).toList()).withAway(TODAY - 15..TODAY - 1)
        assertNotEquals(HabitHealth.BEHIND, HabitHealth.of(long, HabitHistory(long, fajr.id), TODAY))
    }

    @Test
    fun `the comeback week forgives one miss of each habit, not two`() {
        val away = tracker.withAway(trip)
        val once = away.withValue(fajr.id, TODAY - 1, Checkmark.NO)
        // The 20 days before, and today.
        assertEquals(21, streak(once))

        assertEquals(2, Streak.of(HabitHistory(once, fajr.id), TODAY).shields)

        // A second miss is a miss: here it takes one of the two shields the 20 days earned.
        val twice = once.withValue(fajr.id, TODAY, Checkmark.NO)
        assertEquals(1, Streak.of(HabitHistory(twice, fajr.id), TODAY + 1).shields)
    }

    @Test
    fun `the comeback asks for three days at the pace kept before leaving`() {
        val away = tracker.withAway(trip)

        val comeback = Comeback.of(away, TODAY)!!
        assertEquals(trip, comeback.stretch)
        assertEquals(2, comeback.day)
        assertEquals(1f, comeback.pace)
        assertEquals(2, comeback.daysOnPace)
        assertFalse(comeback.isBackOnPace)
        assertEquals(listOf(HeldStreak("Fajr", 22), HeldStreak("Walk", 22)), comeback.held)
        assertNull(Comeback.of(away, trip.last))
        assertNull(Comeback.of(away, trip.last + Away.COMEBACK_DAYS + 1))

        // The third day at pace makes it, and the tick that does it says so.
        val tomorrow = away.done(walk, listOf(TODAY + 1))
        assertEquals(emptyList(), BrainGame.events(away, tomorrow, TODAY + 1))
        val back = tomorrow.done(fajr, listOf(TODAY + 1))
        assertTrue(GameEvent.BackOnPace in BrainGame.events(tomorrow, back, TODAY + 1))
        assertTrue(Comeback.of(back, TODAY + 1)!!.isBackOnPace)
    }

    @Test
    fun `perfect days in a row wait through days away`() {
        assertEquals(2, BrainGame(tracker).brain(TODAY).perfectDays)
        assertEquals(22, BrainGame(tracker.withAway(trip)).brain(TODAY).perfectDays)
    }

    private fun at(
        day: Long,
        time: String = "00:00",
    ): Long = LocalDate.ofEpochDay(day).atTime(LocalTime.parse(time)).toInstant(ZoneOffset.UTC).toEpochMilli()
}
