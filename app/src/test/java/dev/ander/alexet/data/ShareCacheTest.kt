package dev.ander.alexet.data

import android.content.Context
import android.content.ContextWrapper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShareCacheTest {

    @get:Rule
    val temp = TemporaryFolder()

    private class FakeCacheContext(private val dir: File) : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getCacheDir(): File = dir
    }

    @Test
    fun purgePrivate_zeroOlderThan_deletesAllPrivateAndPreservesPublic() {
        val cacheDir = temp.newFolder("cache")
        val ctx = FakeCacheContext(cacheDir)
        val shareDir = File(cacheDir, ShareCache.DIR_NAME).apply { mkdirs() }

        val now = 1_700_000_000_000L
        val privateFresh = File(shareDir, "p_fresh").apply { mkdirs() }
        val privateFreshFile = File(privateFresh, "secret.jpg").apply {
            writeText("plain")
            setLastModified(now - 5_000L)
        }
        privateFresh.setLastModified(now - 5_000L)

        val privateOld = File(shareDir, "p_old").apply { mkdirs() }
        val privateOldFile = File(privateOld, "old_secret.jpg").apply {
            writeText("old")
            setLastModified(now - 10 * 60_000L)
        }
        privateOld.setLastModified(now - 10 * 60_000L)

        val publicDir = File(shareDir, "s_public").apply { mkdirs() }
        val publicFile = File(publicDir, "normal.jpg").apply {
            writeText("public")
            setLastModified(now - 10 * 60_000L)
        }
        publicDir.setLastModified(now - 10 * 60_000L)

        val deleted = ShareCache.purgePrivate(ctx, olderThanMs = 0L, nowMs = now)

        assertEquals(2, deleted)
        assertFalse(privateFresh.exists())
        assertFalse(privateFreshFile.exists())
        assertFalse(privateOld.exists())
        assertFalse(privateOldFile.exists())
        assertTrue(publicDir.exists())
        assertTrue(publicFile.exists())
    }

    @Test
    fun purgePrivate_respectsOlderThanMsGraceWindow() {
        val cacheDir = temp.newFolder("cache_grace")
        val ctx = FakeCacheContext(cacheDir)
        val shareDir = File(cacheDir, ShareCache.DIR_NAME).apply { mkdirs() }

        val now = 1_700_000_000_000L
        val graceMs = ShareCache.PRIVATE_LOCK_GRACE_MS // 2 minutes

        val recentDir = File(shareDir, "p_recent").apply { mkdirs() }
        val recentFile = File(recentDir, "active.jpg").apply {
            writeText("active share")
            setLastModified(now - 30_000L)
        }
        recentDir.setLastModified(now - 30_000L)

        val staleDir = File(shareDir, "p_stale").apply { mkdirs() }
        val staleFile = File(staleDir, "stale.jpg").apply {
            writeText("stale share")
            setLastModified(now - graceMs - 5_000L)
        }
        staleDir.setLastModified(now - graceMs - 5_000L)

        val publicOldDir = File(shareDir, "s_old_public").apply { mkdirs() }
        val publicOldFile = File(publicOldDir, "keep.jpg").apply {
            writeText("keep me")
            setLastModified(now - graceMs - 60_000L)
        }
        publicOldDir.setLastModified(now - graceMs - 60_000L)

        val deleted = ShareCache.purgePrivate(ctx, olderThanMs = graceMs, nowMs = now)

        assertEquals(1, deleted)
        assertTrue("Active private share within grace window must remain", recentFile.exists())
        assertFalse("Stale private share must be deleted", staleDir.exists())
        assertFalse(staleFile.exists())
        assertTrue("Non-private share must never be touched by purgePrivate", publicOldFile.exists())
    }

    @Test
    fun cleanOld_sweepsExpiredPrivateAndPublicEntries() {
        val shareDir = temp.newFolder("share_clean")
        val now = 1_700_000_000_000L

        val expiredPrivate = File(shareDir, "p_exp").apply { mkdirs() }
        File(expiredPrivate, "a.jpg").apply {
            writeText("a")
            setLastModified(now - ShareCache.PRIVATE_MAX_AGE_MS - 1_000L)
        }
        expiredPrivate.setLastModified(now - ShareCache.PRIVATE_MAX_AGE_MS - 1_000L)

        val freshPublic = File(shareDir, "s_fresh").apply { mkdirs() }
        File(freshPublic, "b.jpg").apply {
            writeText("b")
            setLastModified(now - 30 * 60_000L)
        }
        freshPublic.setLastModified(now - 30 * 60_000L)

        val expiredPublic = File(shareDir, "s_exp").apply { mkdirs() }
        File(expiredPublic, "c.jpg").apply {
            writeText("c")
            setLastModified(now - ShareCache.PUBLIC_MAX_AGE_MS - 1_000L)
        }
        expiredPublic.setLastModified(now - ShareCache.PUBLIC_MAX_AGE_MS - 1_000L)

        ShareCache.cleanOldInDir(shareDir, nowMs = now)

        assertFalse(expiredPrivate.exists())
        assertTrue(freshPublic.exists())
        assertFalse(expiredPublic.exists())
    }

    @Test
    fun effectiveShareMeta_updatesMimeAndNameWhenReencodedToJpeg() {
        val (mime, name) = ShareCache.effectiveShareMeta(
            originalMime = "image/heic",
            originalName = "IMG_0042.heic",
            isVideo = false,
            isOtherFile = false,
            reencodedFileName = "IMG_0042.jpg",
        )
        assertEquals("image/jpeg", mime)
        assertEquals("IMG_0042.jpg", name)
    }

    @Test
    fun effectiveShareMeta_preservesOriginalWhenNotReencoded() {
        val (mime, name) = ShareCache.effectiveShareMeta(
            originalMime = "image/png",
            originalName = "diagram.png",
            isVideo = false,
            isOtherFile = false,
            reencodedFileName = null,
        )
        assertEquals("image/png", mime)
        assertEquals("diagram.png", name)

        val (fallbackVideoMime, fallbackName) = ShareCache.effectiveShareMeta(
            originalMime = "",
            originalName = "",
            isVideo = true,
            isOtherFile = false,
        )
        assertEquals("video/*", fallbackVideoMime)
        assertEquals("share_item", fallbackName)
    }

    @Test
    fun commonMimeType_picksNarrowestMatchingType() {
        assertEquals("image/jpeg", ShareCache.commonMimeType(listOf("image/jpeg", "image/jpeg")))
        assertEquals("image/*", ShareCache.commonMimeType(listOf("image/jpeg", "image/png")))
        assertEquals("*/*", ShareCache.commonMimeType(listOf("image/jpeg", "video/mp4")))
        assertEquals("*/*", ShareCache.commonMimeType(emptyList()))
    }
}
