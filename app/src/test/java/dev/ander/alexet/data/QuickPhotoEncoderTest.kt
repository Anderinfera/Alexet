package dev.ander.alexet.data

import android.graphics.Bitmap
import android.net.DummyUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class QuickPhotoEncoderTest {

    private class FakeBitmap(
        override val width: Int = 100,
        override val height: Int = 100,
        private val onCompress: (FakeBitmap, Int, OutputStream) -> Boolean = { _, quality, out ->
            out.write(ByteArray(quality))
            true
        },
    ) : QuickPhotoEncoder.EncodableBitmap {
        val recycled = AtomicBoolean(false)
        override val isRecycled: Boolean get() = recycled.get()
        override fun recycle() {
            recycled.set(true)
        }
        override fun compress(format: Bitmap.CompressFormat, quality: Int, out: OutputStream): Boolean =
            onCompress(this, quality, out)
    }

    private fun testSource(): QuickEditSource {
        val media = GalleryMedia(
            id = 42L,
            uri = DummyUri(),
            displayName = "photo.jpg",
            mimeType = "image/jpeg",
            dateTakenMs = 1_000L,
            dateModifiedMs = 2_000L,
            dateAddedMs = 1_000L,
            sizeBytes = 50_000L,
            width = 1000,
            height = 800,
            durationMs = 0L,
            bucketId = 1L,
            bucketName = "Camera",
            relativePath = "DCIM/Camera/",
        )
        return QuickEditSource(media, 1000, 800, 0L)
    }

    @Test
    fun clearDuringConcurrentCompressDefersRecycleAndDoesNotPolluteCache() = runBlocking {
        val source = testSource()
        val compressEntered = CountDownLatch(1)
        val allowCompressFinish = CountDownLatch(1)
        val sawRecycledDuringCompress = AtomicBoolean(false)
        val compressCalls = AtomicInteger(0)

        val renderedBmp = FakeBitmap { bmp, quality, out ->
            val call = compressCalls.incrementAndGet()
            if (call == 1) {
                compressEntered.countDown()
                assertTrue(allowCompressFinish.await(5, TimeUnit.SECONDS))
            }
            if (bmp.isRecycled) sawRecycledDuringCompress.set(true)
            out.write(ByteArray(quality))
            true
        }

        val encoder = QuickPhotoEncoder(
            renderPicture = { _, _, _, _ -> renderedBmp },
            scalePicture = { base, _, _ -> base },
        )

        val settings = QuickEditSettings(quality = 80, scale = 1f)
        val probe = async(Dispatchers.Default) { encoder.bytesInternal(null, source, null, settings, retainBytes = true) }
        assertTrue(compressEntered.await(5, TimeUnit.SECONDS))

        // Closing Quick Edit while probe is compressing must NOT recycle the bitmap yet.
        encoder.clear()
        assertFalse("Bitmap recycled while compress still in progress", renderedBmp.recycled.get())

        allowCompressFinish.countDown()
        assertEquals(80L, probe.await())
        assertFalse("Compress saw a recycled bitmap", sawRecycledDuringCompress.get())
        assertTrue("Retired bitmap was not recycled after compress completed", renderedBmp.recycled.get())
        // Stale probe after clear() must NOT pollute cachedBytes or sizes cache.
        assertNull(encoder.cachedBytes(source, settings))
    }

    @Test
    fun scaleSwapDuringConcurrentCompressDefersScaledRecycle() = runBlocking {
        val source = testSource()
        val enteredA = CountDownLatch(1)
        val releaseA = CountDownLatch(1)
        val sawRecycled = AtomicBoolean(false)

        val baseBmp = FakeBitmap(1000, 800)
        val scaledA = FakeBitmap(500, 400) { bmp, quality, out ->
            enteredA.countDown()
            assertTrue(releaseA.await(5, TimeUnit.SECONDS))
            if (bmp.isRecycled) sawRecycled.set(true)
            out.write(ByteArray(quality))
            true
        }
        val scaledB = FakeBitmap(250, 200) { bmp, quality, out ->
            if (bmp.isRecycled) sawRecycled.set(true)
            out.write(ByteArray(quality))
            true
        }

        val encoder = QuickPhotoEncoder(
            renderPicture = { _, _, _, _ -> baseBmp },
            scalePicture = { _, w, _ -> if (w >= 400) scaledA else scaledB },
        )

        val probeA = async(Dispatchers.Default) { encoder.bytesInternal(null, source, null, QuickEditSettings(scale = 0.5f, quality = 70)) }
        assertTrue(enteredA.await(5, TimeUnit.SECONDS))

        // Different scale retires scaledA while probeA is compressing it.
        val bytesB = encoder.bytesInternal(null, source, null, QuickEditSettings(scale = 0.25f, quality = 55))
        assertEquals(55L, bytesB)
        assertFalse("scaledA recycled while probeA still compressing", scaledA.recycled.get())
        assertFalse(scaledB.recycled.get())

        releaseA.countDown()
        assertEquals(70L, probeA.await())
        assertFalse(sawRecycled.get())
        assertTrue("scaledA should be recycled once probeA finishes", scaledA.recycled.get())

        encoder.clear()
        assertTrue(scaledB.recycled.get())
    }

    @Test
    fun cachedBytesMatchesExactEncodedKeyAndBytesAtomically() = runBlocking {
        val source = testSource()
        val bmp = FakeBitmap { _, quality, out ->
            out.write(byteArrayOf(quality.toByte(), 1, 2, 3))
            true
        }
        val encoder = QuickPhotoEncoder(
            renderPicture = { _, _, _, _ -> bmp },
            scalePicture = { base, _, _ -> base },
        )
        val s80 = QuickEditSettings(quality = 80, scale = 1f)
        val s60 = QuickEditSettings(quality = 60, scale = 1f)
        assertEquals(4L, encoder.bytesInternal(null, source, null, s80, retainBytes = true))
        val cached = encoder.cachedBytes(source, s80)
        assertNotNull(cached)
        assertArrayEquals(byteArrayOf(80, 1, 2, 3), cached)
        assertNull(encoder.cachedBytes(source, s60))
    }

    @Test
    fun sizeProbeUsesCountingStreamWithoutBufferingAndAllowsLaterRetain() = runBlocking {
        val source = testSource()
        val compressCalls = AtomicInteger(0)
        var sawByteArrayOutputStream = false
        val chunk = ByteArray(1024) { 7 }
        val bmp = FakeBitmap { _, quality, out ->
            compressCalls.incrementAndGet()
            if (out is java.io.ByteArrayOutputStream) sawByteArrayOutputStream = true
            repeat(quality) { out.write(chunk) }
            out.write(42)
            true
        }
        val encoder = QuickPhotoEncoder(
            renderPicture = { _, _, _, _ -> bmp },
            scalePicture = { base, _, _ -> base },
        )
        val s80 = QuickEditSettings(quality = 80, scale = 1f)
        // Default probe uses CountingStream (zero ByteArrayOutputStream allocation).
        assertEquals(80L * 1024L + 1L, encoder.bytesInternal(null, source, null, s80))
        assertFalse("Default size probe should not allocate ByteArrayOutputStream", sawByteArrayOutputStream)
        assertNull(encoder.cachedBytes(source, s80))
        assertEquals(1, compressCalls.get())

        // Repeat probe hits cached size without re-compressing.
        assertEquals(80L * 1024L + 1L, encoder.bytesInternal(null, source, null, s80))
        assertEquals(1, compressCalls.get())

        // Explicit retainBytes = true still encodes and atomically publishes cachedBytes.
        assertEquals(80L * 1024L + 1L, encoder.bytesInternal(null, source, null, s80, retainBytes = true))
        assertTrue(sawByteArrayOutputStream)
        val retained = encoder.cachedBytes(source, s80)
        assertNotNull(retained)
        assertEquals(80 * 1024 + 1, retained!!.size)
        assertEquals(42.toByte(), retained.last())
    }
}
