package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.plugbrain.android.blocking.AppLimit
import app.plugbrain.android.blocking.DayLocked
import app.plugbrain.android.blocking.Unlocks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalTime

private const val VIDEO = "com.example.video"
private const val SOCIAL = "com.example.social"
private const val TODAY = 20_000L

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
    fun `blocked apps without a limit of their own get the default`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)

            assertEquals(mapOf(VIDEO to DayLocked(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES))), dataStore.getAppLimits().first())
        }
    }

    @Test
    fun `limits saved with minutes per unlock by an older version still read`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.edit { it[stringPreferencesKey("app_limit_$VIDEO")] = "45:8" }

            assertEquals(DayLocked(AppLimit(45)), dataStore.getAppLimits().first()[VIDEO])
        }
    }

    @Test
    fun `a new limit waits for tomorrow, however often it's changed today`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.setAppLimit(VIDEO, AppLimit(60), TODAY)
            dataStore.setAppLimit(VIDEO, AppLimit(0), TODAY)

            val limit = dataStore.getAppLimits().first().getValue(VIDEO)
            assertEquals(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES), limit.on(TODAY))
            assertEquals(AppLimit(0), limit.on(TODAY + 1))
        }
    }

    @Test
    fun `the day start waits for tomorrow too, and is midnight until set`() {
        runBlocking {
            assertEquals(DayLocked(LocalTime.MIDNIGHT), dataStore.getDayStart().first())

            dataStore.setDayStart(LocalTime.of(4, 0), TODAY)

            val dayStart = dataStore.getDayStart().first()
            assertEquals(LocalTime.MIDNIGHT, dayStart.on(TODAY))
            assertEquals(LocalTime.of(4, 0), dayStart.on(TODAY + 1))
        }
    }

    @Test
    fun `habits fill today's time bank and spending empties it`() {
        runBlocking {
            dataStore.depositToTimeBank(TODAY, 10)
            dataStore.depositToTimeBank(TODAY, 15)

            assertTrue(dataStore.withdrawFromTimeBank(TODAY, 20))
            assertFalse(dataStore.withdrawFromTimeBank(TODAY, 6))
            assertEquals(5, dataStore.getTimeBank().first()?.balance(TODAY))
        }
    }

    @Test
    fun `yesterday's time bank can't be spent today`() {
        runBlocking {
            dataStore.depositToTimeBank(TODAY - 1, 30)

            assertFalse(dataStore.withdrawFromTimeBank(TODAY, 5))
            assertEquals(0, dataStore.getTimeBank().first()?.balance(TODAY))
        }
    }

    @Test
    fun `a limit set for an app is read back for that app only`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.addDistractiveApp(SOCIAL)
            dataStore.setAppLimit(VIDEO, AppLimit(dailyLimitMinutes = 45), TODAY)

            val limits = dataStore.getAppLimits().first()
            assertEquals(AppLimit(45), limits[VIDEO]?.on(TODAY + 1))
            assertEquals(AppLimit(DEFAULT_DAILY_LIMIT_MINUTES), limits[SOCIAL]?.on(TODAY + 1))
        }
    }

    @Test
    fun `apps no longer blocked have no limit, even one saved before`() {
        runBlocking {
            dataStore.addDistractiveApp(VIDEO)
            dataStore.setAppLimit(VIDEO, AppLimit(45), TODAY)
            dataStore.removeDistractiveApp(VIDEO)

            assertEquals(emptyMap<String, DayLocked<AppLimit>>(), dataStore.getAppLimits().first())
        }
    }

    @Test
    fun `taking back minutes already spent leaves the bank owing them`() {
        runBlocking {
            dataStore.depositToTimeBank(TODAY, 25)
            assertTrue(dataStore.withdrawFromTimeBank(TODAY, 20))

            dataStore.takeBackFromTimeBank(TODAY, 15)

            assertEquals(-10, dataStore.getTimeBank().first()?.balance(TODAY))
            assertFalse(dataStore.withdrawFromTimeBank(TODAY, 1))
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
