package dev.ander.alexet.ui.components

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import dev.ander.alexet.data.GalleryMedia
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * A file's thumbnails are kept under keys holding its id and its date ("thumb-<id>-<date>-g<n><size>",
 * the viewer's "full-<id>-<date>-g<n>"): made again when either changes. Alexet changes them itself
 * without changing the picture (a move in selection order stamps new dates; a hidden folder's file
 * gets its id from its name): the ready thumbnails then go to the new keys instead.
 */
object ThumbnailCache {
    /** Generations tried (see [LocalFolderThumbEpoch]); the same range the repository evicts. */
    private const val MAX_GENERATION = 10

    /** Suffixes of every grid thumbnail size [thumbnailPx] gives. */
    private val SIZE_SUFFIXES: List<String> =
        (THUMB_LIGHT_PX..THUMB_MAX_PX step THUMB_STEP_PX).map { thumbSizeSuffix(it) }

    private val stagedCount = AtomicLong()

    /** A file whose thumbnails' key changes while its picture stays the same. */
    data class Move(val fromId: Long, val fromModifiedMs: Long, val toId: Long, val toModifiedMs: Long)

    private class Pending(val key: String, val memory: MemoryCache.Value?, val staged: String?)

    private fun keysOf(id: Long, modifiedMs: Long): List<String> {
        val out = ArrayList<String>((MAX_GENERATION + 1) * (SIZE_SUFFIXES.size + 1))
        for (g in 0..MAX_GENERATION) {
            for (suffix in SIZE_SUFFIXES) out += "thumb-$id-$modifiedMs-g$g$suffix"
            out += "full-$id-$modifiedMs-g$g"
        }
        return out
    }

    /**
     * Gives the ready thumbnails of [moves] their new keys, in memory and on disk. All are read
     * before any is written: a file can take over the key another one leaves (a renumbered hidden
     * folder, where the id comes from the name).
     */
    fun carry(context: Context, moves: Collection<Move>) {
        val real = moves.filter { it.fromId != it.toId || it.fromModifiedMs != it.toModifiedMs }
        if (real.isEmpty()) return
        runCatching {
            val loader = SingletonImageLoader.get(context)
            val memory = loader.memoryCache
            val disk = loader.diskCache
            val pending = ArrayList<Pending>()
            for (move in real) {
                val from = keysOf(move.fromId, move.fromModifiedMs)
                val to = keysOf(move.toId, move.toModifiedMs)
                for (i in from.indices) {
                    val memoryKey = MemoryCache.Key(from[i])
                    val value = memory?.get(memoryKey)
                    val staged = disk?.let { stage(it, from[i]) }
                    if (value == null && staged == null) continue
                    pending += Pending(to[i], value, staged)
                }
            }
            for (p in pending) {
                p.memory?.let { memory?.set(MemoryCache.Key(p.key), it) }
                if (p.staged != null && disk != null) {
                    copyEntry(disk, p.staged, p.key)
                    disk.remove(p.staged)
                }
            }
        }
    }

    /** Drops [items]' thumbnails (memory, disk, pinned folder covers): made again when next shown. */
    fun forget(context: Context, items: Collection<GalleryMedia>) {
        if (items.isEmpty()) return
        runCatching {
            val loader = SingletonImageLoader.get(context)
            for (item in items) {
                for (key in keysOf(item.id, item.dateModifiedMs)) {
                    loader.memoryCache?.remove(MemoryCache.Key(key))
                    loader.diskCache?.remove(key)
                }
                dev.ander.alexet.data.FolderCoverCache.removeByPrefix("thumb-${item.id}-${item.dateModifiedMs}-")
            }
        }
    }

    /** Moves the disk entry [key] to a key of its own; null when there is none. */
    private fun stage(disk: DiskCache, key: String): String? {
        val staged = "carry-${stagedCount.incrementAndGet()}"
        if (!copyEntry(disk, key, staged)) return null
        disk.remove(key)
        return staged
    }

    private fun copyEntry(disk: DiskCache, from: String, to: String): Boolean {
        val snapshot = runCatching { disk.openSnapshot(from) }.getOrNull() ?: return false
        return snapshot.use { s ->
            val editor = runCatching { disk.openEditor(to) }.getOrNull() ?: return@use false
            val ok = runCatching {
                File(s.metadata.toString()).copyTo(File(editor.metadata.toString()), overwrite = true)
                File(s.data.toString()).copyTo(File(editor.data.toString()), overwrite = true)
                true
            }.getOrDefault(false)
            runCatching { if (ok) editor.commit() else editor.abort() }
            ok
        }
    }
}

/**
 * Thumbnails asked to be made again (the refresh gesture in a folder): a tile whose number here
 * changed loads its thumbnail anew. Changed on the main thread.
 */
object ThumbnailReload {
    private val versions = mutableStateMapOf<Long, Int>()

    fun versionOf(id: Long): Int = versions[id] ?: 0

    fun bump(ids: Collection<Long>) {
        for (id in ids) versions[id] = (versions[id] ?: 0) + 1
    }
}
