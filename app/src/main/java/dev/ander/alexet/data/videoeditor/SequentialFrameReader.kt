package dev.ander.alexet.data.videoeditor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * The frames of one video, decoded once from start to end, for the GIF export. Asked for at
 * increasing times, it decodes forward and turns only the frames asked for into bitmaps, straight
 * at the wanted size and turned upright. MediaMetadataRetriever decoded from the previous keyframe
 * for every single frame, so a minute of video took minutes.
 *
 * Throws [UnsupportedOperationException] for what it can't read (no video track, not 8-bit YUV);
 * the export then reads that clip the old way.
 */
internal class SequentialFrameReader(context: Context, uri: Uri, path: String?) : Closeable {
    private val extractor = MediaExtractor()
    private val codec: MediaCodec
    /** Clockwise turn the video is shown with. */
    private val rotation: Int
    private val bt709: Boolean
    private val fullRange: Boolean
    private val info = MediaCodec.BufferInfo()
    private var inputDone = false

    /** The last frame turned into a bitmap (owned here, valid until the next call) and its time. */
    private var lastBitmap: Bitmap? = null
    private var lastPts = UNSET
    private var lastDecodedPts = UNSET
    private var frameUs = DEFAULT_FRAME_US
    private var argb = IntArray(0)
    private val yuvScratch = YuvScratch()

    init {
        try {
            if (path != null && File(path).canRead()) extractor.setDataSource(path) else extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: throw UnsupportedOperationException("No video track")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            rotation = if (format.containsKey(MediaFormat.KEY_ROTATION)) Math.floorMod(format.getInteger(MediaFormat.KEY_ROTATION), 360) else 0
            val height = if (format.containsKey(MediaFormat.KEY_HEIGHT)) format.getInteger(MediaFormat.KEY_HEIGHT) else 0
            bt709 = if (format.containsKey(MediaFormat.KEY_COLOR_STANDARD)) {
                format.getInteger(MediaFormat.KEY_COLOR_STANDARD) == MediaFormat.COLOR_STANDARD_BT709
            } else {
                height >= 720
            }
            fullRange = format.containsKey(MediaFormat.KEY_COLOR_RANGE) &&
                format.getInteger(MediaFormat.KEY_COLOR_RANGE) == MediaFormat.COLOR_RANGE_FULL
            if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                val fps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                    .getOrElse { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                if (fps > 1f) frameUs = (1_000_000f / fps).toLong()
            }
            val mime = format.getString(MediaFormat.KEY_MIME) ?: throw UnsupportedOperationException("No MIME type")
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            codec = MediaCodec.createDecoderByType(mime)
            try {
                // Request max throughput / non-realtime priority for offline GIF export; retry
                // without these hints on strict codecs that reject KEY_OPERATING_RATE.
                val configured = try {
                    format.setInteger(MediaFormat.KEY_OPERATING_RATE, Short.MAX_VALUE.toInt())
                    format.setInteger(MediaFormat.KEY_PRIORITY, 1)
                    codec.configure(format, null, null, 0)
                    true
                } catch (_: Exception) {
                    false
                }
                if (!configured) {
                    runCatching { codec.reset() }
                    val fallbackFormat = extractor.getTrackFormat(track)
                    fallbackFormat.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                    codec.configure(fallbackFormat, null, null, 0)
                }
                codec.start()
            } catch (e: Exception) {
                codec.release()
                throw e
            }
        } catch (e: Throwable) {
            extractor.release()
            throw e
        }
    }

    /**
     * The frame shown at [timeUs] (the nearest one), at most [maxDim] px on its longer side; null
     * when the video has none there. The bitmap belongs to this reader until the next call.
     */
    fun frameAt(timeUs: Long, maxDim: Int, isActive: () -> Boolean = { true }): Bitmap? {
        val half = frameUs / 2
        val last = lastBitmap
        if (last != null && timeUs >= lastPts - half && timeUs < lastPts + half) return last
        // Backwards, or far ahead: from the keyframe before it (decoding all the way would cost more).
        if (lastDecodedPts == UNSET || timeUs < lastDecodedPts - half || timeUs - lastDecodedPts > SEEK_AHEAD_US) seek(timeUs)
        var idle = 0
        while (true) {
            if (!isActive() || Thread.currentThread().isInterrupted) {
                throw kotlinx.coroutines.CancellationException("Frame decode cancelled")
            }
            val fed = if (!inputDone) feed() else false
            val index = codec.dequeueOutputBuffer(info, DEQUEUE_TIMEOUT_US)
            if (index >= 0) {
                idle = 0
                val end = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                val pts = info.presentationTimeUs
                if (info.size > 0) {
                    if (lastDecodedPts != UNSET && pts > lastDecodedPts) frameUs = (pts - lastDecodedPts).coerceIn(MIN_FRAME_US, MAX_FRAME_US)
                    lastDecodedPts = pts
                    if (pts >= timeUs - frameUs / 2) {
                        val bitmap = try {
                            convert(index, maxDim)
                        } finally {
                            codec.releaseOutputBuffer(index, false)
                        }
                        if (lastBitmap !== bitmap) {
                            lastBitmap?.recycle()
                            lastBitmap = bitmap
                        }
                        lastPts = pts
                        return bitmap
                    }
                }
                codec.releaseOutputBuffer(index, false)
                // Past its end: the last frame stays on, as with the retriever.
                if (end) return lastBitmap
            } else if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (fed) {
                    idle = 0
                } else if (++idle > MAX_IDLE_POLLS) {
                    if (inputDone) return lastBitmap
                    throw IllegalStateException("Decoder stalled without output")
                }
            } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                idle = 0
            }
        }
    }

    private fun seek(timeUs: Long) {
        extractor.seekTo(timeUs.coerceAtLeast(0L), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
        codec.flush()
        inputDone = false
        lastDecodedPts = UNSET
    }

    private fun feed(): Boolean {
        var fed = false
        // Non-blocking (timeout 0): never stall 10 ms waiting for input while output buffers are ready.
        while (!inputDone) {
            val index = codec.dequeueInputBuffer(0L)
            if (index < 0) return fed
            val buffer = codec.getInputBuffer(index) ?: return fed
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) {
                codec.queueInputBuffer(index, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputDone = true
                return true
            } else {
                codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                extractor.advance()
                fed = true
            }
        }
        return fed
    }

    private fun convert(index: Int, maxDim: Int): Bitmap {
        val image = codec.getOutputImage(index) ?: throw UnsupportedOperationException("No output image")
        image.use {
            if (image.format != ImageFormat.YUV_420_888) throw UnsupportedOperationException("Frame format ${image.format}")
            val crop = image.cropRect
            val srcW = crop.width()
            val srcH = crop.height()
            val swapped = rotation == 90 || rotation == 270
            val shownW = if (swapped) srcH else srcW
            val shownH = if (swapped) srcW else srcH
            val scale = minOf(1f, maxDim.toFloat() / maxOf(shownW, shownH))
            val outW = (shownW * scale).roundToInt().coerceAtLeast(1)
            val outH = (shownH * scale).roundToInt().coerceAtLeast(1)
            if (argb.size != outW * outH) argb = IntArray(outW * outH)
            val (y, u, v) = image.planes
            yuvToArgb(
                YuvFrame(
                    y = y.buffer, yRowStride = y.rowStride, yPixelStride = y.pixelStride,
                    u = u.buffer, v = v.buffer, uvRowStride = u.rowStride, uvPixelStride = u.pixelStride,
                    left = crop.left, top = crop.top, width = srcW, height = srcH,
                    bt709 = bt709, fullRange = fullRange,
                ),
                rotation, outW, outH, argb, yuvScratch,
            )
            val reuse = lastBitmap?.takeIf { !it.isRecycled && it.isMutable && it.width == outW && it.height == outH }
            val outBmp = reuse ?: Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            outBmp.setPixels(argb, 0, outW, 0, 0, outW, outH)
            return outBmp
        }
    }

    override fun close() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { extractor.release() }
        lastBitmap?.recycle()
        lastBitmap = null
        argb = IntArray(0)
        yuvScratch.clear()
    }

    private companion object {
        const val UNSET = Long.MIN_VALUE
        const val DEFAULT_FRAME_US = 33_333L
        const val MIN_FRAME_US = 2_000L
        const val MAX_FRAME_US = 1_000_000L
        const val SEEK_AHEAD_US = 3_000_000L
        const val DEQUEUE_TIMEOUT_US = 10_000L
        /** About a second without output after the end of the input: nothing more comes. */
        const val MAX_IDLE_POLLS = 100
    }
}

/** One decoded YUV 4:2:0 frame's planes and its visible part. */
internal class YuvFrame(
    val y: ByteBuffer,
    val yRowStride: Int,
    val yPixelStride: Int,
    val u: ByteBuffer,
    val v: ByteBuffer,
    val uvRowStride: Int,
    val uvPixelStride: Int,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val bt709: Boolean,
    val fullRange: Boolean,
)

/** Reusable grow-only scratch buffers for [yuvToArgb] to avoid multi-MB per-frame allocations. */
internal class YuvScratch {
    internal var y = ByteArray(0)
    internal var u = ByteArray(0)
    internal var v = ByteArray(0)
    internal var sx = IntArray(0)
    internal var sy = IntArray(0)

    internal fun readY(buf: ByteBuffer): ByteArray = copyPlaneBuffer(buf, y).also { y = it }
    internal fun readU(buf: ByteBuffer): ByteArray = copyPlaneBuffer(buf, u).also { u = it }
    internal fun readV(buf: ByteBuffer): ByteArray = copyPlaneBuffer(buf, v).also { v = it }

    internal fun sxTable(size: Int): IntArray = (if (sx.size >= size) sx else IntArray(size)).also { sx = it }
    internal fun syTable(size: Int): IntArray = (if (sy.size >= size) sy else IntArray(size)).also { sy = it }

    internal fun clear() {
        y = ByteArray(0)
        u = ByteArray(0)
        v = ByteArray(0)
        sx = IntArray(0)
        sy = IntArray(0)
    }
}

private fun copyPlaneBuffer(buf: ByteBuffer, reuse: ByteArray?): ByteArray {
    val dup = buf.duplicate()
    val len = dup.limit()
    dup.position(0)
    val arr = if (reuse != null && reuse.size >= len) reuse else ByteArray(len)
    dup.get(arr, 0, len)
    return arr
}

/**
 * [frame] as [outW] x [outH] ARGB pixels into [out], turned clockwise by [rotation] (0/90/180/270,
 * so [outW] x [outH] is the turned size) and scaled by taking the nearest pixel.
 * Uses Q14 fixed-point integer arithmetic and bulk byte-array plane snapshots.
 */
internal fun yuvToArgb(
    frame: YuvFrame,
    rotation: Int,
    outW: Int,
    outH: Int,
    out: IntArray,
    scratch: YuvScratch? = null,
) {
    val swapped = rotation == 90 || rotation == 270
    // The scaled frame before turning.
    val scaledW = if (swapped) outH else outW
    val scaledH = if (swapped) outW else outH
    val yOffset = if (frame.fullRange) 0 else 16
    val yScaleF = if (frame.fullRange) 1f else 255f / 219f
    val cScaleF = if (frame.fullRange) 1f else 255f / 224f
    val rvF = (if (frame.bt709) 1.5748f else 1.402f) * cScaleF
    val guF = (if (frame.bt709) 0.1873f else 0.3441f) * cScaleF
    val gvF = (if (frame.bt709) 0.4681f else 0.7141f) * cScaleF
    val buF = (if (frame.bt709) 1.8556f else 1.772f) * cScaleF

    // Q14 fixed-point coefficients (scale = 16384 = 1 shl 14) with +8192 rounding bias.
    val yMul = (yScaleF * 16384f).roundToInt()
    val rvQ = (rvF * 16384f).roundToInt()
    val guQ = (guF * 16384f).roundToInt()
    val gvQ = (gvF * 16384f).roundToInt()
    val buQ = (buF * 16384f).roundToInt()

    // Bulk copy plane ByteBuffers once (reusing scratch arrays when provided) to avoid per-pixel JNI calls.
    val yArr = scratch?.readY(frame.y) ?: copyPlaneBuffer(frame.y, null)
    val uArr = scratch?.readU(frame.u) ?: copyPlaneBuffer(frame.u, null)
    val vArr = scratch?.readV(frame.v) ?: copyPlaneBuffer(frame.v, null)
    val yRowStride = frame.yRowStride
    val yPixelStride = frame.yPixelStride
    val uvRowStride = frame.uvRowStride
    val uvPixelStride = frame.uvPixelStride
    val left = frame.left
    val top = frame.top
    val fw = frame.width
    val fh = frame.height
    val maxX = fw - 1
    val maxY = fh - 1

    // Precompute source X/Y coordinate tables for scaledW and scaledH.
    val sxTable = scratch?.sxTable(scaledW) ?: IntArray(scaledW)
    for (x in 0 until scaledW) sxTable[x] = left + (x * fw / scaledW).coerceIn(0, maxX)
    val syTable = scratch?.syTable(scaledH) ?: IntArray(scaledH)
    for (y in 0 until scaledH) syTable[y] = top + (y * fh / scaledH).coerceIn(0, maxY)

    for (oy in 0 until outH) {
        val outRow = oy * outW
        for (ox in 0 until outW) {
            val sx: Int
            val sy: Int
            when (rotation) {
                90 -> {
                    sx = sxTable[oy]
                    sy = syTable[scaledH - 1 - ox]
                }
                180 -> {
                    sx = sxTable[scaledW - 1 - ox]
                    sy = syTable[scaledH - 1 - oy]
                }
                270 -> {
                    sx = sxTable[scaledW - 1 - oy]
                    sy = syTable[ox]
                }
                else -> {
                    sx = sxTable[ox]
                    sy = syTable[oy]
                }
            }
            val yVal = ((yArr[sy * yRowStride + sx * yPixelStride].toInt() and 0xFF) - yOffset) * yMul + 8192
            val cIdx = (sy ushr 1) * uvRowStride + (sx ushr 1) * uvPixelStride
            val uVal = (uArr[cIdx].toInt() and 0xFF) - 128
            val vVal = (vArr[cIdx].toInt() and 0xFF) - 128
            var r = (yVal + rvQ * vVal) shr 14
            var g = (yVal - guQ * uVal - gvQ * vVal) shr 14
            var b = (yVal + buQ * uVal) shr 14
            if (r < 0) r = 0 else if (r > 255) r = 255
            if (g < 0) g = 0 else if (g > 255) g = 255
            if (b < 0) b = 0 else if (b > 255) b = 255
            out[outRow + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
}
