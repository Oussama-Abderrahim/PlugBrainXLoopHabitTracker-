package app.plugbrain.android.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val TODAY = 20_000L

class HabitsDataManagerTest {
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
    fun `no habit is started on a fresh install`() {
        runBlocking {
            assertEquals(emptyMap<String, Int>(), dataStore.getHabitProgress(TODAY).first())
            assertNull(dataStore.getLastHabitId().first())
        }
    }

    @Test
    fun `progress is read back by habit for the same day`() {
        runBlocking {
            dataStore.setHabitProgress("istighfar", TODAY, 60)
            dataStore.setHabitProgress("loop:الفجر", TODAY, 1)

            assertEquals(mapOf("istighfar" to 60, "loop:الفجر" to 1), dataStore.getHabitProgress(TODAY).first())
        }
    }

    @Test
    fun `progress starts over the next day`() {
        runBlocking {
            dataStore.setHabitProgress("istighfar", TODAY, 60)

            assertEquals(emptyMap<String, Int>(), dataStore.getHabitProgress(TODAY + 1).first())
        }
    }

    @Test
    fun `the last habit is remembered`() {
        runBlocking {
            dataStore.setLastHabitId("istighfar")

            assertEquals("istighfar", dataStore.getLastHabitId().first())
        }
    }
}
