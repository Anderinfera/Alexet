package dev.ander.alexet.ui.components

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import dev.ander.alexet.data.DownloadsWatchLogic
import dev.ander.alexet.data.SecureFolderManager
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

@androidx.compose.runtime.Immutable
data class MediaThumb(
    val uri: Uri,
    val id: Long,
    val isVideo: Boolean,
    val path: String? = null,
    val generation: Int = 0,
    /** Upper bound of the decoded size: grid tiles stay small, the viewer asks for more. */
    val maxPx: Int = 512,
    /** High-resolution thumbnails: decoded from the file, MediaStore's small JPEG only as a fallback. */
    val highRes: Boolean = false,
    /** Skip MediaStore's cached thumbnail and decode from the file first (e.g. pull-to-refresh). */
    val skipStore: Boolean = false,
)

internal fun isEncryptedThumbPath(path: String?, uriPath: String?): Boolean =
    path?.endsWith(SecureFolderManager.ENC_EXTENSION, ignoreCase = true) == true ||
        uriPath?.endsWith(SecureFolderManager.ENC_EXTENSION, ignoreCase = true) == true

internal fun MediaThumb.isEncryptedFile(): Boolean = isEncryptedThumbPath(path, uri.path)

/**
 * Durations read while making video thumbnails, for files MediaStore could not parse
 * (see [dev.ander.alexet.data.Mp4MetaRepair]): the tile can still show the length.
 */
object VideoDurationCache {
    private val durations = java.util.concurrent.ConcurrentHashMap<Long, Long>()

    fun get(id: Long): Long = durations[id] ?: 0L

    /** Ids were reassigned (MediaStore database replaced). */
    fun clear() = durations.clear()

    internal fun record(id: Long, retriever: MediaMetadataRetriever) {
        if (durations.containsKey(id)) return
        val ms = runCatching {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        }.getOrNull() ?: return
        if (ms > 0L) durations[id] = ms
    }
}

class MediaStoreThumbnailFetcher(
    private val data: MediaThumb,
    private val options: Options,
    private val imageLoader: ImageLoader,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val requested = maxOf(
            options.size.width.pxOrElse { 256 },
            options.size.height.pxOrElse { 256 },
        ).coerceIn(96, data.maxPx.coerceAtLeast(96))
        if (data.generation > 0) ThumbnailCache.recordGeneration(data.generation)
        options.diskCacheKey?.let(ThumbnailCache::recordKey)
        // Thumbnails are kept on disk: the next start reads the finished picture instead of
        // decoding the original again (one Alexet made) or asking MediaStore for it (its own
        // thumbnail, kept byte for byte). Never for private files (their pictures must not be
        // written anywhere).
        val encrypted = data.isEncryptedFile()
        val diskKey = options.diskCacheKey?.takeIf { !encrypted }
        val cache = if (diskKey != null) imageLoader.diskCache else null
        if (cache != null && diskKey != null && options.diskCachePolicy.readEnabled) {
            val cached = storeDecodeSemaphore.withPermit {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                withContext(Dispatchers.IO) { ThumbDiskCache.read(cache, diskKey, data.isVideo, requested) }
            }
            if (cached != null) return result(cached)
        }
        val fetchEpoch = ThumbDiskCache.currentEpoch()
        val signal = android.os.CancellationSignal()
        val loaded = try {
            coroutineScope {
                val job = coroutineContext.job
                job.invokeOnCompletion { if (job.isCancelled) signal.cancel() }
                withContext(Dispatchers.IO) {
                    // MediaStore thumbnails are small: the viewer and explicit refreshes go to the file directly.
                    loadThumbnail(
                        options.context,
                        data,
                        requested,
                        signal,
                        skipStoreThumb = data.highRes || data.skipStore || requested > 512,
                    )
                }
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        } ?: return null
        if (!encrypted && loaded.cacheable && cache != null && diskKey != null && options.diskCachePolicy.writeEnabled) {
            when {
                loaded.madeHere -> ThumbDiskCache.write(cache, diskKey, loaded.bitmap, fetchEpoch)
                loaded.storeRaw != null -> ThumbDiskCache.writeStore(cache, diskKey, loaded.storeRaw, fetchEpoch)
            }
        }
        return result(loaded.bitmap)
    }

    private fun result(bitmap: Bitmap) = ImageFetchResult(
        image = bitmap.asImage(),
        // The thumbnail's size is chosen here: Coil must not drop a smaller one (video, PDF) from
        // its memory cache and load it again whenever a tile restarts its request.
        isSampled = false,
        dataSource = DataSource.DISK,
    )

    class Factory : Fetcher.Factory<MediaThumb> {
        override fun create(
            data: MediaThumb,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = MediaStoreThumbnailFetcher(data, options, imageLoader)
    }
}

/**
 * A thumbnail and whether Alexet made it itself (from the file or a frame), not MediaStore; for
 * MediaStore's, the file it came from ([storeRaw], when read so).
 */
private class LoadedThumb(
    val bitmap: Bitmap,
    val madeHere: Boolean,
    val storeRaw: StoreRaw? = null,
    /**
     * False when the next try may give another picture (MediaStore too slow this time, a video's
     * plain frame when its cover could not be read): shown, but not kept.
     */
    val cacheable: Boolean = true,
)

/** MediaStore's thumbnail file as it gave it, and the turn it asked for. */
internal class StoreRaw(val bytes: ByteArray, val orientation: Int)

private class StoreLoaded(val bitmap: Bitmap, val raw: StoreRaw?)

/** ContentResolver's (hidden) extra with the turn a thumbnail still needs. */
private const val EXTRA_ORIENTATION = "android.content.extra.ORIENTATION"

/**
 * MediaStore's thumbnail decoded as ContentResolver.loadThumbnail decodes it (software bitmap,
 * shrunk by a whole factor to [sizePx], turned by its orientation): the same picture, whether its
 * file came from MediaStore now or from the disk cache.
 */
@androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
private fun decodeStoreThumb(
    raw: StoreRaw,
    sizePx: Int,
    isVideo: Boolean,
    allowHardware: Boolean = false,
): Bitmap? {
    val useHardware = allowHardware && raw.orientation == 0
    val decoded = runCatching {
        android.graphics.ImageDecoder.decodeBitmap(
            android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(raw.bytes)),
        ) { decoder, info, _ ->
            decoder.allocator = if (useHardware) {
                android.graphics.ImageDecoder.ALLOCATOR_HARDWARE
            } else {
                android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
            // Photos: 2 bytes a pixel instead of 4 for these opaque JPEGs, as the thumbnails decoded
            // from files already are (RGB_565): twice as many fit in the memory cache. Video frames
            // (often dark gradients) stay in full colour, as their kept thumbnails do.
            if (!isVideo) decoder.memorySizePolicy = android.graphics.ImageDecoder.MEMORY_POLICY_LOW_RAM
            val sample = maxOf(info.size.width / sizePx, info.size.height / sizePx)
            if (sample > 1) decoder.setTargetSampleSize(sample)
        }
    }.getOrNull() ?: return null
    if (raw.orientation == 0) return decoded
    val m = android.graphics.Matrix().apply {
        setRotate(raw.orientation.toFloat(), decoded.width / 2f, decoded.height / 2f)
    }
    val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, false)
    if (rotated !== decoded) decoded.recycle()
    return rotated
}

/**
 * Thumbnails kept in Coil's disk cache (same keys, size limit and clearing as the rest of it):
 * - one Alexet decoded itself, losslessly (WebP lossless, PNG before Android 11): the same
 *   pixels come back, with a small decode instead of the original's full one (a 12 MP JPEG, a
 *   video's cover);
 * - MediaStore's, its file byte for byte (decoded as before): no call to MediaStore.
 * Written on a background thread after the tile already shows the picture. The metadata file
 * tells the kinds apart.
 */
internal object ThumbDiskCache {
    private const val KIND_STORE = "store"
    /** A picture Alexet made, kept losslessly (the same pixels come back). */
    private const val KIND_MADE = "lossless"
    private const val THUMB_WEBP_EFFORT = 25
    private const val MAX_QUEUED_WRITES = 32
    private const val MAX_INVALIDATED_PREFIXES = 1024
    private val pendingKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val writeEpoch = java.util.concurrent.atomic.AtomicLong(0L)
    private val commitLock = Any()
    private val invalidatedPrefixes = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > MAX_INVALIDATED_PREFIXES
    }
    private val writer = java.util.concurrent.ThreadPoolExecutor(
        1,
        1,
        0L,
        java.util.concurrent.TimeUnit.MILLISECONDS,
        java.util.concurrent.ArrayBlockingQueue(MAX_QUEUED_WRITES),
        { r ->
            Thread({
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
                r.run()
            }, "alexet-thumb-store").apply { isDaemon = true }
        },
        java.util.concurrent.ThreadPoolExecutor.AbortPolicy(),
    )

    fun currentEpoch(): Long = writeEpoch.get()

    internal fun keyPrefix(key: String): String? {
        val d1 = key.indexOf('-')
        if (d1 < 0 || d1 + 1 >= key.length) return null
        val searchFrom = if (key[d1 + 1] == '-') d1 + 2 else d1 + 1
        val d2 = key.indexOf('-', searchFrom)
        return if (d2 > searchFrom) key.substring(0, d2 + 1) else null
    }

    private fun isInvalidatedLocked(key: String, epoch: Long): Boolean {
        if (invalidatedPrefixes.isEmpty()) return false
        val exact = invalidatedPrefixes[key]
        if (exact != null && epoch < exact) return true
        val prefix = keyPrefix(key) ?: return false
        val at = invalidatedPrefixes[prefix] ?: return false
        return epoch < at
    }

    internal fun isInvalidated(key: String, epoch: Long): Boolean =
        synchronized(commitLock) { isInvalidatedLocked(key, epoch) }

    fun invalidateAndRemove(disk: coil3.disk.DiskCache?, prefixes: Collection<String>, keys: Collection<String>) {
        synchronized(commitLock) {
            val epoch = writeEpoch.incrementAndGet()
            for (prefix in prefixes) {
                invalidatedPrefixes[prefix] = epoch
            }
            if (disk != null) {
                for (key in keys) {
                    runCatching { disk.remove(key) }
                }
            }
        }
    }

    internal fun clearInvalidationsForTests() = synchronized(commitLock) {
        invalidatedPrefixes.clear()
    }

    fun read(cache: coil3.disk.DiskCache, key: String, isVideo: Boolean, sizePx: Int): Bitmap? {
        val snapshot = runCatching { cache.openSnapshot(key) }.getOrNull() ?: return null
        val bitmap = snapshot.use {
            val kind = runCatching { File(it.metadata.toString()).readText() }.getOrNull().orEmpty()
            val dataFile = File(it.data.toString())
            if (kind.startsWith(KIND_STORE)) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@use null
                val orientation = kind.substringAfter(' ', "0").trim().toIntOrNull() ?: 0
                if (orientation == 0) {
                    // Decode straight from the disk-cache file into a GPU HARDWARE bitmap (zero ByteArray copy, zero RenderThread upload stall).
                    runCatching {
                        android.graphics.ImageDecoder.decodeBitmap(
                            android.graphics.ImageDecoder.createSource(dataFile),
                        ) { decoder, info, _ ->
                            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_HARDWARE
                            if (!isVideo) decoder.memorySizePolicy = android.graphics.ImageDecoder.MEMORY_POLICY_LOW_RAM
                            val sample = maxOf(info.size.width / sizePx, info.size.height / sizePx)
                            if (sample > 1) decoder.setTargetSampleSize(sample)
                        }
                    }.getOrNull()
                } else {
                    runCatching { decodeStoreThumb(StoreRaw(dataFile.readBytes(), orientation), sizePx, isVideo, allowHardware = false) }.getOrNull()
                }
            } else if (kind.startsWith(KIND_MADE)) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    runCatching {
                        android.graphics.ImageDecoder.decodeBitmap(
                            android.graphics.ImageDecoder.createSource(dataFile),
                        ) { decoder, _, _ ->
                            decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_HARDWARE
                            if (!isVideo) decoder.memorySizePolicy = android.graphics.ImageDecoder.MEMORY_POLICY_LOW_RAM
                        }
                    }.getOrNull()
                } else {
                    val opts = BitmapFactory.Options().apply {
                        inPreferredConfig = if (isVideo) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
                        inDither = false
                    }
                    runCatching { BitmapFactory.decodeFile(dataFile.path, opts) }.getOrNull()
                }
            } else {
                // Kept by an earlier version (lossy): made again.
                null
            }
        }
        // Unreadable (cut short, or not ours): made again next time.
        if (bitmap == null) runCatching { cache.remove(key) } else ThumbnailCache.recordKey(key)
        return bitmap
    }

    fun write(cache: coil3.disk.DiskCache, key: String, bitmap: Bitmap, epoch: Long = currentEpoch()) {
        if (isInvalidated(key, epoch)) return
        if (!pendingKeys.add(key)) return
        try {
            writer.execute {
                try {
                    if (bitmap.isRecycled || isInvalidated(key, epoch)) return@execute
                    val editor = runCatching { cache.openEditor(key) }.getOrNull() ?: return@execute
                    val ok = runCatching {
                        File(editor.metadata.toString()).writeText(KIND_MADE)
                        java.io.FileOutputStream(editor.data.toString()).use { out ->
                            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                Bitmap.CompressFormat.WEBP_LOSSLESS
                            } else {
                                Bitmap.CompressFormat.PNG
                            }
                            // Lossless either way (the same pixels come back): for WebP the number is only the
                            // effort, and 100 (the slowest) took hundreds of ms per picture on older phones
                            // for a slightly smaller file. PNG ignores it.
                            bitmap.compress(format, THUMB_WEBP_EFFORT, out)
                        }
                    }.getOrDefault(false)
                    synchronized(commitLock) {
                        runCatching {
                            if (ok && !isInvalidatedLocked(key, epoch)) {
                                editor.commit()
                                ThumbnailCache.recordKey(key)
                            } else {
                                editor.abort()
                            }
                        }
                    }
                } finally {
                    pendingKeys.remove(key)
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            pendingKeys.remove(key)
        }
    }

    fun writeStore(cache: coil3.disk.DiskCache, key: String, raw: StoreRaw, epoch: Long = currentEpoch()) {
        if (isInvalidated(key, epoch)) return
        if (!pendingKeys.add(key)) return
        try {
            writer.execute {
                try {
                    if (isInvalidated(key, epoch)) return@execute
                    val editor = runCatching { cache.openEditor(key) }.getOrNull() ?: return@execute
                    val ok = runCatching {
                        File(editor.metadata.toString()).writeText("$KIND_STORE ${raw.orientation}")
                        File(editor.data.toString()).writeBytes(raw.bytes)
                        true
                    }.getOrDefault(false)
                    synchronized(commitLock) {
                        runCatching {
                            if (ok && !isInvalidatedLocked(key, epoch)) {
                                editor.commit()
                                ThumbnailCache.recordKey(key)
                            } else {
                                editor.abort()
                            }
                        }
                    }
                } finally {
                    pendingKeys.remove(key)
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            pendingKeys.remove(key)
        }
    }
}

private suspend fun loadThumbnail(
    context: Context,
    data: MediaThumb,
    sizePx: Int,
    signal: android.os.CancellationSignal? = null,
    skipStoreThumb: Boolean = false,
): LoadedThumb? {
    if (data.isEncryptedFile()) {
        val encPath = data.path ?: data.uri.takeIf { it.scheme == "file" }?.path
        val file = encPath?.let(::File)
        if (file != null && file.exists()) {
            if (signal?.isCanceled == true) return null
            // Each private tile decrypts its whole file: a few at a time, or a fast fling allocates
            // dozens of full-size copies at once.
            // Suspends (no IO thread held) until a permit comes; a tile scrolled away is cancelled
            // and leaves the queue.
            val waitFrom = android.os.SystemClock.elapsedRealtime()
            encryptedDecodeSemaphore.acquire()
            val startedAt = android.os.SystemClock.elapsedRealtime()
            try {
                if (signal?.isCanceled == true) return null
                if (data.isVideo) {
                    if (file.length() <= 48L * 1024L * 1024L) {
                        val key = SecureFolderManager.getActiveKeyForFile(file)
                        if (key != null) {
                            // Chunked files are decrypted only where the retriever reads.
                            val reader = runCatching { dev.ander.alexet.data.EncryptedFormat.openRandomAccess(file, key, cachedChunks = 2) }.getOrNull()
                            if (reader != null) {
                                val bmp = videoFrameFromEncrypted(reader, sizePx, data.id)
                                if (bmp != null) return LoadedThumb(bmp, madeHere = false)
                            } else {
                                val bytes = dev.ander.alexet.data.SecureRamCache.getOrDecrypt(file, key, cache = false)
                                if (bytes != null) {
                                    val bmp = try {
                                        videoFrameFromBytes(bytes, sizePx, data.id)
                                    } finally {
                                        java.util.Arrays.fill(bytes, 0.toByte())
                                    }
                                    if (bmp != null) return LoadedThumb(bmp, madeHere = false)
                                }
                            }
                        }
                    }
                } else {
                    val bmp = decodeSampledEncryptedFile(file, sizePx)
                    if (bmp != null) return LoadedThumb(bmp, madeHere = false)
                }
            } finally {
                encryptedDecodeSemaphore.release()
                dev.ander.alexet.data.AppLog.event("Secure") {
                    "thumbnail ${file.name}: waited ${startedAt - waitFrom} ms, decrypt + decode " +
                        "${android.os.SystemClock.elapsedRealtime() - startedAt} ms"
                }
            }
        }
        return null
    }
    val resolver = context.contentResolver
    var storeRaw: StoreRaw? = null
    // MediaStore too slow this time: what is shown instead may differ from what it gives next
    // time, so it is not kept. (A file MediaStore has no thumbnail for gets the same every time.)
    var storeTimedOut = false
    val storeThumb: suspend () -> Bitmap? = {
        storeDecodeSemaphore.withPermit {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            loadStoreThumbnailBounded(resolver, data.uri, data.id, data.isVideo, sizePx, signal) { storeTimedOut = true }
                ?.let { loaded -> storeRaw = loaded.raw; loaded.bitmap }
        }
    }
    var videoFallback = false
    val fileBitmap: suspend () -> Bitmap? = {
        data.path?.let { path ->
            val f = java.io.File(path)
            if (f.exists()) {
                if (data.isVideo) {
                    videoFrameFromFile(context, path, sizePx, data.id, signal) { videoFallback = true }
                } else {
                    // BitmapFactory ignores EXIF orientation (MediaStore thumbnails don't).
                    decodeSampledFromFile(f, sizePx)?.let { orientByExif(it) { android.media.ExifInterface(path) } }
                }
            } else null
        }
    }
    val decoded: suspend () -> Bitmap? = {
        if (data.isVideo) {
            videoFrame(context, data.uri, sizePx, data.id) { videoFallback = true }
        } else {
            decodeSampled(resolver, data.uri, sizePx)?.let { bmp ->
                orientByExif(bmp) { resolver.openInputStream(data.uri)?.use { android.media.ExifInterface(it) } }
            }
        }
    }

    // A big PNG's system thumbnail has its thin lines broken into dots: made here instead.
    val smoothFirst = !skipStoreThumb && !data.isVideo && data.path?.let { needsSmoothThumb(it, sizePx) } == true
    val order = if (skipStoreThumb || smoothFirst) {
        listOf("file" to fileBitmap, "uri" to decoded, "mediastore" to storeThumb)
    } else {
        listOf("mediastore" to storeThumb, "file" to fileBitmap, "uri" to decoded)
    }
    val failed = ArrayList<String>(3)
    for ((source, load) in order) {
        if (signal?.isCanceled == true) return null
        val bitmap = load()
        if (bitmap != null) {
            if (failed.isNotEmpty()) {
                dev.ander.alexet.data.AppLog.event("Thumb") { "id=${data.id} from $source after failing ${failed.joinToString()} (${data.path})" }
            }
            val cacheable = !storeTimedOut && !videoFallback
            return if (source == "mediastore") LoadedThumb(bitmap, madeHere = false, storeRaw = storeRaw, cacheable = cacheable)
            else LoadedThumb(bitmap, madeHere = true, cacheable = cacheable)
        }
        if (signal?.isCanceled == true) return null
        failed += source
    }
    dev.ander.alexet.data.AppLog.event("Thumb") { "id=${data.id} no thumbnail, failed ${failed.joinToString()} (${data.path})" }
    return null
}

// Suspending, not blocking: tiles waiting for a permit used to park Dispatchers.IO threads (shared
// with settings and repository work) and failed after a fixed wait.
private val storeDecodeSemaphore = kotlinx.coroutines.sync.Semaphore(5)
private val fallbackDecodeSemaphore = kotlinx.coroutines.sync.Semaphore(3)
private val encryptedDecodeSemaphore = kotlinx.coroutines.sync.Semaphore(2)

private val storeThumbTimeouts = java.util.concurrent.ScheduledThreadPoolExecutor(1) { r ->
    Thread(r, "alexet-thumb-timeout").apply { isDaemon = true }
}.apply { removeOnCancelPolicy = true }

private const val STORE_THUMB_TIMEOUT_MS = 1_500L

private fun loadStoreThumbnailBounded(
    resolver: ContentResolver,
    uri: Uri,
    id: Long,
    isVideo: Boolean,
    sizePx: Int,
    outer: android.os.CancellationSignal?,
    onTimedOut: () -> Unit = {},
): StoreLoaded? {
    val signal = android.os.CancellationSignal()
    outer?.setOnCancelListener { signal.cancel() }
    val timeout = storeThumbTimeouts.schedule(
        {
            onTimedOut()
            signal.cancel()
        },
        STORE_THUMB_TIMEOUT_MS,
        java.util.concurrent.TimeUnit.MILLISECONDS,
    )
    return try {
        loadStoreThumbnail(resolver, uri, id, isVideo, sizePx, signal)
    } catch (e: Exception) {
        null
    } finally {
        // The request's signal outlives this load: it must not keep a link to it.
        runCatching { outer?.setOnCancelListener(null) }
        timeout.cancel(false)
    }
}

private fun loadStoreThumbnail(
    resolver: ContentResolver,
    uri: Uri,
    id: Long,
    isVideo: Boolean,
    sizePx: Int,
    signal: android.os.CancellationSignal?,
): StoreLoaded? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        // What ContentResolver.loadThumbnail does, keeping the file it reads: the same picture,
        // and its bytes can go to the disk cache unchanged.
        val opts = android.os.Bundle().apply {
            putParcelable(ContentResolver.EXTRA_SIZE, android.graphics.Point(sizePx, sizePx))
        }
        val raw = resolver.openTypedAssetFile(uri, "image/*", opts, signal)?.use { afd ->
            val orientation = afd.extras?.getInt(EXTRA_ORIENTATION, 0) ?: 0
            val bytes = afd.createInputStream().use { it.readBytes() }
            StoreRaw(bytes, orientation)
        } ?: return null
        return decodeStoreThumb(raw, sizePx, isVideo)?.let { StoreLoaded(it, raw) }
    }
    @Suppress("DEPRECATION")
    val kind = if (sizePx <= 96) {
        MediaStore.Images.Thumbnails.MICRO_KIND
    } else {
        MediaStore.Images.Thumbnails.MINI_KIND
    }
    val bitmap = if (isVideo) {
        MediaStore.Video.Thumbnails.getThumbnail(resolver, id, kind, null)
    } else {
        MediaStore.Images.Thumbnails.getThumbnail(resolver, id, kind, null)
    }
    return bitmap?.let { StoreLoaded(it, null) }
}

private fun decodeSampledEncryptedFile(file: File, sizePx: Int): Bitmap? {
    val key = SecureFolderManager.getActiveKeyForFile(file) ?: return null
    // The picture the camera stored inside the photo's EXIF, when big enough and of the same shape:
    // only the start of the file is decrypted (one 1 MB chunk) instead of all of it.
    embeddedEncryptedThumb(file, key, sizePx)?.let { return it }
    // Grid thumbnails read from the RAM cache but do not populate it, so scrolling does not evict the viewer's files
    val bytes = dev.ander.alexet.data.SecureRamCache.getOrDecrypt(file, key, cache = false) ?: return null
    return try {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val plan = thumbDecode(bounds, sizePx)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, plan.options())?.let { plan.finish(it, sizePx) }?.let { bmp ->
                // Encrypted bytes are the camera's file: upright only by its EXIF orientation.
                orientByExif(bmp) { android.media.ExifInterface(java.io.ByteArrayInputStream(bytes)) }
            }
        }.getOrNull()
    } finally {
        java.util.Arrays.fill(bytes, 0.toByte())
    }
}

/**
 * The EXIF thumbnail of a private (chunked) photo, read through the decrypted start of the file;
 * null when the file has none, it is smaller than about [sizePx] (a softer tile than before) or
 * its shape differs from the photo's (cameras pad 16:9 photos' thumbnails with black bars).
 */
private fun embeddedEncryptedThumb(file: File, key: javax.crypto.SecretKey, sizePx: Int): Bitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    // JPEG only: its EXIF is in the first few KB, and ExifInterface stops there. For other formats
    // it reads through much of the file (and keeps what it read): those are decrypted as before.
    val originalName = file.name.lowercase().removeSuffix(SecureFolderManager.ENC_EXTENSION.lowercase())
    if (!originalName.endsWith(".jpg") && !originalName.endsWith(".jpeg")) return null
    val reader = runCatching { dev.ander.alexet.data.EncryptedFormat.openRandomAccess(file, key, cachedChunks = 1) }.getOrNull()
        ?: return null
    return try {
        runCatching {
            val exif = android.media.ExifInterface(DecryptedInputStream(reader, limit = EXIF_READ_LIMIT))
            if (!exif.hasThumbnail()) return null
            val width = exif.getAttributeInt(android.media.ExifInterface.TAG_PIXEL_X_DIMENSION, 0)
                .takeIf { it > 0 } ?: exif.getAttributeInt(android.media.ExifInterface.TAG_IMAGE_WIDTH, 0)
            val height = exif.getAttributeInt(android.media.ExifInterface.TAG_PIXEL_Y_DIMENSION, 0)
                .takeIf { it > 0 } ?: exif.getAttributeInt(android.media.ExifInterface.TAG_IMAGE_LENGTH, 0)
            if (width <= 0 || height <= 0) return null
            val thumb = exif.thumbnailBitmap ?: return null
            val bigEnough = maxOf(thumb.width, thumb.height) >= sizePx * 6 / 5
            val sameShape = kotlin.math.abs(thumb.width.toFloat() / thumb.height - width.toFloat() / height) <= 0.02f * width / height
            if (!bigEnough || !sameShape) {
                thumb.recycle()
                return null
            }
            // The thumbnail is stored like the photo: upright by the photo's own orientation.
            orientByExif(thumb, exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL))
        }.getOrNull()
    } finally {
        runCatching { reader.close() }
    }
}

/** Most of a private photo read for its EXIF thumbnail (a JPEG's EXIF is within its first 64 KB). */
private const val EXIF_READ_LIMIT = 256L * 1024L

/** The first [limit] decrypted bytes of a private file, read chunk by chunk as needed. */
private class DecryptedInputStream(
    private val reader: dev.ander.alexet.data.EncryptedFormat.RandomAccessReader,
    limit: Long,
) : java.io.InputStream() {
    private val end = minOf(reader.size, limit)
    private var position = 0L
    private val one = ByteArray(1)

    override fun read(): Int = if (read(one, 0, 1) <= 0) -1 else one[0].toInt() and 0xFF

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (position >= end) return -1
        val n = reader.read(position, b, off, minOf(len.toLong(), end - position).toInt())
        if (n > 0) position += n
        return n
    }

    override fun skip(n: Long): Long {
        val step = n.coerceIn(0L, (end - position).coerceAtLeast(0L))
        position += step
        return step
    }

    override fun available(): Int = (end - position).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
}

private suspend fun decodeSampledFromFile(file: java.io.File, sizePx: Int): Bitmap? {
    fallbackDecodeSemaphore.acquire()
    try {
        return runCatching {
            val path = file.absolutePath
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val plan = thumbDecode(bounds, sizePx)
            BitmapFactory.decodeFile(path, plan.options())?.let { plan.finish(it, sizePx) }
        }.getOrNull()
    } finally {
        fallbackDecodeSemaphore.release()
    }
}

/**
 * Frames of ordinary videos, a few at a time: each one opens a MediaMetadataRetriever (a decoder)
 * and a fast fling started dozens at once.
 */
private val videoFrameSemaphore = kotlinx.coroutines.sync.Semaphore(3)

private suspend inline fun <T> withVideoFramePermit(block: () -> T): T? {
    videoFrameSemaphore.acquire()
    try {
        return block()
    } finally {
        videoFrameSemaphore.release()
    }
}

private suspend fun videoFrameFromFile(
    context: Context,
    path: String,
    sizePx: Int,
    id: Long,
    signal: android.os.CancellationSignal? = null,
    onFallback: () -> Unit = {},
): Bitmap? = withVideoFramePermit {
    systemVideoThumbnail(path, sizePx, signal) ?: videoFrameFromFileUnbounded(context, path, sizePx, id, onFallback)
}

/**
 * The frame MediaStore's own thumbnail shows (embedded cover or a representative frame, not the
 * often black first one), made at the requested size; null for files the system cannot parse.
 */
private fun systemVideoThumbnail(path: String, sizePx: Int, signal: android.os.CancellationSignal?): Bitmap? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    if (signal?.isCanceled == true) return null
    return runCatching {
        android.media.ThumbnailUtils.createVideoThumbnail(File(path), Size(sizePx, sizePx), signal)
    }.getOrNull()
}

private fun videoFrameFromFileUnbounded(
    context: Context,
    path: String,
    sizePx: Int,
    id: Long,
    onFallback: () -> Unit = {},
): Bitmap? {
    return runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            dev.ander.alexet.data.Mp4MetaRepair.setDataSource(retriever, context, path, null)
            VideoDurationCache.record(id, retriever)
            representativeVideoFrame(retriever, sizePx) ?: run {
                onFallback()
                extractVideoFrame(retriever, sizePx)
            }
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()
}

private fun videoFrameFromBytes(bytes: ByteArray, sizePx: Int, id: Long): Bitmap? {
    return runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                retriever.setDataSource(dev.ander.alexet.data.Mp4MetaRepair.dataSourceFor(bytes))
                VideoDurationCache.record(id, retriever)
                extractVideoFrame(retriever, sizePx)
            } else {
                null
            }
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()
}

/** Like [videoFrameFromBytes], reading a chunked private file in place; closes [reader]. */
private fun videoFrameFromEncrypted(reader: dev.ander.alexet.data.EncryptedFormat.RandomAccessReader, sizePx: Int, id: Long): Bitmap? {
    val source = runCatching { dev.ander.alexet.data.Mp4MetaRepair.dataSourceFor(reader) }
        .getOrElse {
            runCatching { reader.close() }
            return null
        }
    return try {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(source)
                VideoDurationCache.record(id, retriever)
                extractVideoFrame(retriever, sizePx)
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    } finally {
        runCatching { source.close() }
    }
}

private suspend fun decodeSampled(resolver: ContentResolver, uri: Uri, sizePx: Int): Bitmap? {
    fallbackDecodeSemaphore.acquire()
    try {
        return runCatching {
            val pfd = runCatching { resolver.openFileDescriptor(uri, "r") }.getOrNull()
            if (pfd != null) {
                pfd.use { fd ->
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFileDescriptor(fd.fileDescriptor, null, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                    val plan = thumbDecode(bounds, sizePx)
                    BitmapFactory.decodeFileDescriptor(fd.fileDescriptor, null, plan.options())?.let { plan.finish(it, sizePx) }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val plan = thumbDecode(bounds, sizePx)
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, plan.options()) }?.let { plan.finish(it, sizePx) }
            }
        }.getOrNull()
    } finally {
        fallbackDecodeSemaphore.release()
    }
}

private suspend fun videoFrame(
    context: Context,
    uri: Uri,
    sizePx: Int,
    id: Long,
    onFallback: () -> Unit = {},
): Bitmap? = withVideoFramePermit {
    videoFrameUnbounded(context, uri, sizePx, id, onFallback)
}

/**
 * A video's thumbnail read through its [uri] (its file was not where it was known to be, e.g.
 * while Alexet renames it): the same frame as the system's, the first one only when that fails
 * ([onFallback] is then called: such a thumbnail is shown, not kept).
 */
private fun videoFrameUnbounded(
    context: Context,
    uri: Uri,
    sizePx: Int,
    id: Long,
    onFallback: () -> Unit = {},
): Bitmap? {
    return runCatching {
        val retriever = MediaMetadataRetriever()
        var pfd: android.os.ParcelFileDescriptor? = null
        try {
            val setOk = runCatching {
                dev.ander.alexet.data.Mp4MetaRepair.setDataSource(retriever, context, null, uri)
                true
            }.getOrDefault(false)

            if (!setOk && uri.scheme == ContentResolver.SCHEME_CONTENT) {
                pfd = context.contentResolver.openFileDescriptor(uri, "r")
                pfd?.fileDescriptor?.let { fd ->
                    retriever.setDataSource(fd)
                }
            }
            VideoDurationCache.record(id, retriever)
            representativeVideoFrame(retriever, sizePx) ?: run {
                onFallback()
                extractVideoFrame(retriever, sizePx)
            }
        } finally {
            runCatching { pfd?.close() }
            runCatching { retriever.release() }
        }
    }.getOrNull()
}

/**
 * The frame the system's own video thumbnail shows (ThumbnailUtils.createVideoThumbnail): the
 * embedded cover, else the frame in the middle of the video. Null when neither can be read.
 */
private fun representativeVideoFrame(retriever: MediaMetadataRetriever, sizePx: Int): Bitmap? {
    runCatching { retriever.embeddedPicture }.getOrNull()?.let { raw ->
        decodeSampledBytes(raw, sizePx)?.let { return it }
    }
    val durationMs = runCatching {
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
    }.getOrNull()?.takeIf { it > 0L } ?: return null
    val middleUs = durationMs * 1000L / 2L
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        runCatching {
            retriever.getScaledFrameAtTime(middleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, sizePx, sizePx)
        }.getOrNull()?.let { return it }
    }
    return runCatching { retriever.getFrameAtTime(middleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }
        .getOrNull()
        ?.let { scaleAndRecycle(it, sizePx) }
}

/** A picture held in memory (a video's embedded cover) decoded at about [sizePx]. */
private fun decodeSampledBytes(bytes: ByteArray, sizePx: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, sizePx) }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { scaleAndRecycle(it, sizePx) }
}.getOrNull()

private fun extractVideoFrame(retriever: MediaMetadataRetriever, sizePx: Int): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        val attempts = listOf(
            0L to MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            -1L to MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            0L to MediaMetadataRetriever.OPTION_CLOSEST,
            -1L to MediaMetadataRetriever.OPTION_CLOSEST,
            1_000_000L to MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            1_000_000L to MediaMetadataRetriever.OPTION_CLOSEST,
        )
        for ((timeUs, option) in attempts) {
            val bmp = runCatching {
                retriever.getScaledFrameAtTime(timeUs, option, sizePx, sizePx)
            }.getOrNull()
            if (bmp != null) return bmp
        }
    }

    val unscaledAttempts = listOf(
        -1L to MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
        0L to MediaMetadataRetriever.OPTION_CLOSEST,
        1_000_000L to MediaMetadataRetriever.OPTION_CLOSEST,
    )
    for ((timeUs, option) in unscaledAttempts) {
        val raw = runCatching {
            if (timeUs < 0) retriever.frameAtTime else retriever.getFrameAtTime(timeUs, option)
        }.getOrNull()
        if (raw != null) {
            return scaleAndRecycle(raw, sizePx)
        }
    }

    return runCatching { retriever.frameAtTime?.let { scaleAndRecycle(it, sizePx) } }.getOrNull()
}

/** The full-size frame (tens of MB for 4K) is freed at once instead of waiting for the GC. */
private fun scaleAndRecycle(raw: Bitmap, maxDim: Int): Bitmap =
    scaleBitmap(raw, maxDim).also { if (it !== raw) raw.recycle() }

private fun scaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
    val width = src.width
    val height = src.height
    if (width <= 0 || height <= 0) return src
    if (width <= maxDim && height <= maxDim) return src
    val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
    val targetW = (width * ratio).toInt().coerceAtLeast(1)
    val targetH = (height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(src, targetW, targetH, true)
}

private fun sampleSize(width: Int, height: Int, target: Int): Int {
    var sample = 1
    val largest = maxOf(width, height)
    while (largest / sample > target * 2) sample *= 2
    return sample
}

/**
 * Android shrinks PNG, GIF and BMP by taking every n-th pixel (JPEG and WebP average them): in a
 * big drawing the thin lines break into dots. From this sample on, such images are read finer and
 * halved with averaging (see [thumbDecode]).
 */
private const val SMOOTH_FROM_SAMPLE = 8

/** At most this many pixels read for the averaging (about 8 MB as RGB_565). */
private const val SMOOTH_MAX_PIXELS = 4_000_000L

private val SKIPPING_EXTENSIONS = setOf("png", "gif", "bmp")

private fun skipsPixels(mime: String?): Boolean =
    mime == "image/png" || mime == "image/gif" || mime == "image/bmp" || mime == "image/x-ms-bmp"

/** How a thumbnail is read: the sample, and whether it is then halved with averaging. */
private class ThumbDecode(val sample: Int, val smooth: Boolean) {
    fun options() = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }

    /** The decoded [bitmap] at the usual thumbnail size (no larger than twice [target]). */
    fun finish(bitmap: Bitmap, target: Int): Bitmap {
        if (!smooth) return bitmap
        var current = bitmap
        // Each halving with filtering averages 2x2 pixels, so every line is counted.
        while (maxOf(current.width, current.height) > target * 2 && minOf(current.width, current.height) >= 2) {
            val next = Bitmap.createScaledBitmap(current, current.width / 2, current.height / 2, true)
            if (next !== current) current.recycle()
            current = next
        }
        return current
    }
}

/**
 * The usual sample (about twice [target]); a big PNG, GIF or BMP is read up to 4x finer (within
 * [SMOOTH_MAX_PIXELS]) and halved down with averaging.
 */
private fun thumbDecode(bounds: BitmapFactory.Options, target: Int): ThumbDecode {
    val width = bounds.outWidth
    val height = bounds.outHeight
    val sample = sampleSize(width, height, target)
    if (sample < SMOOTH_FROM_SAMPLE || !skipsPixels(bounds.outMimeType)) return ThumbDecode(sample, false)
    var fine = sample / 4
    while ((width / fine).toLong() * (height / fine) > SMOOTH_MAX_PIXELS && fine < sample) fine *= 2
    return ThumbDecode(fine, fine < sample)
}

/** A big PNG, GIF or BMP at [path]: its system thumbnail would have broken lines. */
private fun needsSmoothThumb(path: String, target: Int): Boolean {
    if (path.substringAfterLast('.', "").lowercase() !in SKIPPING_EXTENSIONS) return false
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { BitmapFactory.decodeFile(path, bounds) }
    return bounds.outWidth > 0 && bounds.outHeight > 0 && thumbDecode(bounds, target).smooth
}

/** [bitmap] turned upright by its EXIF orientation; the same bitmap when there is none. */
internal fun orientByExif(bitmap: Bitmap, exif: () -> android.media.ExifInterface?): Bitmap {
    val orientation = runCatching {
        exif()?.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
    }.getOrNull() ?: return bitmap
    return orientByExif(bitmap, orientation)
}

/** [bitmap] turned upright by an EXIF [orientation] already read; the same bitmap when it is plain. */
internal fun orientByExif(bitmap: Bitmap, orientation: Int): Bitmap {
    val ops = dev.ander.alexet.data.ImageEditEngine.exifOrientationOps(orientation)
    if (ops.isEmpty()) return bitmap
    val matrix = android.graphics.Matrix()
    for (op in ops) {
        if (op.rotateDeg != 0f) matrix.postRotate(op.rotateDeg)
        if (op.scaleX != 1f || op.scaleY != 1f) matrix.postScale(op.scaleX, op.scaleY)
    }
    return runCatching {
        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }.getOrNull()?.also { if (it !== bitmap) bitmap.recycle() } ?: bitmap
}
