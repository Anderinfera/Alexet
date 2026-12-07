package dev.ander.alexet.data

import java.io.InputStream
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Finds the same files (same bytes, whatever their names) and photos that look alike (a burst,
 * another resolution of the same picture), the latter from the AI index's embeddings.
 * In each group the best copy is kept and the others are offered for the trash.
 */
object DuplicateFinder {

    class Group(
        /** Best first: the copy that stays. */
        val items: List<GalleryMedia>,
        /** Every file has the same bytes (otherwise the photos only look alike). */
        val identical: Boolean,
    )

    /** The AI index as plain arrays: [ids] with their int8 vectors of [dim] values and scales. */
    class Embeddings(val ids: LongArray, val vectors: ByteArray, val scales: FloatArray, val dim: Int) {
        val size: Int get() = ids.size
    }

    /** Photos at least this alike count as one picture (a burst, a resized copy). */
    const val SIMILAR_MIN_COSINE = 0.93f

    /** Size of the first and last pieces compared before whole files are read. */
    private const val PIECE = 64 * 1024

    /**
     * The groups found among [media] (photos and videos). [open] reads a file's bytes (null when it
     * can't be read); [embeddings], when there is an index, adds the photos that look alike.
     * [onProgress] gets 0..1.
     */
    suspend fun find(
        media: List<GalleryMedia>,
        open: (GalleryMedia) -> InputStream?,
        embeddings: Embeddings?,
        onProgress: (Float) -> Unit,
    ): List<Group> = withContext(Dispatchers.Default) {
        val files = candidates(media)
        val byId = files.associateBy { it.id }
        val similarWeight = if (embeddings != null && embeddings.size > 1) 0.5f else 0f
        val identical = identicalGroups(files, open) { onProgress(it * (1f - similarWeight)) }
        val similar = if (embeddings != null && similarWeight > 0f) {
            similarPairs(embeddings, SIMILAR_MIN_COSINE, allowed = { it in byId }) {
                onProgress(1f - similarWeight + it * similarWeight)
            }
        } else {
            emptyList()
        }
        onProgress(1f)
        merge(byId, identical, similar)
    }

    /**
     * Photos and videos only, each file once: the same file listed twice (two ids for one path)
     * must never be offered as its own duplicate.
     */
    internal fun candidates(media: List<GalleryMedia>): List<GalleryMedia> {
        val seen = HashSet<String>()
        return media.filter { m ->
            !m.isOtherFile && !m.isEncrypted && m.sizeBytes > 0L &&
                m.bucketId != AlbumIds.TRASH &&
                m.absolutePath?.let(::hasTrashMarker) != true &&
                seen.add(m.absolutePath?.lowercase() ?: m.uri.toString())
        }
    }

    /** Files with the same bytes: same size, then the same first and last pieces, then the same hash. */
    internal suspend fun identicalGroups(
        files: List<GalleryMedia>,
        open: (GalleryMedia) -> InputStream?,
        onProgress: (Float) -> Unit,
    ): List<List<GalleryMedia>> = withContext(Dispatchers.IO) {
        val sameSize = files.groupBy { it.sizeBytes }.values.filter { it.size > 1 }
        if (sameSize.isEmpty()) return@withContext emptyList()
        val total = sameSize.sumOf { it.size }.coerceAtLeast(1)
        val done = java.util.concurrent.atomic.AtomicInteger(0)
        val nextGroup = java.util.concurrent.atomic.AtomicInteger(0)
        val progressLock = Any()
        var lastReportedCompleted = 0
        val workers = minOf(4, sameSize.size)
        val byGroup = arrayOfNulls<List<List<GalleryMedia>>>(sameSize.size)
        coroutineScope {
            (0 until workers).map {
                async {
                    val pieceBuf = ByteArray(PIECE)
                    val fullBuf = ByteArray(128 * 1024)
                    while (true) {
                        val idx = nextGroup.getAndIncrement()
                        if (idx >= sameSize.size) break
                        val group = sameSize[idx]
                        ensureActive()
                        val pieces = group.map {
                            ensureActive()
                            it to piecesKey(it, open, pieceBuf)
                        }
                        val byPieces = pieces.groupBy { it.second?.key }.filterKeys { it != null }.values.filter { it.size > 1 }
                        val found = ArrayList<List<GalleryMedia>>()
                        for (candidates in byPieces) {
                            ensureActive()
                            // Whole files only where the pieces matched (usually the real copies). A file the
                            // first piece covered already has its whole-file hash.
                            val byHash = candidates.groupBy { (media, key) ->
                                key!!.let { if (it.wholeFile) it.key else fullHash(media, open, fullBuf) { ensureActive() } }
                            }.filterKeys { it != null }.values
                            byHash.filter { it.size > 1 }.forEach { same -> found.add(same.map { it.first }) }
                        }
                        if (found.isNotEmpty()) byGroup[idx] = found
                        val completed = done.addAndGet(group.size)
                        synchronized(progressLock) {
                            if (completed > lastReportedCompleted) {
                                lastReportedCompleted = completed
                                onProgress(completed.toFloat() / total)
                            }
                        }
                    }
                }
            }.awaitAll()
        }
        val result = ArrayList<List<GalleryMedia>>()
        for (list in byGroup) {
            if (list != null) result.addAll(list)
        }
        result
    }

    /** [key] hashes the first and last pieces; [wholeFile] when the first piece was all of the file. */
    private class PiecesKey(val key: String, val wholeFile: Boolean)

    private fun piecesKey(media: GalleryMedia, open: (GalleryMedia) -> InputStream?, buffer: ByteArray): PiecesKey? = runCatching {
        open(media)?.use { input ->
            val digest = MessageDigest.getInstance("SHA-256")
            val first = input.readFully(buffer)
            digest.update(buffer, 0, first)
            val tailStart = media.sizeBytes - PIECE
            var wholeFile = false
            if (tailStart > PIECE) {
                var toSkip = tailStart - PIECE
                while (toSkip > 0) {
                    val skipped = input.skip(toSkip)
                    if (skipped <= 0) break
                    toSkip -= skipped
                }
                digest.update(buffer, 0, input.readFully(buffer))
            } else if (media.sizeBytes <= PIECE) {
                // Only when nothing follows (the listed size can be stale): then the key is the
                // same SHA-256 the whole-file hash gives.
                wholeFile = first < PIECE || runCatching { input.read() < 0 }.getOrDefault(false)
            }
            PiecesKey(digest.digest().toHex(), wholeFile)
        }
    }.getOrNull()

    private inline fun fullHash(
        media: GalleryMedia,
        open: (GalleryMedia) -> InputStream?,
        buffer: ByteArray,
        checkActive: () -> Unit,
    ): String? {
        return try {
            open(media)?.use { input ->
                val digest = MessageDigest.getInstance("SHA-256")
                while (true) {
                    checkActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
                digest.digest().toHex()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    private fun InputStream.readFully(buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = read(buffer, total, buffer.size - total)
            if (read < 0) break
            total += read
        }
        return total
    }

    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    private fun ByteArray.toHex(): String {
        val out = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    /**
     * Pairs of ids whose cosine is at least [minCosine]. Every pair is first compared by 256-bit
     * signatures (random hyperplanes: the share of differing bits follows the angle), and only
     * pairs close enough there by their vectors: a library of tens of thousands of photos takes
     * seconds instead of minutes.
     */
    internal suspend fun similarPairs(
        e: Embeddings,
        minCosine: Float,
        allowed: (Long) -> Boolean,
        onProgress: (Float) -> Unit,
    ): List<Pair<Long, Long>> = coroutineScope {
        val slots = (0 until e.size).filter { allowed(e.ids[it]) }.toIntArray()
        val n = slots.size
        if (n < 2) return@coroutineScope emptyList()
        val signatures = signatures(e, slots)
        val maxBits = maxDifferingBits(minCosine)
        val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
        val totalPairs = n.toLong() * (n - 1) / 2
        val donePairs = java.util.concurrent.atomic.AtomicLong(0)
        val parts = (0 until workers).map { w ->
            async {
                val found = ArrayList<Pair<Long, Long>>()
                // Rows dealt out in turn: the early rows have the most pairs.
                var i = w
                while (i < n) {
                    ensureActive()
                    val si = i * WORDS
                    for (j in i + 1 until n) {
                        val sj = j * WORDS
                        var bits = 0
                        // Stops counting once past the limit (most pairs are far apart): same pairs kept.
                        var k = 0
                        while (k < WORDS && bits <= maxBits) {
                            bits += java.lang.Long.bitCount(signatures[si + k] xor signatures[sj + k])
                            k++
                        }
                        if (bits > maxBits) continue
                        if (cosine(e, slots[i], slots[j]) >= minCosine) found += e.ids[slots[i]] to e.ids[slots[j]]
                    }
                    val done = donePairs.addAndGet((n - 1 - i).toLong())
                    if (w == 0) onProgress(done.toFloat() / totalPairs)
                    i += workers
                }
                found
            }
        }
        parts.awaitAll().flatten()
    }

    private const val BITS = 256
    private const val WORDS = BITS / 64

    /** Largest number of differing signature bits for a pair at [minCosine], with a wide margin. */
    internal fun maxDifferingBits(minCosine: Float): Int {
        val p = acos(minCosine.toDouble().coerceIn(-1.0, 1.0)) / PI
        return ceil(BITS * p + 5 * sqrt(BITS * p * (1 - p))).toInt()
    }

    private suspend fun signatures(e: Embeddings, slots: IntArray): LongArray = coroutineScope {
        val random = java.util.Random(SIGNATURE_SEED)
        val planes = FloatArray(BITS * e.dim) { random.nextGaussian().toFloat() }
        val out = LongArray(slots.size * WORDS)
        val workers = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)
        (0 until workers).map { w ->
            async {
                // The photo's vector as floats once, not converted again for each of the 256 planes
                // (the same numbers, so the same signature).
                val dim = e.dim
                val limit4 = dim and 3.inv()
                val v = FloatArray(dim)
                var i = w
                while (i < slots.size) {
                    ensureActive()
                    val base = slots[i] * dim
                    for (d in 0 until dim) v[d] = e.vectors[base + d].toFloat()
                    for (b in 0 until BITS) {
                        val pb = b * dim
                        var a0 = 0f
                        var a1 = 0f
                        var a2 = 0f
                        var a3 = 0f
                        var d = 0
                        while (d < limit4) {
                            a0 += planes[pb + d] * v[d]
                            a1 += planes[pb + d + 1] * v[d + 1]
                            a2 += planes[pb + d + 2] * v[d + 2]
                            a3 += planes[pb + d + 3] * v[d + 3]
                            d += 4
                        }
                        var dot = (a0 + a1) + (a2 + a3)
                        while (d < dim) {
                            dot += planes[pb + d] * v[d]
                            d++
                        }
                        if (dot >= 0f) {
                            val word = i * WORDS + b / 64
                            out[word] = out[word] or (1L shl (b % 64))
                        }
                    }
                    i += workers
                }
            }
        }.awaitAll()
        out
    }

    private const val SIGNATURE_SEED = 0x5EED_A1E7L

    private fun cosine(e: Embeddings, a: Int, b: Int): Float {
        val dim = e.dim
        val ba = a * dim
        val bb = b * dim
        val vecs = e.vectors
        val limit4 = dim and 3.inv()
        var s0 = 0
        var s1 = 0
        var s2 = 0
        var s3 = 0
        var d = 0
        while (d < limit4) {
            s0 += vecs[ba + d] * vecs[bb + d]
            s1 += vecs[ba + d + 1] * vecs[bb + d + 1]
            s2 += vecs[ba + d + 2] * vecs[bb + d + 2]
            s3 += vecs[ba + d + 3] * vecs[bb + d + 3]
            d += 4
        }
        var dot = (s0 + s1) + (s2 + s3)
        while (d < dim) {
            dot += vecs[ba + d] * vecs[bb + d]
            d++
        }
        return dot * e.scales[a] * e.scales[b]
    }

    /** One group per set of linked files (same bytes or alike), the best copy first. */
    internal fun merge(
        byId: Map<Long, GalleryMedia>,
        identical: List<List<GalleryMedia>>,
        similar: List<Pair<Long, Long>>,
    ): List<Group> {
        val parent = HashMap<Long, Long>()
        fun root(x: Long): Long {
            var r = x
            while (true) {
                val p = parent[r]
                if (p == null || p == r) break
                r = p
            }
            // Shorter paths for the next look-ups.
            var c = x
            while (c != r) {
                val next = parent.getValue(c)
                parent[c] = r
                c = next
            }
            return r
        }
        fun union(a: Long, b: Long) {
            val ra = root(a)
            val rb = root(b)
            if (ra != rb) parent[ra] = rb
        }
        val sameBytes = HashMap<Long, Int>()
        identical.forEachIndexed { index, group ->
            group.forEach { sameBytes[it.id] = index }
            group.zipWithNext { a, b -> union(a.id, b.id) }
        }
        similar.forEach { (a, b) -> union(a, b) }
        val members = HashMap<Long, MutableList<GalleryMedia>>()
        (identical.flatten().map { it.id } + similar.flatMap { listOf(it.first, it.second) }).toSet().forEach { id ->
            val m = byId[id] ?: return@forEach
            members.getOrPut(root(id)) { ArrayList() } += m
        }
        return members.values
            .filter { it.size > 1 }
            .map { group ->
                val sorted = group.sortedWith(bestFirst)
                val firstSet = sameBytes[sorted.first().id]
                Group(sorted, identical = firstSet != null && sorted.all { sameBytes[it.id] == firstSet })
            }
            .sortedWith(compareByDescending<Group> { it.identical }.thenByDescending { it.items.first().capturedAtMs })
    }

    /** Most pixels, then the largest file, then the oldest (the original rather than a copy). */
    internal val bestFirst: Comparator<GalleryMedia> = compareByDescending<GalleryMedia> { it.width.toLong() * it.height }
        .thenByDescending { it.sizeBytes }
        .thenBy { it.capturedAtMs }
        .thenBy { it.id }
}
