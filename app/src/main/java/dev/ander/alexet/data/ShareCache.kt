package dev.ander.alexet.data

import android.content.Context
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

/**
 * Temporary share copies under `cacheDir/share_clean`.
 *
 * - `p_*` entries hold decrypted copies of private vault files and are purged aggressively.
 * - `s_*` entries hold regular (e.g. EXIF-stripped) share copies.
 */
object ShareCache {
    private const val TAG = "ShareCache"

    const val DIR_NAME = "share_clean"
    const val PRIVATE_PREFIX = "p_"
    const val PUBLIC_PREFIX = "s_"

    /** Maximum lifetime of private share copies during normal cache sweeps. */
    const val PRIVATE_MAX_AGE_MS = 15L * 60L * 1000L
    /** Grace window when the vault locks so an active Android share chooser can finish reading. */
    const val PRIVATE_LOCK_GRACE_MS = 2L * 60L * 1000L
    /** Maximum lifetime of regular (non-private) share copies. */
    const val PUBLIC_MAX_AGE_MS = 2L * 3600L * 1000L

    private val handler = CoroutineExceptionHandler { _, e -> AppLog.w(TAG, "ShareCache cleanup failed", e) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + handler)
    @Volatile private var deferredPurgeJob: Job? = null

    fun rootDir(context: Context): File = File(context.cacheDir, DIR_NAME)

    fun newShareDir(context: Context, private: Boolean): File =
        File(
            rootDir(context),
            (if (private) PRIVATE_PREFIX else PUBLIC_PREFIX) + UUID.randomUUID().toString().take(12),
        ).apply { mkdirs() }

    /**
     * Deletes expired entries under `cacheDir/share_clean` (`p_*` older than [PRIVATE_MAX_AGE_MS],
     * non-private entries older than [PUBLIC_MAX_AGE_MS]). Call off the main thread.
     */
    fun cleanOld(context: Context, nowMs: Long = System.currentTimeMillis()) {
        cleanOldInDir(rootDir(context), nowMs)
    }

    internal fun cleanOldInDir(shareDir: File, nowMs: Long = System.currentTimeMillis()) {
        runCatching {
            if (!shareDir.exists()) return
            shareDir.listFiles()?.forEach { entry ->
                val keepMs = if (entry.name.startsWith(PRIVATE_PREFIX)) PRIVATE_MAX_AGE_MS else PUBLIC_MAX_AGE_MS
                if (nowMs - newestModified(entry) > keepMs) {
                    entry.deleteRecursively()
                }
            }
        }
    }

    /**
     * Deletes decrypted private share-cache entries (`p_*`) under `cacheDir/share_clean`
     * whose modification time is older than [olderThanMs].
     * When [olderThanMs] <= 0L, deletes all `p_*` entries unconditionally.
     * Non-private entries (`s_*` and others) are preserved. Call off the main thread.
     */
    fun purgePrivate(
        context: Context,
        olderThanMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis(),
    ): Int = purgePrivateInDir(rootDir(context), olderThanMs, nowMs)

    internal fun purgePrivateInDir(
        shareDir: File,
        olderThanMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        return runCatching {
            if (!shareDir.exists()) return 0
            var deleted = 0
            shareDir.listFiles()?.forEach { entry ->
                if (!entry.name.startsWith(PRIVATE_PREFIX)) return@forEach
                val expired = olderThanMs <= 0L || (nowMs - newestModified(entry)) >= olderThanMs
                if (expired && entry.deleteRecursively()) {
                    deleted++
                }
            }
            deleted
        }.getOrDefault(0)
    }

    /**
     * Purges expired private share-cache entries off the main thread, and when [olderThanMs] > 0L
     * schedules a single follow-up sweep after [olderThanMs] so copies still within the active
     * share-chooser grace window are wiped once it expires.
     */
    fun purgePrivateAsync(context: Context, olderThanMs: Long = PRIVATE_LOCK_GRACE_MS) {
        val app = context.applicationContext
        scope.launch {
            purgePrivate(app, olderThanMs)
        }
        if (olderThanMs > 0L) {
            deferredPurgeJob?.cancel()
            deferredPurgeJob = scope.launch {
                delay(olderThanMs + 1_000L)
                purgePrivate(app, olderThanMs)
            }
        }
    }

    private fun newestModified(file: File): Long {
        var newest = file.lastModified()
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                val childMod = newestModified(child)
                if (childMod > newest) newest = childMod
            }
        }
        return newest
    }

    /**
     * Effective `(mimeType, displayName)` for a shared item.
     * When EXIF stripping re-encodes a non-JPEG image (e.g. HEIC/RAW) to `.jpg`, returns
     * `"image/jpeg"` and the `.jpg` file name so `Intent.type` and `ClipData` match the actual bytes.
     */
    internal fun effectiveShareMeta(
        originalMime: String,
        originalName: String,
        isVideo: Boolean,
        isOtherFile: Boolean,
        reencodedFileName: String? = null,
    ): Pair<String, String> {
        if (reencodedFileName != null) {
            return "image/jpeg" to reencodedFileName
        }
        val mime = originalMime.ifBlank {
            when {
                isVideo -> "video/*"
                isOtherFile -> "*/*"
                else -> "image/*"
            }
        }
        val name = originalName.ifBlank { "share_item" }
        return mime to name
    }

    /** Narrowest common MIME type for `ACTION_SEND_MULTIPLE` (e.g. `image/jpeg`, `image/*`, or `*/*`). */
    internal fun commonMimeType(mimes: List<String>): String {
        val clean = mimes.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return "*/*"
        val first = clean.first()
        if (clean.all { it == first }) return first
        val topLevel = first.substringBefore('/', missingDelimiterValue = "")
        if (topLevel.isNotEmpty() && topLevel != "*" && clean.all { it.startsWith("$topLevel/") }) {
            return "$topLevel/*"
        }
        return "*/*"
    }
}
