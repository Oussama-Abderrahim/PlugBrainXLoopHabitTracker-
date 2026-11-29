package app.plugbrain.android.testing

import app.plugbrain.android.appsusage.AppsUsageStats
import app.plugbrain.android.challenges.Challenge
import app.plugbrain.android.challenges.factory.ChallengeFactory
import app.plugbrain.android.repository.AppUnlocks
import java.util.concurrent.CopyOnWriteArrayList

/** One challenge per level from 0 to [maxLevel], whose text names its level. */
fun levelChallengeFactory(maxLevel: Int) = ChallengeFactory((0..maxLevel).map { level -> { LevelChallenge(level) } })

class LevelChallenge(override val difficultyLevel: Int) : Challenge {
    override fun string(): String = "level $difficultyLevel"
}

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

    data class Query(
        val startTime: Long,
        val endTime: Long,
        val filterPackages: Set<String>,
    )
}

/** Unlocks nothing for real: remembers which apps the gate unlocked, and gives [unlockMinutes] each. */
class RecordingAppUnlocks(var unlockMinutes: Int = 10) : AppUnlocks {
    // Written from the ViewModel's background thread, read from the test.
    val unlocked: MutableList<String> = CopyOnWriteArrayList()

    override suspend fun nextUnlockMinutes(packageName: String): Int = unlockMinutes

    override suspend fun unlock(packageName: String) {
        unlocked += packageName
    }
}
