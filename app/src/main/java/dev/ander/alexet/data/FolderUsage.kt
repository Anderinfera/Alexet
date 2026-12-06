package dev.ander.alexet.data

import android.content.Context

/**
 * When each folder was last opened in the app, for its info. Kept on this phone only (not in the
 * settings export): it is this phone's history, not a setting.
 */
object FolderUsage {
    private const val PREFS = "folder_usage"
    private val cache = java.util.concurrent.ConcurrentHashMap<Long, Long>()
    private val dirty = java.util.concurrent.ConcurrentHashMap<Long, Long>()

    fun markOpened(context: Context, folderId: Long, now: Long = System.currentTimeMillis()) {
        if (folderId == AlbumIds.NONE) return
        cache[folderId] = now
        dirty[folderId] = now
    }

    /** 0 when it was never opened (since this was first recorded). */
    fun lastOpenedMs(context: Context, folderId: Long): Long {
        cache[folderId]?.let { return it }
        val stored = prefs(context).getLong(folderId.toString(), 0L)
        if (stored != 0L) cache.putIfAbsent(folderId, stored)
        return stored
    }

    /** Flushes pending timestamps in one batched SharedPreferences write (called from Activity.onStop). */
    fun flush(context: Context) {
        if (dirty.isEmpty()) return
        val snapshot = HashMap<Long, Long>(dirty.size)
        val it = dirty.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            snapshot[e.key] = e.value
            it.remove()
        }
        if (snapshot.isEmpty()) return
        val editor = prefs(context).edit()
        for ((id, ts) in snapshot) editor.putLong(id.toString(), ts)
        editor.apply()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/** What a folder's info shows beyond its name. */
@androidx.compose.runtime.Immutable
data class FolderDetails(
    /** The whole path on the phone, or null for a folder that is not one on disk (favorites). */
    val path: String?,
    val fileCount: Int,
    val sizeBytes: Long,
    /** When its oldest file was added: the folder's own creation date is not kept by Android. */
    val createdMs: Long,
    /** When it was last opened in the app; 0 = not yet. */
    val lastUsedMs: Long,
) {
    companion object {
        fun of(files: List<GalleryMedia>, path: String?, lastUsedMs: Long): FolderDetails {
            var size = 0L
            var oldest = Long.MAX_VALUE
            for (file in files) {
                size += file.sizeBytes.coerceAtLeast(0L)
                val added = if (file.dateAddedMs > 0L) file.dateAddedMs else file.dateModifiedMs
                if (added in 1 until oldest) oldest = added
            }
            return FolderDetails(
                path = path,
                fileCount = files.size,
                sizeBytes = size,
                createdMs = if (oldest == Long.MAX_VALUE) 0L else oldest,
                lastUsedMs = lastUsedMs,
            )
        }
    }
}
