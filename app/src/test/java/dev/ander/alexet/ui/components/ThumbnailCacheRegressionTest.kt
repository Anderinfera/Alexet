package dev.ander.alexet.ui.components

import android.net.DummyUri
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
