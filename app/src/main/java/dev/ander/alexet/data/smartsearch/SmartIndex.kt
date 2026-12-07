package dev.ander.alexet.data.smartsearch

import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** An image embedding stored as int8 with one scale: value = vec[i] * scale. */
class QuantizedVector(val vec: ByteArray, val scale: Float) {
    companion object {
        fun of(values: FloatArray): QuantizedVector {
            var max = 0f
            for (v in values) {
                if (v.isFinite()) {
                    val a = abs(v)
                    if (a > max) max = a
                }
            }
            val scale = if (!max.isFinite() || max == 0f) 1f else max / 127f
            val out = ByteArray(values.size) { i ->
                val v = values[i]
                if (!v.isFinite()) {
                    0
                } else {
                    val scaled = v / scale
                    if (!scaled.isFinite()) 0 else scaled.roundToInt().coerceIn(-127, 127).toByte()
                }
            }
            return QuantizedVector(out, scale)
        }
    }
}

fun FloatArray.normalizedL2(): FloatArray {
    var sum = 0.0
    for (v in this) {
        if (v.isFinite()) sum += v.toDouble() * v.toDouble()
    }
    val norm = sqrt(sum).toFloat()
    if (!norm.isFinite() || norm == 0f) return FloatArray(size)
    return FloatArray(size) { i ->
        val v = this[i]
        if (v.isFinite()) v / norm else 0f
    }
}

/**
 * Every indexed image's embedding in memory (int8, ~0.8 KB each), searched by brute force:
 * the cosine of L2-normalized vectors is their dot product.
 */
class SmartIndex(val dim: Int, initialCapacity: Int = INITIAL) {
    class Hit(val id: Long, val score: Float)

    private val lock = ReentrantReadWriteLock()
    private val startCap = initialCapacity.coerceAtLeast(INITIAL)
    private var ids = LongArray(startCap)
    private var vecs = ByteArray(startCap * dim)
    private var scales = FloatArray(startCap)
    private val slotOf = HashMap<Long, Int>(startCap)
    @Volatile
    var size = 0
        private set

    fun contains(id: Long): Boolean = lock.read { id in slotOf }

    fun get(id: Long): QuantizedVector? = lock.read {
        val slot = slotOf[id] ?: return null
        val copy = ByteArray(dim)
        System.arraycopy(vecs, slot * dim, copy, 0, dim)
        QuantizedVector(copy, scales[slot])
    }

    fun put(id: Long, v: QuantizedVector) = lock.write {
        require(v.vec.size == dim) { "Vector size ${v.vec.size}, expected $dim" }
        val slot = slotOf[id] ?: run {
            ensureCapacity(size + 1)
            val s = size++
            slotOf[id] = s
            ids[s] = id
            s
        }
        System.arraycopy(v.vec, 0, vecs, slot * dim, dim)
        scales[slot] = v.scale
    }

    fun remove(id: Long) {
        lock.write {
            val slot = slotOf.remove(id) ?: return
            val last = --size
            if (slot != last) {
                ids[slot] = ids[last]
                scales[slot] = scales[last]
                System.arraycopy(vecs, last * dim, vecs, slot * dim, dim)
                slotOf[ids[slot]] = slot
            }
        }
    }

    fun clear() = lock.write {
        slotOf.clear()
        size = 0
        if (ids.size > INITIAL) {
            ids = LongArray(INITIAL)
            vecs = ByteArray(INITIAL * dim)
            scales = FloatArray(INITIAL)
        }
    }

    fun ids(): Set<Long> = lock.read { HashSet(slotOf.keys) }

    /** The [limit] best matches of a normalized [query] among the ids [allowed] accepts, best first. */
    fun search(query: FloatArray, limit: Int, minScore: Float = -1f, allowed: ((Long) -> Boolean)? = null): List<Hit> = lock.read {
        require(query.size == dim)
        if (limit <= 0 || size == 0) return emptyList()
        // Primitive min-heap avoids allocating a Hit object for every candidate above minScore.
        val cap = minOf(limit, size)
        val heapIds = LongArray(cap)
        val heapScores = FloatArray(cap)
        var heapSize = 0
        val d = dim
        val limit4 = d and 3.inv()
        val idsArr = ids
        val vecsArr = vecs
        val scalesArr = scales
        for (slot in 0 until size) {
            val id = idsArr[slot]
            if (allowed != null && !allowed(id)) continue
            var a0 = 0f
            var a1 = 0f
            var a2 = 0f
            var a3 = 0f
            val base = slot * d
            var i = 0
            while (i < limit4) {
                a0 += query[i] * vecsArr[base + i]
                a1 += query[i + 1] * vecsArr[base + i + 1]
                a2 += query[i + 2] * vecsArr[base + i + 2]
                a3 += query[i + 3] * vecsArr[base + i + 3]
                i += 4
            }
            var dot = (a0 + a1) + (a2 + a3)
            while (i < d) {
                dot += query[i] * vecsArr[base + i]
                i++
            }
            val score = dot * scalesArr[slot]
            if (!score.isFinite() || !(score >= minScore)) continue
            if (heapSize < cap) {
                var pos = heapSize++
                while (pos > 0) {
                    val parent = (pos - 1) ushr 1
                    if (heapScores[parent] <= score) break
                    heapScores[pos] = heapScores[parent]
                    heapIds[pos] = heapIds[parent]
                    pos = parent
                }
                heapScores[pos] = score
                heapIds[pos] = id
            } else if (score > heapScores[0]) {
                var pos = 0
                val half = heapSize ushr 1
                while (pos < half) {
                    var child = (pos shl 1) + 1
                    val right = child + 1
                    if (right < heapSize && heapScores[right] < heapScores[child]) child = right
                    if (score <= heapScores[child]) break
                    heapScores[pos] = heapScores[child]
                    heapIds[pos] = heapIds[child]
                    pos = child
                }
                heapScores[pos] = score
                heapIds[pos] = id
            }
        }
        val out = ArrayList<Hit>(heapSize)
        for (k in 0 until heapSize) out += Hit(heapIds[k], heapScores[k])
        out.sortByDescending { it.score }
        out
    }

    /** A copy of every entry, for work that takes long (the index keeps being updated meanwhile). */
    fun snapshot(): dev.ander.alexet.data.DuplicateFinder.Embeddings = lock.read {
        dev.ander.alexet.data.DuplicateFinder.Embeddings(
            ids = ids.copyOf(size),
            vectors = vecs.copyOf(size * dim),
            scales = scales.copyOf(size),
            dim = dim,
        )
    }

    private fun ensureCapacity(n: Int) {
        if (n <= ids.size) return
        val cap = maxOf(n, ids.size * 2)
        ids = ids.copyOf(cap)
        scales = scales.copyOf(cap)
        vecs = vecs.copyOf(cap * dim)
    }

    private companion object {
        const val INITIAL = 256
    }
}
