package app.plugbrain.android.ui.boss

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * The pictures the player gives the bosses, kept on the phone only: the art is the games', so it
 * never goes in the repo or the export. Each is cropped square and kept as a [SIZE] px WebP, about
 * 20 to 35 KB.
 */
class BossPictures(
  private val context: Context,
  private val io: CoroutineDispatcher = Dispatchers.IO,
) {
  private val version = MutableStateFlow(0)

  /** Goes up with every picture saved or removed, for screens to load them again. */
  val changes: StateFlow<Int> = version

  /** [bossId]'s picture, or null when it has none. */
  suspend fun load(bossId: String): ImageBitmap? = withContext(io) {
    file(bossId).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() }
  }

  /** Makes the picture at [uri] [bossId]'s. @return false when it couldn't be read. */
  suspend fun save(bossId: String, uri: Uri): Boolean = withContext(io) {
    try {
      val source = ImageDecoder.createSource(context.contentResolver, uri)
      val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        // Big enough for SIZE, small enough not to hold a whole camera photo in memory.
        decoder.setTargetSampleSize((minOf(info.size.width, info.size.height) / SIZE).coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
      }
      val side = minOf(decoded.width, decoded.height)
      val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
      val scaled = square.scale(SIZE, SIZE)
      file(bossId).outputStream().use { scaled.compress(webp(), QUALITY, it) }
      version.value++
      true
    } catch (e: IOException) {
      Timber.w(e, "Couldn't read the picture for $bossId")
      false
    }
  }

  private fun file(bossId: String): File = File(File(context.filesDir, DIRECTORY).apply { mkdirs() }, "$bossId.webp")

  @Suppress("DEPRECATION") // WEBP is the only WebP before Android 11.
  private fun webp(): Bitmap.CompressFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP

  private companion object {
    const val DIRECTORY = "bosses"
    const val SIZE = 384
    const val QUALITY = 80
  }
}
