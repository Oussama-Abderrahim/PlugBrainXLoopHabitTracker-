package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.Unlocks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val VIDEO = "com.example.video"
private const val SOCIAL = "com.example.social"

class AppLimitsDataManagerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>

    @Before
    fun setup() {
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val file = File(tempFolder.root, "settings.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `blocked apps without a limit of their own get the defaults`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.setBlockInterval(10)

            assertEquals(mapOf(VIDEO to AppLimit(DEFAULT_DAILY_LIMIT_MINUTES, 10)), dataStore.getAppLimits().first())
        }
    }

    @Test
    fun `a limit set for an app is read back for that app only`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.addDistractiveApp(SOCIAL)
            dataStore.setAppLimit(VIDEO, AppLimit(dailyLimitMinutes = 45, unlockMinutes = 8))

            val limits = dataStore.getAppLimits().first()
            assertEquals(AppLimit(45, 8), limits[VIDEO])
            assertEquals(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES, DEFAULT_BLOCK_INTERVAL), limits[SOCIAL])
        }
    }

    @Test
    fun `apps no longer blocked have no limit, even one saved before`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.setAppLimit(VIDEO, AppLimit(45, 8))
            dataStore.removeDistractiveApp(VIDEO)

            assertEquals(emptyMap<String, AppLimit>(), dataStore.getAppLimits().first())
        }
    }

    @Test
    fun `unlocks are read back by app`() {
        runBlocking {
            dataStore.setAppUnlocks(VIDEO, Unlocks(day = 20_000, count = 2, allowedMinutes = 47))

            assertEquals(mapOf(VIDEO to Unlocks(20_000, 2, 47)), dataStore.getAppUnlocks().first())
        }
    }
}
