package app.plugbrain.android.testing

import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.appsusage.DayUsage
import app.plugbrain.android.habits.journal.JournalEntry
import app.plugbrain.android.habits.journal.JournalEvent
import app.plugbrain.android.repository.TimeBankAccess
import app.plugbrain.android.stats.Journal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Returns fixed usage and remembers what was asked, to check the time window and the apps. */
class RecordingAppsUsageStats(
    var usedMinutes: Long = 0,
    var usageByPackage: Map<String, Long> = emptyMap(),
    var failure: Exception? = null,
) : AppsUsageStats {
    // Written from the ViewModel's background thread, read from the test.
    val queries: MutableList<Query> = CopyOnWriteArrayList()

    override fun getTotalAppsUsageDuration(
        startTime: Long,
        endTime: Long,
        filterPackages: Set<String>,
    ): Long {
        queries += Query(startTime, endTime, filterPackages)
        failure?.let { throw it }
        return usedMinutes
    }

    override fun getUsagePerPackage(
        startTime: Long,
        endTime: Long,
        filterPackages: Set<String>,
    ): Map<String, Long> {
        queries += Query(startTime, endTime, filterPackages)
        failure?.let { throw it }
        return usageByPackage.filterKeys { it in filterPackages }
    }

    /** The use of each day, by when it starts; days missing from it are empty. */
    var days: Map<Long, DayUsage> = emptyMap()

    override fun dayUsage(
        startTime: Long,
        endTime: Long,
    ): DayUsage = days[startTime] ?: DayUsage()

    data class Query(
        val startTime: Long,
        val endTime: Long,
        val filterPackages: Set<String>,
    )
}

/** A time bank in memory: remembers what was deposited and which apps got minutes. */
class FakeTimeBank(minutes: Int = 0) : TimeBankAccess {
    private val balance = MutableStateFlow(minutes)

    // Written from the ViewModel's background thread, read from the test.
    val deposits: MutableList<Int> = CopyOnWriteArrayList()
    val spent: MutableList<Pair<String, Int>> = CopyOnWriteArrayList()
    val takenBack: MutableList<Int> = CopyOnWriteArrayList()
    val forMisses: MutableList<Int> = CopyOnWriteArrayList()

    /** Minutes each app went past its allowance, charged by [chargeOverdue] once. */
    val overdue: MutableMap<String, Int> = ConcurrentHashMap()
    val charged: MutableList<Pair<String, Int>> = CopyOnWriteArrayList()

    /** Whether today is a double bank day: rewards count twice. */
    val doubleBank = MutableStateFlow(false)

    override fun balance(): Flow<Int> = balance

    override fun isDoubleBank(): Flow<Boolean> = doubleBank

    override suspend fun reward(minutes: Int): Int = if (doubleBank.value) minutes * 2 else minutes

    override suspend fun deposit(minutes: Int) {
        deposits += minutes
        balance.value += minutes
    }

    override suspend fun takeBack(minutes: Int) {
        takenBack += minutes
        balance.value -= minutes
    }

    override suspend fun forMisses(minutes: Int) {
        forMisses += minutes
        balance.value += minutes
    }

    override suspend fun spendOn(
        packageName: String,
        minutes: Int,
    ): Boolean {
        if (minutes !in 1..balance.value) return false
        balance.value -= minutes
        spent += packageName to minutes
        return true
    }

    override suspend fun chargeOverdue(packageName: String): Int {
        val minutes = overdue.remove(packageName) ?: return 0
        balance.value -= minutes
        charged += packageName to minutes
        return minutes
    }
}

/** Keeps what's written down, to check what the journal gets; times and days are 0. */
class RecordingJournal : Journal {
    val entries: MutableList<JournalEntry> = CopyOnWriteArrayList()

    val events: List<String> get() = entries.map { it.event }

    override suspend fun log(
        event: JournalEvent,
        habit: String,
        app: String,
        value: Long?,
        source: String,
        detail: String,
        day: Long?,
    ) {
        entries += JournalEntry(0, day ?: 0, event.code, habit, app, value, source, detail)
    }
}
