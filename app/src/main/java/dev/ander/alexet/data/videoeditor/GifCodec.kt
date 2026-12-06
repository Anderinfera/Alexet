package dev.ander.alexet.data.videoeditor

import java.io.OutputStream

/** Pure parts of the GIF encoder: palette quantization and LZW image data. */
internal object GifCodec {

    /** [transparentIndex]: the palette entry left for see-through pixels, -1 when there are none. */
    class Indexed(
        val palette: ByteArray,
        val indices: ByteArray,
        val transparentIndex: Int = -1,
        val colorTableSizeBits: Int = 7,
        val lzwMinCodeSize: Int = 8,
    )

    internal fun colorDistSq(c1: Int, c2: Int): Int {
        val dr = ((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF)
        val dg = ((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF)
        val db = (c1 and 0xFF) - (c2 and 0xFF)
        return dr * dr * 2 + dg * dg * 4 + db * db * 3
    }

    /**
     * Median cut over a 15-bit color histogram: boxes are split at the population median of their
     * longest axis until there are [maxColors] (or nothing left to split); each box becomes the average of
     * its colors. Pixels map to the nearest palette entry, memoized per 15-bit color.
     * With [keepTransparency], pixels under half alpha get the last palette entry (and colors the rest).
     */
    /**
     * Work arrays an encoder keeps for all its frames (two 128 KB tables and the index array were
     * made again for every frame). The [Indexed.indices] made with them is reused by the next call.
     */
    class Buffers {
        internal val hist = IntArray(32768)
        internal val lookup = IntArray(32768) { -1 }
        internal var indices = ByteArray(0)
        internal val countBuckets = IntArray(32)
        internal val sortTmp = IntArray(32768)
        internal val lzwHtab = IntArray(5003)
        internal val lzwCodetab = IntArray(5003)
        internal val lzwHtabGen = IntArray(5003)
        internal var lzwGen = 0
        internal val lzwBlock = ByteArray(256)
    }

    fun quantize(
        argb: IntArray,
        keepTransparency: Boolean = false,
        buffers: Buffers? = null,
        maxColors: Int = 256,
        width: Int = 0,
        spatialMaxDist: Int = 0,
        length: Int = argb.size,
    ): Indexed {
        val nPixels = length.coerceIn(0, argb.size)
        val clampedMax = maxColors.coerceIn(4, 256)
        var sizeBits = 1
        while (sizeBits < 7 && (1 shl (sizeBits + 1)) < clampedMax) {
            sizeBits++
        }
        val tableSize = 1 shl (sizeBits + 1)
        val lzwMinCodeSize = maxOf(2, sizeBits + 1)
        var hasTransparent = false
        if (keepTransparency) {
            for (i in 0 until nPixels) {
                if ((argb[i] ushr 24) < 128) {
                    hasTransparent = true
                    break
                }
            }
        }
        val transparentIndex = if (hasTransparent) tableSize - 1 else -1
        val colorLimit = if (hasTransparent) minOf(clampedMax, tableSize - 1) else clampedMax
        val hist = buffers?.hist ?: IntArray(32768)
        for (i in 0 until nPixels) {
            val c = argb[i]
            if (!hasTransparent || (c ushr 24) >= 128) hist[key(c)]++
        }

        var colorCount = 0
        for (h in hist) if (h > 0) colorCount++
        val colors = IntArray(colorCount)
        var n = 0
        for (k in hist.indices) if (hist[k] > 0) colors[n++] = k

        val countBuckets = buffers?.countBuckets ?: IntArray(32)
        val sortTmp = buffers?.sortTmp ?: IntArray(colorCount)

        val boxes = ArrayList<IntArray>() // [start, end) ranges into `colors`
        // Score (range x population) and longest axis per box, worked out once per box: they were
        // recomputed for every box on each of the up to 255 splits, for every frame.
        val scores = ArrayList<Long>()
        val axes = ArrayList<Int>()
        fun addBox(box: IntArray, at: Int = boxes.size) {
            val (range, axis) = rangeOf(colors, box)
            val score = if (box[1] - box[0] < 2) 0L else range.toLong() * population(hist, colors, box)
            if (at == boxes.size) {
                boxes += box
                scores += score
                axes += axis
            } else {
                boxes[at] = box
                scores[at] = score
                axes[at] = axis
            }
        }
        addBox(intArrayOf(0, colorCount))
        while (boxes.size < colorLimit) {
            var best = -1
            var bestScore = 0L
            for (b in boxes.indices) {
                val score = scores[b]
                if (score > bestScore) {
                    bestScore = score
                    best = b
                }
            }
            if (best < 0) break
            val box = boxes[best]
            val axis = axes[best]
            sortByAxis(colors, box[0], box[1], axis, countBuckets, sortTmp)
            val half = population(hist, colors, box) / 2
            var acc = 0L
            var split = box[1] - 1
            for (i in box[0] until box[1] - 1) {
                acc += hist[colors[i]]
                if (acc >= half) {
                    split = i + 1
                    break
                }
            }
            addBox(intArrayOf(box[0], split), at = best)
            addBox(intArrayOf(split, box[1]))
        }

        val palette = ByteArray(tableSize * 3)
        val palSize = boxes.size
        val pr = IntArray(palSize)
        val pg = IntArray(palSize)
        val pb = IntArray(palSize)
        for ((b, box) in boxes.withIndex()) {
            var r = 0L
            var g = 0L
            var bl = 0L
            var w = 0L
            for (i in box[0] until box[1]) {
                val k = colors[i]
                val h = hist[k].toLong()
                r += expand((k shr 10) and 31) * h
                g += expand((k shr 5) and 31) * h
                bl += expand(k and 31) * h
                w += h
            }
            if (w == 0L) w = 1
            pr[b] = (r / w).toInt()
            pg[b] = (g / w).toInt()
            pb[b] = (bl / w).toInt()
            palette[b * 3] = pr[b].toByte()
            palette[b * 3 + 1] = pg[b].toByte()
            palette[b * 3 + 2] = pb[b].toByte()
        }

        // Order palette indices by green channel (highest weight = 4) for pruned nearest-color search.
        val gOrder = IntArray(palSize) { it }
        for (i in 1 until palSize) {
            val cur = gOrder[i]
            val curG = pg[cur]
            var j = i - 1
            while (j >= 0 && pg[gOrder[j]] > curG) {
                gOrder[j + 1] = gOrder[j]
                j--
            }
            gOrder[j + 1] = cur
        }
        val spr = IntArray(palSize) { pr[gOrder[it]] }
        val spg = IntArray(palSize) { pg[gOrder[it]] }
        val spb = IntArray(palSize) { pb[gOrder[it]] }

        val lookup = buffers?.lookup ?: IntArray(32768) { -1 }
        val indices = if (buffers != null) {
            buffers.indices.takeIf { it.size >= nPixels } ?: ByteArray(nPixels).also { buffers.indices = it }
        } else {
            ByteArray(nPixels)
        }
        var col = 0
        var lastIdx = -1
        var lastR = 0
        var lastG = 0
        var lastB = 0
        for (i in 0 until nPixels) {
            if (width > 0 && col == width) {
                col = 0
                lastIdx = -1
            }
            val c = argb[i]
            if (hasTransparent && (c ushr 24) < 128) {
                indices[i] = transparentIndex.toByte()
                lastIdx = -1
                col++
                continue
            }
            if (spatialMaxDist > 0 && lastIdx >= 0) {
                val dr = ((c shr 16) and 0xFF) - lastR
                val dg = ((c shr 8) and 0xFF) - lastG
                val db = (c and 0xFF) - lastB
                if (dr * dr * 2 + dg * dg * 4 + db * db * 3 <= spatialMaxDist) {
                    indices[i] = lastIdx.toByte()
                    col++
                    continue
                }
            }
            val k = key(c)
            var idx = lookup[k]
            if (idx < 0) {
                val r = expand((k shr 10) and 31)
                val g = expand((k shr 5) and 31)
                val bl = expand(k and 31)
                // Binary search starting position by green channel, then expand outward with 4*dg^2 pruning.
                var lo = 0
                var hi = palSize - 1
                while (lo < hi) {
                    val mid = (lo + hi) ushr 1
                    if (spg[mid] < g) lo = mid + 1 else hi = mid
                }
                var bestD = Int.MAX_VALUE
                idx = 0
                var left = lo - 1
                var right = lo
                while (left >= 0 || right < palSize) {
                    if (right < palSize) {
                        val dg = spg[right] - g
                        val dg4 = dg * dg * 4
                        if (dg4 > bestD) {
                            right = palSize
                        } else {
                            val dr = spr[right] - r
                            val db = spb[right] - bl
                            val d = dr * dr * 2 + dg4 + db * db * 3
                            val orig = gOrder[right]
                            if (d < bestD || (d == bestD && orig < idx)) {
                                bestD = d
                                idx = orig
                            }
                            right++
                        }
                    }
                    if (left >= 0) {
                        val dg = spg[left] - g
                        val dg4 = dg * dg * 4
                        if (dg4 > bestD) {
                            left = -1
                        } else {
                            val dr = spr[left] - r
                            val db = spb[left] - bl
                            val d = dr * dr * 2 + dg4 + db * db * 3
                            val orig = gOrder[left]
                            if (d < bestD || (d == bestD && orig < idx)) {
                                bestD = d
                                idx = orig
                            }
                            left--
                        }
                    }
                }
                lookup[k] = idx
            }
            indices[i] = idx.toByte()
            lastIdx = idx
            lastR = pr[idx]
            lastG = pg[idx]
            lastB = pb[idx]
            col++
        }
        // Sparse cleanup: only clear keys touched by this frame instead of zeroing 256 KB every frame.
        if (buffers != null) {
            for (i in 0 until colorCount) {
                val k = colors[i]
                hist[k] = 0
                lookup[k] = -1
            }
        }
        return Indexed(palette, indices, transparentIndex, sizeBits, lzwMinCodeSize)
    }

    private fun key(c: Int): Int = ((c shr 19) and 31 shl 10) or ((c shr 11) and 31 shl 5) or ((c shr 3) and 31)

    private fun expand(v: Int): Int = (v shl 3) or (v shr 2)

    private fun population(hist: IntArray, colors: IntArray, box: IntArray): Long {
        var p = 0L
        for (i in box[0] until box[1]) p += hist[colors[i]]
        return p
    }

    /** (largest channel range, its axis: 0 = r, 1 = g, 2 = b). */
    private fun rangeOf(colors: IntArray, box: IntArray): Pair<Int, Int> {
        var minR = 31; var maxR = 0; var minG = 31; var maxG = 0; var minB = 31; var maxB = 0
        for (i in box[0] until box[1]) {
            val k = colors[i]
            val r = (k shr 10) and 31
            val g = (k shr 5) and 31
            val b = k and 31
            if (r < minR) minR = r
            if (r > maxR) maxR = r
            if (g < minG) minG = g
            if (g > maxG) maxG = g
            if (b < minB) minB = b
            if (b > maxB) maxB = b
        }
        val rr = maxR - minR
        val gr = maxG - minG
        val br = maxB - minB
        return when {
            gr >= rr && gr >= br -> gr to 1
            rr >= br -> rr to 0
            else -> br to 2
        }
    }

    private fun sortByAxis(colors: IntArray, from: Int, to: Int, axis: Int, counts: IntArray, tmp: IntArray) {
        val len = to - from
        if (len <= 1) return
        val shift = when (axis) {
            0 -> 10
            1 -> 5
            else -> 0
        }
        // 32-bucket counting sort (5-bit channel axis): O(n) with zero per-split allocations.
        counts.fill(0)
        for (i in from until to) {
            counts[(colors[i] shr shift) and 31]++
        }
        var sum = 0
        for (b in 0 until 32) {
            val c = counts[b]
            counts[b] = sum
            sum += c
        }
        for (i in from until to) {
            val v = colors[i]
            val bucket = (v shr shift) and 31
            tmp[counts[bucket]++] = v
        }
        System.arraycopy(tmp, 0, colors, from, len)
    }

    /**
     * GIF LZW image data for 8-bit [indices]: code size byte, sub-blocks, terminator. Follows the
     * reference GIF compressor: the code width grows when the next code to be assigned no longer
     * fits, checked after each code is written, as decoders expect.
     */
    fun writeLzw(
        indices: ByteArray,
        os: OutputStream,
        initCodeSize: Int = 8,
        length: Int = indices.size,
        buffers: Buffers? = null,
    ) {
        LzwWriter(indices, initCodeSize.coerceIn(2, 8), length.coerceIn(0, indices.size), buffers).write(os)
    }

    private class LzwWriter(
        private val pixels: ByteArray,
        private val initCodeSize: Int,
        private val length: Int,
        private val buffers: Buffers?,
    ) {
        private val maxBits = 12
        private val maxMaxCode = 1 shl maxBits
        private val hsize = 5003
        private val htab = buffers?.lzwHtab ?: IntArray(hsize)
        private val codetab = buffers?.lzwCodetab ?: IntArray(hsize)
        private val htabGen = buffers?.lzwHtabGen ?: IntArray(hsize)
        private var gen = buffers?.lzwGen ?: 0

        private var nBits = 0
        private var maxCode = 0
        private var initBits = 0
        private var clearCode = 0
        private var eofCode = 0
        private var freeEnt = 0
        private var clearFlag = false

        private var curAccum = 0
        private var curBits = 0
        private val block = buffers?.lzwBlock ?: ByteArray(256)
        private var blockLen = 0

        private fun nextGeneration() {
            gen++
            if (gen <= 0) {
                htabGen.fill(0)
                gen = 1
            }
            buffers?.lzwGen = gen
        }

        fun write(os: OutputStream) {
            os.write(initCodeSize)
            initBits = initCodeSize + 1
            nBits = initBits
            maxCode = (1 shl nBits) - 1
            clearCode = 1 shl initCodeSize
            eofCode = clearCode + 1
            freeEnt = clearCode + 2
            nextGeneration()

            output(clearCode, os)
            if (length == 0) {
                output(eofCode, os)
                os.write(0)
                return
            }
            var ent = pixels[0].toInt() and 0xFF
            val hshift = 4 // 8 - log2 steps of hsize up to 65536
            var p = 1
            outer@ while (p < length) {
                val c = pixels[p++].toInt() and 0xFF
                val fcode = (c shl maxBits) + ent
                var i = (c shl hshift) xor ent
                if (htabGen[i] == gen) {
                    if (htab[i] == fcode) {
                        ent = codetab[i]
                        continue
                    }
                    var disp = hsize - i
                    if (i == 0) disp = 1
                    do {
                        i -= disp
                        if (i < 0) i += hsize
                        if (htabGen[i] == gen && htab[i] == fcode) {
                            ent = codetab[i]
                            continue@outer
                        }
                    } while (htabGen[i] == gen)
                }
                output(ent, os)
                ent = c
                if (freeEnt < maxMaxCode) {
                    codetab[i] = freeEnt++
                    htab[i] = fcode
                    htabGen[i] = gen
                } else {
                    nextGeneration()
                    freeEnt = clearCode + 2
                    clearFlag = true
                    output(clearCode, os)
                }
            }
            output(ent, os)
            output(eofCode, os)
            os.write(0)
        }

        private fun output(code: Int, os: OutputStream) {
            curAccum = if (curBits > 0) curAccum or (code shl curBits) else code
            curBits += nBits
            while (curBits >= 8) {
                byteOut(curAccum and 0xFF, os)
                curAccum = curAccum ushr 8
                curBits -= 8
            }
            if (freeEnt > maxCode || clearFlag) {
                if (clearFlag) {
                    nBits = initBits
                    maxCode = (1 shl nBits) - 1
                    clearFlag = false
                } else {
                    nBits++
                    maxCode = if (nBits == maxBits) maxMaxCode else (1 shl nBits) - 1
                }
            }
            if (code == eofCode) {
                while (curBits > 0) {
                    byteOut(curAccum and 0xFF, os)
                    curAccum = curAccum ushr 8
                    curBits -= 8
                }
                flushBlock(os)
            }
        }

        private fun byteOut(b: Int, os: OutputStream) {
            block[blockLen++] = b.toByte()
            if (blockLen >= 254) flushBlock(os)
        }

        private fun flushBlock(os: OutputStream) {
            if (blockLen > 0) {
                os.write(blockLen)
                os.write(block, 0, blockLen)
                blockLen = 0
            }
        }
    }
}
