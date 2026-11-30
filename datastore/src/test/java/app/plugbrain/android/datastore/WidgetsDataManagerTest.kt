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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WidgetsDataManagerTest {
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
    fun `each widget keeps its own habit`() {
        runBlocking {
            dataStore.setWidgetHabit(7, "loop:📿 أستغفر الله العظيم")
            dataStore.setWidgetHabit(9, "loop:الظهر")
            dataStore.setWidgetHabit(9, "loop:العصر")

            assertEquals(mapOf(7 to "loop:📿 أستغفر الله العظيم", 9 to "loop:العصر"), dataStore.getWidgetHabits().first())
        }
    }

    @Test
    fun `removed widgets are forgotten`() {
        runBlocking {
            dataStore.setWidgetHabit(7, "loop:الظهر")
            dataStore.setWidgetHabit(9, "loop:العصر")
            dataStore.setHabitProgress("loop:الظهر", 20_000, 4)

            dataStore.removeWidgetHabits(listOf(7))

            assertEquals(mapOf(9 to "loop:العصر"), dataStore.getWidgetHabits().first())
            assertEquals(mapOf("loop:الظهر" to 4), dataStore.getHabitProgress(20_000).first())
        }
    }
}
