package dev.ander.alexet.ui.components

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import dev.ander.alexet.data.GalleryMedia
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * A file's thumbnails are kept under keys holding its id and its date ("thumb-<id>-<date>-g<n><size>",
 * the viewer's "full-<id>-<date>-g<n>"): made again when either changes. Alexet changes them itself
 * without changing the picture (a move in selection order stamps new dates; a hidden folder's file
 * gets its id from its name): the ready thumbnails then go to the new keys instead.
 */
object ThumbnailCache {
    /** Baseline generations tried (see [LocalFolderThumbEpoch]); grows if higher epochs are seen. */
    private const val MIN_MAX_GENERATION = 10
    private val maxSeenGeneration = AtomicInteger(MIN_MAX_GENERATION)

    /** Suffixes of every grid thumbnail size [thumbnailPx] gives. */
    private val SIZE_SUFFIXES: List<String> =
        (THUMB_LIGHT_PX..THUMB_MAX_PX step THUMB_STEP_PX).map { thumbSizeSuffix(it) }
    private val SIZE_SUFFIXES_SET: Set<String> = SIZE_SUFFIXES.toHashSet()

    /**
     * Generations and grid size suffixes actually observed in this session.
     * Generation 0 is always included because [LocalFolderThumbEpoch] and [LocalFolderCoverBumps]
     * reset to 0 on cold start; if no size suffix has been observed yet (cold-start carry before
     * any tile fetch), [carry] falls back to probing all [SIZE_SUFFIXES] so cross-restart disk
     * cache hits are never lost.
     */
    private val seenGenerations = ConcurrentHashMap.newKeySet<Int>().apply { add(0) }
    private val seenSizeSuffixes = ConcurrentHashMap.newKeySet<String>()

    private val stagedCount = AtomicLong()

    internal fun recordGeneration(generation: Int) {
        if (generation < 0) return
        seenGenerations.add(generation)
        if (generation > MIN_MAX_GENERATION) {
            maxSeenGeneration.accumulateAndGet(generation, ::maxOf)
        }
    }

    /** Records the generation and (for grid thumbs) size suffix observed on a cache key. */
    internal fun recordKey(key: String) {
        val isThumb = key.startsWith("thumb-")
        val isFull = !isThumb && key.startsWith("full-")
        if (!isThumb && !isFull) return
        val gIdx = key.lastIndexOf("-g")
        if (gIdx < 0) return
        val genStart = gIdx + 2
        if (genStart >= key.length) return
        var genEnd = genStart
        var gen = 0
        while (genEnd < key.length) {
            val ch = key[genEnd]
            if (ch !in '0'..'9') break
            gen = gen * 10 + (ch - '0')
            genEnd++
        }
        if (genEnd == genStart) return
        recordGeneration(gen)
        if (isThumb) {
            val suffix = if (genEnd == key.length) "" else key.substring(genEnd)
            if (suffix.isEmpty() || suffix in SIZE_SUFFIXES_SET) {
                seenSizeSuffixes.add(suffix)
            }
        }
    }

    internal fun resetMaxGenerationForTests() {
        maxSeenGeneration.set(MIN_MAX_GENERATION)
        seenGenerations.clear()
        seenGenerations.add(0)
        seenSizeSuffixes.clear()
    }

    /** A file whose thumbnails' key changes while its picture stays the same. */
    data class Move(val fromId: Long, val fromModifiedMs: Long, val toId: Long, val toModifiedMs: Long)

    private class Pending(val key: String, val memory: MemoryCache.Value?, val staged: String?)

    internal fun keysOf(id: Long, modifiedMs: Long): List<String> {
        val maxGen = maxSeenGeneration.get()
        val out = ArrayList<String>((maxGen + 1) * (SIZE_SUFFIXES.size + 1))
        for (g in 0..maxGen) {
            for (suffix in SIZE_SUFFIXES) out += "thumb-$id-$modifiedMs-g$g$suffix"
            out += "full-$id-$modifiedMs-g$g"
        }
        return out
    }

    /** Keys probed by [carry]: restricted to active generations and observed size suffixes. */
    internal fun carryKeysOf(id: Long, modifiedMs: Long): List<String> {
        val gens = seenGenerations.toIntArray().apply { sort() }
        val suffixes = if (seenSizeSuffixes.isEmpty()) SIZE_SUFFIXES else seenSizeSuffixes.toList()
        return carryKeysOf(id, modifiedMs, gens, suffixes)
    }

    private fun carryKeysOf(id: Long, modifiedMs: Long, gens: IntArray, suffixes: List<String>): List<String> {
        val out = ArrayList<String>(gens.size * (suffixes.size + 1))
        for (g in gens) {
            for (suffix in suffixes) out += "thumb-$id-$modifiedMs-g$g$suffix"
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
            carryWithCaches(loader.memoryCache, loader.diskCache, real)
        }
    }

    internal fun carryWithCaches(memory: MemoryCache?, disk: DiskCache?, moves: Collection<Move>) {
        val real = moves.filter { it.fromId != it.toId || it.fromModifiedMs != it.toModifiedMs }
        if (real.isEmpty()) return
        // Snapshot once for the whole batch so every moved file probes a consistent key set.
        val gens = seenGenerations.toIntArray().apply { sort() }
        val suffixes = if (seenSizeSuffixes.isEmpty()) SIZE_SUFFIXES else seenSizeSuffixes.toList()
        val pending = ArrayList<Pending>()
        for (move in real) {
            val from = carryKeysOf(move.fromId, move.fromModifiedMs, gens, suffixes)
            val to = carryKeysOf(move.toId, move.toModifiedMs, gens, suffixes)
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

    /** Drops [items]' thumbnails (memory, disk, failure markers, pinned folder covers): made again when next shown. */
    fun forget(context: Context, items: Collection<GalleryMedia>) {
        if (items.isEmpty()) return
        val prefixes = ArrayList<String>(items.size * 2)
        val keys = ArrayList<String>()
        for (item in items) {
            val thumbPrefix = "thumb-${item.id}-"
            val fullPrefix = "full-${item.id}-"
            prefixes += thumbPrefix
            prefixes += fullPrefix
            ThumbnailFailures.forgetPrefix(thumbPrefix)
            ThumbnailFailures.forgetPrefix(fullPrefix)
            dev.ander.alexet.data.FolderCoverCache.removeByPrefix("thumb-${item.id}-${item.dateModifiedMs}-")
            keys += keysOf(item.id, item.dateModifiedMs)
        }
        runCatching {
            val loader = SingletonImageLoader.get(context)
            for (key in keys) {
                loader.memoryCache?.remove(MemoryCache.Key(key))
            }
            ThumbDiskCache.invalidateAndRemove(loader.diskCache, prefixes, keys)
        }
    }

    /** Moves the disk entry [key] to a key of its own; null when there is none. */
    private fun stage(disk: DiskCache, key: String): String? {
        val snapshot = runCatching { disk.openSnapshot(key) }.getOrNull() ?: return null
        val staged = "carry-${stagedCount.incrementAndGet()}"
        if (!copySnapshot(disk, snapshot, staged)) return null
        disk.remove(key)
        return staged
    }

    private fun copyEntry(disk: DiskCache, from: String, to: String): Boolean {
        val snapshot = runCatching { disk.openSnapshot(from) }.getOrNull() ?: return false
        return copySnapshot(disk, snapshot, to)
    }

    private fun copySnapshot(disk: DiskCache, snapshot: DiskCache.Snapshot, to: String): Boolean =
        snapshot.use { s ->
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
