package dev.ander.alexet.data

import java.util.Arrays

/** Growable primitive int list: avoids boxing 31k+ row indices into `ArrayList<Int>` and `TreeSet<Int>`. */
internal class IntList(initialCapacity: Int = 8) {
    var data = IntArray(initialCapacity)
        private set
    var size = 0
        private set

    fun add(value: Int) {
        if (size == data.size) {
            data = data.copyOf(data.size * 2)
        }
        data[size++] = value
    }
}

/**
 * Positions of [rows] by bucket id, raw MediaStore bucket id and normalized relative path: a
 * folder's rows are looked up instead of filtering (and trimming the path of) every row of the
 * library for each folder.
 */
internal class FolderRowIndex(val rows: List<GalleryMedia>) {
    val byBucket = HashMap<Long, IntList>()
    val byRawBucket = HashMap<Long, IntList>()
    val byRelPath = HashMap<String, IntList>()

    /** Every row by id (the last one of an id, as associateBy). */
    val byId: Map<Long, GalleryMedia> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        HashMap<Long, GalleryMedia>(rows.size * 2).also { map -> rows.forEach { map[it.id] = it } }
    }

    init {
        for (i in rows.indices) {
            val item = rows[i]
            byBucket.getOrPut(item.bucketId) { IntList() }.add(i)
            if (item.rawBucketId != 0L) byRawBucket.getOrPut(item.rawBucketId) { IntList() }.add(i)
            val rel = normalizeRel(item.relativePath)
            if (rel.isNotEmpty()) byRelPath.getOrPut(rel) { IntList() }.add(i)
        }
    }

    /**
     * The rows of folder [albumId] in list order, one per id: its bucket, and with [album] its old
     * MediaStore bucket ids and its path too (the same rows as testing each row of the library).
     */
    fun rowsOf(albumId: Long, album: Album?): List<GalleryMedia> {
        val primary = byBucket[albumId]
        var extraLists: ArrayList<IntList>? = null
        var total = primary?.size ?: 0
        if (album != null) {
            for (legacy in album.legacyBucketIds) {
                val list = byRawBucket[legacy] ?: continue
                (extraLists ?: ArrayList<IntList>(4).also { extraLists = it }).add(list)
                total += list.size
            }
            val rel = normalizeRel(album.relativePath)
            if (rel.isNotEmpty()) {
                val list = byRelPath[rel]
                if (list != null) {
                    (extraLists ?: ArrayList<IntList>(4).also { extraLists = it }).add(list)
                    total += list.size
                }
            }
        }
        if (total == 0) return emptyList()
        // Fast path: only one index matched — already strictly sorted by row index!
        if (extraLists == null && primary != null) {
            val seen = HashSet<Long>(primary.size * 2)
            val out = ArrayList<GalleryMedia>(primary.size)
            val arr = primary.data
            for (k in 0 until primary.size) {
                val item = rows[arr[k]]
                if (seen.add(item.id)) out += item
            }
            return out
        }
        val merged = IntArray(total)
        var pos = 0
        if (primary != null) {
            System.arraycopy(primary.data, 0, merged, 0, primary.size)
            pos = primary.size
        }
        extraLists?.forEach { list ->
            System.arraycopy(list.data, 0, merged, pos, list.size)
            pos += list.size
        }
        Arrays.sort(merged)
        val seen = HashSet<Long>(total * 2)
        val out = ArrayList<GalleryMedia>(total)
        var prevIdx = -1
        for (i in merged) {
            if (i == prevIdx) continue
            prevIdx = i
            val item = rows[i]
            if (seen.add(item.id)) out += item
        }
        return out
    }

    companion object {
        fun normalizeRel(path: String): String = path.trim().trim('/').lowercase()
    }
}
