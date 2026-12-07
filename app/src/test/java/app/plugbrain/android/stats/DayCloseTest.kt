package app.plugbrain.android.stats

import app.plugbrain.android.appsusage.DayUsage
import app.plugbrain.android.datastore.depositToTimeBank
import app.plugbrain.android.datastore.getClosedDay
import app.plugbrain.android.habits.epochDay
import app.plugbrain.android.testing.RecordingAppsUsageStats
import app.plugbrain.android.testing.ViewModelTestRule
import app.plugbrain.android.util.Clock
import app.plugbrain.android.util.startOfEpochDay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

// Noon on a day well after the epoch, so ten days back are still days.
private const val NOW = 20_000L * 24 * 60 * 60_000 + 12 * 60 * 60_000

class DayCloseTest {
    @get:Rule
    val rule = ViewModelTestRule()

    private var now = NOW
    private val clock = Clock { now }
    private val today get() = epochDay(now)
    private val usage = RecordingAppsUsageStats()
    private var hasAccess = true
    private val journal by lazy { JournalRepository(File(rule.root, "journal.csv"), clock) }
    private val dayClose by lazy { DayClose(rule.dataStore, clock, journal, usage) { hasAccess } }

    private val feedDay =
        DayUsage(
            foregroundMillis = mapOf("com.feed" to 3_600_000L, "com.flicker" to 2_000L),
            opens = mapOf("com.feed" to 12, "com.flicker" to 1),
            screenOnMillis = 7_200_000L,
            screenOns = 40,
            unlocks = 30,
        )

    @Test
    fun `the first run fills in the days Android still keeps`() {
        runBlocking {
            usage.days = mapOf(clock.startOfEpochDay(today - 2) to feedDay)

            assertEquals(10, dayClose.closeEndedDays())

            val entries = journal.entries().filter { it.day == today - 2 }
            assertEquals(listOf("app_time", "app_opens", "screen_time", "screen_ons", "unlocks"), entries.map { it.event })
            assertEquals(listOf(3_600L, 12L, 7_200L, 40L, 30L), entries.map { it.value })
            assertEquals(today - 1, rule.dataStore.getClosedDay().first())
        }
    }

    @Test
    fun `yesterday also gets the time bank and gate difficulty it ended with`() {
        runBlocking {
            now = NOW - 24 * 60 * 60_000
            rule.dataStore.depositToTimeBank(today, 25)
            now = NOW

            dayClose.closeEndedDays()

            val yesterday = journal.entries().filter { it.day == today - 1 }
            assertEquals(listOf("bank_end", "gate_difficulty_end"), yesterday.map { it.event })
            assertEquals(25L, yesterday.first().value)
        }
    }

    @Test
    fun `later runs close only the days that ended since`() {
        runBlocking {
            dayClose.closeEndedDays()
            assertEquals(0, dayClose.closeEndedDays())

            now = NOW + 2 * 24 * 60 * 60_000
            assertEquals(2, dayClose.closeEndedDays())
        }
    }

    @Test
    fun `without usage access the days wait`() {
        runBlocking {
            hasAccess = false

            assertEquals(0, dayClose.closeEndedDays())
            assertEquals(null, rule.dataStore.getClosedDay().first())
        }
    }
}
