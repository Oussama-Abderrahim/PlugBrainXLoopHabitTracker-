package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import app.plugbrain.android.datastore.model.ReminderAlert
import app.plugbrain.android.datastore.model.ReminderLog
import app.plugbrain.android.datastore.model.ReminderSettings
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

class RemindersDataManagerTest {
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
    fun `reminders are off until turned on`() {
        runBlocking {
            assertEquals(ReminderSettings(), dataStore.getReminderSettings().first())
            assertFalse(dataStore.getReminderSettings().first().isOn)
        }
    }

    @Test
    fun `settings are saved as set, the check-in turned off too`() {
        runBlocking {
            val settings =
                ReminderSettings(
                    isOn = true,
                    checkIn = null,
                    beforeWindowEnds = false,
                    whenSlipping = true,
                    quietFrom = LocalTime.of(0, 30),
                    quietUntil = LocalTime.of(6, 0),
                    perDay = 3,
                    mutedTags = setOf("Prayers"),
                )

            dataStore.setReminderSettings(settings)

            assertEquals(settings, dataStore.getReminderSettings().first())
        }
    }

    @Test
    fun `the log keeps mutes and alerts by habit, whatever their ids`() {
        runBlocking {
            val log =
                ReminderLog(
                    day = 20_000,
                    posted = 1,
                    handled = setOf("check_in", "window:loop:الضحى"),
                    mutedUntil = mapOf("loop:📿 سبحان الله وبحمده" to 20_006L),
                    alerts = mapOf("loop:الورد الأول" to ReminderAlert(19_999, "SLIPPING")),
                )

            dataStore.updateReminderLog { log }

            assertEquals(log, dataStore.getReminderLog().first())
        }
    }

    @Test
    fun `a mute taken off is forgotten`() {
        runBlocking {
            dataStore.updateReminderLog { it.copy(mutedUntil = mapOf("loop:a" to 5L, "loop:b" to 6L)) }

            dataStore.updateReminderLog { it.copy(mutedUntil = it.mutedUntil - "loop:a") }

            assertEquals(mapOf("loop:b" to 6L), dataStore.getReminderLog().first().mutedUntil)
        }
    }

    @Test
    fun `a new day starts with nothing posted, and mutes last through their last day`() {
        val log = ReminderLog(day = 10, posted = 2, handled = setOf("check_in"), mutedUntil = mapOf("loop:a" to 12L))

        assertEquals(log, log.on(10))
        assertEquals(ReminderLog(day = 11, mutedUntil = mapOf("loop:a" to 12L)), log.on(11))
        assertTrue(log.isMuted("loop:a", 12))
        assertFalse(log.isMuted("loop:a", 13))
        assertFalse(log.isMuted("loop:b", 10))
    }
}
