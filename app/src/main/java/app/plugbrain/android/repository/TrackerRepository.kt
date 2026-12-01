package app.plugbrain.android.repository

import app.plugbrain.android.habits.tracker.Tracker
import app.plugbrain.android.habits.tracker.TrackerCodec
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * The habit tracker, kept in memory and saved to [file] after every change. There is one for the
 * whole app, so the habit gate and the Habits tab always see the same check marks.
 */
class TrackerRepository(
  private val file: File,
  private val io: CoroutineDispatcher = Dispatchers.IO,
  private val starter: Tracker = Tracker(),
) {
  private val mutex = Mutex()
  private val state = MutableStateFlow<Tracker?>(null)

  /** The tracker, read from its file the first time, then again after every change. */
  val tracker: Flow<Tracker> = state.onStart { current() }.filterNotNull()

  suspend fun current(): Tracker = mutex.withLock { loaded() }

  /** Applies [change] and saves the result. */
  suspend fun update(change: (Tracker) -> Tracker) {
    mutex.withLock {
      val before = loaded()
      val after = change(before)
      if (after != before) {
        save(after)
        state.value = after
      }
    }
  }

  private suspend fun loaded(): Tracker = state.value ?: withContext(io) { read() }.also { state.value = it }

  private fun read(): Tracker {
    if (!file.exists()) return starter
    return try {
      TrackerCodec.decode(file.readText())
    } catch (e: IllegalArgumentException) {
      // Kept aside rather than overwritten by the next save, so nothing is lost for good.
      Timber.w(e, "Unreadable tracker file, moved to %s", BROKEN_SUFFIX)
      file.renameTo(File(file.path + BROKEN_SUFFIX))
      Tracker()
    }
  }

  // Written next to the file first, so a crash mid-write never leaves half a tracker.
  private suspend fun save(tracker: Tracker) {
    withContext(io) {
      val temporary = File(file.path + TEMPORARY_SUFFIX)
      temporary.writeText(TrackerCodec.encode(tracker))
      if (!temporary.renameTo(file)) {
        file.delete()
        temporary.renameTo(file)
      }
    }
  }

  private companion object {
    const val TEMPORARY_SUFFIX = ".tmp"
    const val BROKEN_SUFFIX = ".broken"
  }
}
