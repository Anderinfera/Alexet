package dev.ander.alexet.ui.components

import android.net.DummyUri
import coil3.disk.DiskCache
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ThumbnailCacheRegressionTest {

    @After
    fun tearDown() {
        ThumbnailCache.resetMaxGenerationForTests()
        ThumbDiskCache.clearInvalidationsForTests()
    }

    @Test
    fun keysOfIncludesGenerationsBeyondTenOnceSeen() {
        assertFalse(ThumbnailCache.keysOf(5L, 1000L).contains("thumb-5-1000-g15"))
        ThumbnailCache.recordGeneration(15)
        val keys = ThumbnailCache.keysOf(5L, 1000L)
        assertTrue(keys.contains("thumb-5-1000-g15"))
        assertTrue(keys.contains("full-5-1000-g15"))
    }

    @Test
    fun diskCacheKeyPrefixHandlesPositiveAndNegativeIdsAndInvalidationEpochs() {
        assertEquals("thumb-42-", ThumbDiskCache.keyPrefix("thumb-42-170000-g0-s384"))
        assertEquals("thumb--42-", ThumbDiskCache.keyPrefix("thumb--42-170000-g0"))
        assertEquals("full--42-", ThumbDiskCache.keyPrefix("full--42-170000-g1"))

        val beforeForget = ThumbDiskCache.currentEpoch()
        ThumbDiskCache.invalidateAndRemove(null, listOf("thumb-42-", "thumb--42-"), emptyList())
        val afterForget = ThumbDiskCache.currentEpoch()

        assertTrue(ThumbDiskCache.isInvalidated("thumb-42-170000-g0", beforeForget))
        assertTrue(ThumbDiskCache.isInvalidated("thumb--42-170000-g0", beforeForget))
        assertFalse(ThumbDiskCache.isInvalidated("thumb-420-170000-g0", beforeForget))
        assertFalse(ThumbDiskCache.isInvalidated("thumb-42-170000-g0", afterForget))
    }

    @Test
    fun encryptedFileDetectionIsCaseInsensitiveAcrossPathAndUri() {
        assertTrue(isEncryptedThumbPath("/vault/photo.ENC", "/DCIM/a.jpg"))
        assertTrue(isEncryptedThumbPath("/vault/photo.enc", "/DCIM/a.jpg"))
        assertTrue(isEncryptedThumbPath(null, "/vault/secret.ENC"))
        assertFalse(isEncryptedThumbPath("/DCIM/a.jpg", "/DCIM/a.jpg"))

        val plainUri = DummyUri()
        assertTrue(MediaThumb(plainUri, 1L, false, path = "/vault/photo.ENC").isEncryptedFile())
        assertTrue(MediaThumb(plainUri, 1L, false, path = "/vault/photo.enc").isEncryptedFile())
        assertFalse(MediaThumb(plainUri, 1L, false, path = "/DCIM/a.jpg").isEncryptedFile())
    }

    @Test
    fun carryPreservesCrossRestartDiskHitsOnColdStartAndNarrowsProbesOnceSizesAreSeen() {
        val dir = Files.createTempDirectory("thumb-cache-carry-test").toFile()
        val disk = DiskCache.Builder()
            .directory(dir.toOkioPath())
            .maxSizeBytes(1024L * 1024L)
            .build()
        try {
            fun putDisk(key: String, meta: String, body: String) {
                val editor = disk.openEditor(key)!!
                File(editor.metadata.toString()).writeText(meta)
                File(editor.data.toString()).writeText(body)
                editor.commit()
            }

            fun readDisk(key: String): Pair<String, String>? {
                val snap = disk.openSnapshot(key) ?: return null
                return snap.use {
                    File(it.metadata.toString()).readText() to File(it.data.toString()).readText()
                }
            }

            // Simulate entries persisted on disk in a previous app session.
            putDisk("thumb-10-1000-g0-s384", "lossless", "thumb-data-384")
            putDisk("full-10-1000-g0", "lossless", "full-data")

            // Cold start: in-memory tracking is empty (only baseline g0).
            ThumbnailCache.resetMaxGenerationForTests()
            val coldKeys = ThumbnailCache.carryKeysOf(10L, 1000L)
            // Cold start probes g0 across all size suffixes + full (9 keys instead of 99).
            assertEquals(9, coldKeys.size)
            assertTrue(coldKeys.contains("thumb-10-1000-g0-s384"))
            assertTrue(coldKeys.contains("full-10-1000-g0"))

            ThumbnailCache.carryWithCaches(
                memory = null,
                disk = disk,
                moves = listOf(ThumbnailCache.Move(10L, 1000L, 10L, 2000L)),
            )
            assertNull(readDisk("thumb-10-1000-g0-s384"))
            assertNull(readDisk("full-10-1000-g0"))
            assertEquals("lossless" to "thumb-data-384", readDisk("thumb-10-2000-g0-s384"))
            assertEquals("lossless" to "full-data", readDisk("full-10-2000-g0"))

            // Once an active size suffix is observed in this session, carry probes only that size + full (2 keys).
            ThumbnailCache.recordKey("thumb-99-500-g0-s384")
            val warmKeys = ThumbnailCache.carryKeysOf(10L, 2000L)
            assertEquals(listOf("thumb-10-2000-g0-s384", "full-10-2000-g0"), warmKeys)

            ThumbnailCache.carryWithCaches(
                memory = null,
                disk = disk,
                moves = listOf(ThumbnailCache.Move(10L, 2000L, 10L, 3000L)),
            )
            assertNull(readDisk("thumb-10-2000-g0-s384"))
            assertNull(readDisk("full-10-2000-g0"))
            assertEquals("lossless" to "thumb-data-384", readDisk("thumb-10-3000-g0-s384"))
            assertEquals("lossless" to "full-data", readDisk("full-10-3000-g0"))

            // Negative synthetic IDs and higher generations parse cleanly; unrelated keys are ignored.
            ThumbnailCache.recordKey("other-/tmp/doc.pdf-100-200")
            ThumbnailCache.recordKey("thumb--42-170000-g12-s512")
            val highGenKeys = ThumbnailCache.carryKeysOf(-42L, 170000L)
            assertTrue(highGenKeys.contains("thumb--42-170000-g12-s512"))
            assertTrue(highGenKeys.contains("full--42-170000-g12"))
            assertTrue(ThumbnailCache.keysOf(-42L, 170000L).contains("thumb--42-170000-g12-s512"))
        } finally {
            disk.shutdown()
            dir.deleteRecursively()
        }
    }
}
