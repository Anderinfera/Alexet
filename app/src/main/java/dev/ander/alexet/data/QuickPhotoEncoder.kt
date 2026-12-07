package dev.ander.alexet.data

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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
 * encodes again. [clear] frees the pictures when quick edit closes (deferring recycle while any
 * concurrent probe is still compressing).
 */
class QuickPhotoEncoder internal constructor(
    private val renderPicture: (Context?, QuickEditSource, File?, QuickEditSettings) -> EncodableBitmap?,
    private val scalePicture: (EncodableBitmap, Int, Int) -> EncodableBitmap,
) {
    internal interface EncodableBitmap {
        val width: Int
        val height: Int
        val isRecycled: Boolean
        fun recycle()
        fun compress(format: Bitmap.CompressFormat, quality: Int, out: OutputStream): Boolean
    }

    private class AndroidEncodableBitmap(val bitmap: Bitmap) : EncodableBitmap {
        override val width: Int get() = bitmap.width
        override val height: Int get() = bitmap.height
        override val isRecycled: Boolean get() = bitmap.isRecycled
        override fun recycle() = bitmap.recycle()
        override fun compress(format: Bitmap.CompressFormat, quality: Int, out: OutputStream): Boolean =
            bitmap.compress(format, quality, out)
    }

    constructor() : this(
        renderPicture = { context, source, file, settings ->
            val ctx = requireNotNull(context)
            val decoded = ImageEditEngine.decodeForExport(ctx, file, source.media.uri)
            if (decoded == null) {
                null
            } else {
                // renderEdits takes the decoded picture over (frees it when it makes a new one).
                AndroidEncodableBitmap(ImageEditEngine.renderEdits(ctx, decoded, QuickEdit.photoEditState(source, settings)))
            }
        },
        scalePicture = { base, w, h ->
            val src = (base as AndroidEncodableBitmap).bitmap
            val created = Bitmap.createScaledBitmap(src, w, h, true)
            if (created === src) base else AndroidEncodableBitmap(created)
        },
    )

    private class SharedBitmap(val bitmap: EncodableBitmap) {
        var activeUsers = 0
        var retired = false

        fun acquire(): EncodableBitmap? {
            if (retired || bitmap.isRecycled) return null
            activeUsers++
            return bitmap
        }

        fun releaseAndTakeIfRecyclable(): EncodableBitmap? {
            activeUsers--
            return if (retired && activeUsers == 0) bitmap else null
        }

        fun retireAndTakeIfRecyclable(): EncodableBitmap? {
            retired = true
            return if (activeUsers == 0) bitmap else null
        }
    }

    private class EncodedEntry(val key: Any, val bytes: ByteArray)

    private val mutex = Mutex()
    private val stateLock = Any()
    private var generation = 0L
    private var renderedKey: Any? = null
    private var rendered: SharedBitmap? = null
    private var scaledKey: Float = 1f
    private var scaled: SharedBitmap? = null
    /**
     * Sizes already measured for [rendered]: "fit to size" tries settings that are then set, and
     * the slider comes back to qualities it passed. Cleared with the picture.
     */
    private val sizes = HashMap<Triple<Float, Int, String>, Long>()

    @Volatile private var lastEncoded: EncodedEntry? = null

    /** Returns the already-encoded bytes for [source]+[settings] if it was the last preview encoded. */
    fun cachedBytes(source: QuickEditSource, settings: QuickEditSettings): ByteArray? {
        val ext = QuickEdit.photoExtension(source.media, settings.quality)
        val key = listOf(renderedKeyOf(source, settings), settings.scale, settings.quality, ext)
        val entry = lastEncoded ?: return null
        return if (entry.key == key) entry.bytes else null
    }

    suspend fun bytes(
        context: Context,
        source: QuickEditSource,
        file: File?,
        settings: QuickEditSettings,
        retainBytes: Boolean = false,
    ): Long? = bytesInternal(context, source, file, settings, retainBytes)

    internal suspend fun bytesInternal(
        context: Context?,
        source: QuickEditSource,
        file: File?,
        settings: QuickEditSettings,
        retainBytes: Boolean = false,
    ): Long? =
        withContext(Dispatchers.IO) {
            try {
                ensureActive()
                val ext = QuickEdit.photoExtension(source.media, settings.quality)
                val rKey = renderedKeyOf(source, settings)
                val sizeKey = Triple(settings.scale, settings.quality, ext)
                val fullKey = if (retainBytes) listOf(rKey, settings.scale, settings.quality, ext) else null
                val acquired = mutex.withLock {
                    synchronized(stateLock) {
                        if (renderedKey == rKey) {
                            val cachedSize = sizes[sizeKey]
                            if (cachedSize != null && (!retainBytes || lastEncoded?.key == fullKey)) {
                                return@withContext cachedSize
                            }
                        }
                    }
                    val holder = pictureLocked(context, source, file, settings) ?: return@withContext null
                    synchronized(stateLock) {
                        val bmp = holder.acquire() ?: return@synchronized null
                        Triple(holder, bmp, generation)
                    }
                } ?: return@withContext null
                val (holder, picture, gen) = acquired
                try {
                    ensureActive()
                    // Compress outside the mutex so parallel trisection probes in QuickEdit.fitToSize run concurrently!
                    val format = formatFor(ext)
                    val count: Long
                    val encodedBytes: ByteArray?
                    if (retainBytes) {
                        val out = java.io.ByteArrayOutputStream(64 * 1024)
                        if (!picture.compress(format, settings.quality, out)) return@withContext null
                        count = out.size().toLong()
                        encodedBytes = if (count <= 16L * 1024L * 1024L) out.toByteArray() else null
                    } else {
                        // Zero-allocation size probe: counts compressed bytes without buffering up to 32 MB.
                        val counter = CountingStream()
                        if (!picture.compress(format, settings.quality, counter)) return@withContext null
                        count = counter.count
                        encodedBytes = null
                    }
                    synchronized(stateLock) {
                        if (generation == gen && renderedKey == rKey) {
                            sizes[sizeKey] = count
                            if (encodedBytes != null && fullKey != null) {
                                lastEncoded = EncodedEntry(fullKey, encodedBytes)
                            }
                        }
                    }
                    count
                } finally {
                    val toRecycle = synchronized(stateLock) { holder.releaseAndTakeIfRecyclable() }
                    if (toRecycle != null && !toRecycle.isRecycled) toRecycle.recycle()
                }
            } catch (_: OutOfMemoryError) {
                withContext(NonCancellable) {
                    mutex.withLock { clearLocked() }
                }
                null
            }
        }

    suspend fun clear() = mutex.withLock { clearLocked() }

    private fun renderedKeyOf(source: QuickEditSource, settings: QuickEditSettings): Any =
        listOf(source.media.id, source.media.dateModifiedMs, settings.rotation, settings.ratio, settings.panX, settings.panY)

    private fun pictureLocked(context: Context?, source: QuickEditSource, file: File?, settings: QuickEditSettings): SharedBitmap? {
        val key = renderedKeyOf(source, settings)
        var baseHolder = rendered?.takeIf { renderedKey == key && !it.retired && !it.bitmap.isRecycled }
        if (baseHolder == null) {
            clearLocked()
            val renderedBitmap = renderPicture(context, source, file, settings) ?: return null
            baseHolder = SharedBitmap(renderedBitmap)
            synchronized(stateLock) {
                rendered = baseHolder
                renderedKey = key
                generation++
            }
        }
        val base = baseHolder.bitmap
        if (settings.scale >= 0.999f) return baseHolder
        scaled?.takeIf { scaledKey == settings.scale && !it.retired && !it.bitmap.isRecycled }?.let { return it }
        val oldScaledToRecycle = synchronized(stateLock) {
            val s = scaled
            scaled = null
            if (s != null && s !== baseHolder) s.retireAndTakeIfRecyclable() else null
        }
        if (oldScaledToRecycle != null && !oldScaledToRecycle.isRecycled) oldScaledToRecycle.recycle()
        val w = (base.width * settings.scale).roundToInt().coerceAtLeast(1)
        val h = (base.height * settings.scale).roundToInt().coerceAtLeast(1)
        val created = scalePicture(base, w, h)
        val newScaled = if (created === base) baseHolder else SharedBitmap(created)
        scaled = newScaled
        scaledKey = settings.scale
        return newScaled
    }

    private fun clearLocked() {
        val toRecycle = ArrayList<EncodableBitmap>(2)
        synchronized(stateLock) {
            generation++
            val s = scaled
            val r = rendered
            if (s != null && s !== r) {
                s.retireAndTakeIfRecyclable()?.let(toRecycle::add)
            }
            if (r != null) {
                r.retireAndTakeIfRecyclable()?.let(toRecycle::add)
            }
            scaled = null
            rendered = null
            renderedKey = null
            sizes.clear()
            lastEncoded = null
        }
        for (bmp in toRecycle) {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }

    private class CountingStream : OutputStream() {
        var count = 0L
        override fun write(b: Int) {
            count++
        }

        override fun write(b: ByteArray) {
            count += b.size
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
