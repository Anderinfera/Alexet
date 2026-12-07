package dev.ander.alexet.data.videoeditor

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import kotlin.math.abs

class YuvToArgbTest {

    /** A [w] x [h] frame: Y per pixel, one U/V per 2x2 block (planar, pixel stride 1). */
    private fun frame(w: Int, h: Int, y: IntArray, u: IntArray, v: IntArray, bt709: Boolean = false, fullRange: Boolean = false) = YuvFrame(
        y = ByteBuffer.wrap(ByteArray(y.size) { y[it].toByte() }),
        yRowStride = w,
        yPixelStride = 1,
        u = ByteBuffer.wrap(ByteArray(u.size) { u[it].toByte() }),
        v = ByteBuffer.wrap(ByteArray(v.size) { v[it].toByte() }),
        uvRowStride = (w + 1) / 2,
        uvPixelStride = 1,
        left = 0,
        top = 0,
        width = w,
        height = h,
        bt709 = bt709,
        fullRange = fullRange,
    )

    private fun rgb(c: Int) = Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)

    private fun assertColor(expected: Triple<Int, Int, Int>, actual: Int, tolerance: Int = 3) {
        val (r, g, b) = rgb(actual)
        assertTrue("expected $expected, got ${rgb(actual)}", abs(r - expected.first) <= tolerance && abs(g - expected.second) <= tolerance && abs(b - expected.third) <= tolerance)
        assertEquals(0xFF, (actual ushr 24) and 0xFF)
    }

    @Test
    fun limitedRangeWhiteBlackAndRed() {
        // BT.601 limited range: white, black, and pure red (Y 81, U 90, V 240) in its own block.
        val f = frame(
            4, 2,
            y = intArrayOf(235, 16, 81, 81, 235, 16, 81, 81),
            u = intArrayOf(128, 90),
            v = intArrayOf(128, 240),
        )
        val out = IntArray(8)
        yuvToArgb(f, 0, 4, 2, out)
        assertColor(Triple(255, 255, 255), out[0])
        assertColor(Triple(0, 0, 0), out[1])
        assertColor(Triple(255, 0, 0), out[2])
        assertColor(Triple(255, 0, 0), out[7])
    }

    @Test
    fun fullRangeBt709Grey() {
        val f = frame(2, 2, y = intArrayOf(128, 128, 128, 128), u = intArrayOf(128), v = intArrayOf(128), bt709 = true, fullRange = true)
        val out = IntArray(4)
        yuvToArgb(f, 0, 2, 2, out)
        for (c in out) assertColor(Triple(128, 128, 128), c, tolerance = 1)
    }

    @Test
    fun turnedClockwiseLikeTheVideoIsShown() {
        // Left column white, right column black; turned 90 degrees the left side is on top.
        val f = frame(2, 2, y = intArrayOf(235, 16, 235, 16), u = intArrayOf(128), v = intArrayOf(128))
        val out = IntArray(4)
        yuvToArgb(f, 90, 2, 2, out)
        assertColor(Triple(255, 255, 255), out[0])
        assertColor(Triple(255, 255, 255), out[1])
        assertColor(Triple(0, 0, 0), out[2])
        assertColor(Triple(0, 0, 0), out[3])
        yuvToArgb(f, 180, 2, 2, out)
        assertColor(Triple(0, 0, 0), out[0])
        assertColor(Triple(255, 255, 255), out[1])
        yuvToArgb(f, 270, 2, 2, out)
        assertColor(Triple(0, 0, 0), out[0])
        assertColor(Triple(255, 255, 255), out[2])
    }

    @Test
    fun scaledDownByTakingTheNearestPixel() {
        // 4x2: white, white, black, black in each row -> 2x1: white, black.
        val f = frame(4, 2, y = intArrayOf(235, 235, 16, 16, 235, 235, 16, 16), u = intArrayOf(128, 128), v = intArrayOf(128, 128))
        val out = IntArray(2)
        yuvToArgb(f, 0, 2, 1, out)
        assertColor(Triple(255, 255, 255), out[0])
        assertColor(Triple(0, 0, 0), out[1])
    }

    @Test
    fun scratchBuffersAreReusedAndGrowCleanlyAcrossDimensionChanges() {
        val scratch = YuvScratch()
        val f4x2 = frame(
            4, 2,
            y = intArrayOf(235, 16, 81, 145, 200, 50, 81, 235),
            u = intArrayOf(128, 90),
            v = intArrayOf(128, 240),
        )
        val expected4x2 = IntArray(8)
        val actual4x2 = IntArray(8)
        yuvToArgb(f4x2, 0, 4, 2, expected4x2)
        yuvToArgb(f4x2, 0, 4, 2, actual4x2, scratch)
        assertArrayEquals(expected4x2, actual4x2)

        val yRef = scratch.y
        val uRef = scratch.u
        val vRef = scratch.v
        val sxRef = scratch.sx
        val syRef = scratch.sy

        // Same dimensions and smaller dimensions reuse existing scratch arrays without reallocating.
        for (rot in listOf(0, 90, 180, 270)) {
            val outW = if (rot == 90 || rot == 270) 2 else 4
            val outH = if (rot == 90 || rot == 270) 4 else 2
            val exp = IntArray(8)
            val act = IntArray(8)
            yuvToArgb(f4x2, rot, outW, outH, exp)
            yuvToArgb(f4x2, rot, outW, outH, act, scratch)
            assertArrayEquals("rotation=$rot", exp, act)
            assertSame(yRef, scratch.y)
            assertSame(uRef, scratch.u)
            assertSame(vRef, scratch.v)
            assertSame(sxRef, scratch.sx)
            assertSame(syRef, scratch.sy)
        }

        val f2x2 = frame(2, 2, y = intArrayOf(235, 16, 235, 16), u = intArrayOf(128), v = intArrayOf(128))
        val expSmall = IntArray(4)
        val actSmall = IntArray(4)
        yuvToArgb(f2x2, 90, 2, 2, expSmall)
        yuvToArgb(f2x2, 90, 2, 2, actSmall, scratch)
        assertArrayEquals(expSmall, actSmall)
        assertSame(yRef, scratch.y)
        assertSame(uRef, scratch.u)
        assertSame(vRef, scratch.v)

        // Larger dimensions grow scratch buffers cleanly and remain bit-identical.
        val f8x4 = frame(
            8, 4,
            y = IntArray(32) { 16 + (it * 7) % 220 },
            u = IntArray(8) { 90 + it * 10 },
            v = IntArray(8) { 240 - it * 12 },
            bt709 = true,
        )
        val expLarge = IntArray(32)
        val actLarge = IntArray(32)
        yuvToArgb(f8x4, 180, 8, 4, expLarge)
        yuvToArgb(f8x4, 180, 8, 4, actLarge, scratch)
        assertArrayEquals(expLarge, actLarge)
        assertTrue(scratch.y.size >= 32)
        assertTrue(scratch.u.size >= 8)
        assertTrue(scratch.v.size >= 8)
    }
}
