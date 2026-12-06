package dev.ander.alexet.data

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Size of a quick-edited photo, found by encoding it in memory as it would be saved (exact, not
 * a guess). The turned and cropped picture is kept between calls: moving the quality slider only
 * encodes again. One encode at a time; [clear] frees the pictures when quick edit closes.
 */
class QuickPhotoEncoder {
    private val mutex = Mutex()
    private var renderedKey: Any? = null
    private var rendered: Bitmap? = null
    private var scaledKey: Float = 1f
    private var scaled: Bitmap? = null
    /**
     * Sizes already measured for [rendered]: "fit to size" tries settings that are then set, and
     * the slider comes back to qualities it passed. Cleared with the picture.
     */
    private val sizes = java.util.concurrent.ConcurrentHashMap<Triple<Float, Int, String>, Long>()

    @Volatile private var lastEncodedKey: Any? = null
    @Volatile private var lastEncodedBytes: ByteArray? = null

    /** Returns the already-encoded bytes for [source]+[settings] if it was the last preview encoded. */
    fun cachedBytes(source: QuickEditSource, settings: QuickEditSettings): ByteArray? {
        val ext = QuickEdit.photoExtension(source.media, settings.quality)
        val key = listOf(renderedKeyOf(source, settings), settings.scale, settings.quality, ext)
        return if (lastEncodedKey == key) lastEncodedBytes else null
    }

    suspend fun bytes(context: Context, source: QuickEditSource, file: File?, settings: QuickEditSettings): Long? =
        withContext(Dispatchers.IO) {
            try {
                ensureActive()
                val ext = QuickEdit.photoExtension(source.media, settings.quality)
                val rKey = renderedKeyOf(source, settings)
                val sizeKey = Triple(settings.scale, settings.quality, ext)
                val picture = mutex.withLock {
                    if (renderedKey == rKey) sizes[sizeKey]?.let { return@withContext it }
                    picture(context, source, file, settings)
                } ?: return@withContext null
                ensureActive()
                // Compress outside the mutex so parallel trisection probes in QuickEdit.fitToSize run concurrently!
                val format = formatFor(ext)
                val out = java.io.ByteArrayOutputStream(64 * 1024)
                if (!picture.compress(format, settings.quality, out)) return@withContext null
                val count = out.size().toLong()
                sizes[sizeKey] = count
                if (count <= 16L * 1024L * 1024L) {
                    lastEncodedKey = listOf(rKey, settings.scale, settings.quality, ext)
                    lastEncodedBytes = out.toByteArray()
                }
                count
            } catch (_: OutOfMemoryError) {
                mutex.withLock { clearLocked() }
                null
            }
        }

    suspend fun clear() = mutex.withLock { clearLocked() }

    private fun renderedKeyOf(source: QuickEditSource, settings: QuickEditSettings): Any =
        listOf(source.media.id, source.media.dateModifiedMs, settings.rotation, settings.ratio, settings.panX, settings.panY)

    private fun picture(context: Context, source: QuickEditSource, file: File?, settings: QuickEditSettings): Bitmap? {
        val key = renderedKeyOf(source, settings)
        var base = rendered?.takeIf { renderedKey == key && !it.isRecycled }
        if (base == null) {
            clearLocked()
            val decoded = ImageEditEngine.decodeForExport(context, file, source.media.uri) ?: return null
            // renderEdits takes the decoded picture over (frees it when it makes a new one).
            base = ImageEditEngine.renderEdits(context, decoded, QuickEdit.photoEditState(source, settings))
            rendered = base
            renderedKey = key
        }
        if (settings.scale >= 0.999f) return base
        scaled?.takeIf { scaledKey == settings.scale && !it.isRecycled }?.let { return it }
        scaled?.takeIf { it !== base }?.recycle()
        val w = (base.width * settings.scale).roundToInt().coerceAtLeast(1)
        val h = (base.height * settings.scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(base, w, h, true).also {
            scaled = it
            scaledKey = settings.scale
        }
    }

    private fun clearLocked() {
        scaled?.takeIf { it !== rendered }?.recycle()
        rendered?.recycle()
        scaled = null
        rendered = null
        renderedKey = null
        sizes.clear()
        lastEncodedKey = null
        lastEncodedBytes = null
    }

    private class CountingStream : OutputStream() {
        var count = 0L
        override fun write(b: Int) {
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            count += len
        }
    }

    companion object {
        fun formatFor(ext: String): Bitmap.CompressFormat = when (ext) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
    }
}
