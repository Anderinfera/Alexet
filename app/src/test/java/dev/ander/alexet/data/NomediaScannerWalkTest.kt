package dev.ander.alexet.data

import android.content.Context
import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NomediaScannerWalkTest {

    @get:Rule
    val temp = TemporaryFolder()

    private class FakeContext : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
    }

    @Test
    fun isKnownFileNameSkipsFilesButNeverPlainDirectories() {
        // Directory names must never be skipped before stat().
        for (dir in listOf("Gallery", "DCIM", "Download", "Anime", "Anime621", "AnimeV3", "Anianiani", "Secret", ".inflight", "com.whatsapp")) {
            assertFalse("directory '$dir' must not be skipped", NomediaScanner.isKnownFileName(dir))
        }
        // Known media, RAW, encrypted, temp, and document/archive files can be skipped safely.
        for (file in listOf("a.jpg", "b.JPEG", "c.png", "d.webp", "e.gif", "f.mp4", "g.dng", "h.cr3", "i.jpg.enc", "j.tmp_enc", "k.tmp_dec", "l.pdf", "m.zip", "n.json", "o.mp3")) {
            assertTrue("file '$file' should be skipped as known file", NomediaScanner.isKnownFileName(file))
        }
    }

    @Test
    fun scanRootsFindsNestedNomediaFoldersAndAllSupportedMedia() {
        val root = temp.newFolder("storage")
        val gallery = File(root, "Gallery").apply { mkdirs() }

        // Regular folder with photos and documents (not hidden).
        val regular = File(gallery, "Camera").apply { mkdirs() }
        File(regular, "normal.jpg").writeBytes(byteArrayOf(1, 2, 3))
        File(regular, "notes.pdf").writeBytes(byteArrayOf(4, 5))

        // Four .nomedia folders nested under Gallery/.
        val anime = File(gallery, "Anime").apply { mkdirs() }
        File(anime, ".nomedia").writeText("Gallery/Anime")
        File(anime, "a1.jpg").writeBytes(byteArrayOf(1))
        File(anime, "a2.png").writeBytes(byteArrayOf(2))

        val anime621 = File(gallery, "Anime621").apply { mkdirs() }
        File(anime621, ".nomedia").writeText("Gallery/Anime621")
        File(anime621, "b1.webp").writeBytes(byteArrayOf(3))

        val animeV3 = File(gallery, "AnimeV3").apply { mkdirs() }
        File(animeV3, ".nomedia").writeText("Gallery/AnimeV3")
        File(animeV3, "c1.jpeg").writeBytes(byteArrayOf(4))
        File(animeV3, "c2.png").writeBytes(byteArrayOf(5))
        File(animeV3, "c3.jpg").writeBytes(byteArrayOf(6))
        File(animeV3, "c4.webp").writeBytes(byteArrayOf(7))
        File(animeV3, "c5.mp4").writeBytes(byteArrayOf(8))
        File(animeV3, "c6.gif").writeBytes(byteArrayOf(9))

        val anianiani = File(gallery, "Anianiani").apply { mkdirs() }
        File(anianiani, ".nomedia").writeText("Gallery/Anianiani")
        File(anianiani, "d1.jpeg").writeBytes(byteArrayOf(10))

        // Private AES-GCM folder has both .nomedia and .alexet_secure.json: must NOT be treated as a plain hidden folder.
        val secret = File(gallery, "Secret").apply { mkdirs() }
        File(secret, ".nomedia").writeText("Gallery/Secret")
        File(secret, SecureFolderManager.SECURE_CONFIG_FILE).writeText("{}")
        File(secret, "x.jpg.enc").writeBytes(byteArrayOf(11))

        val scanner = NomediaScanner(FakeContext(), uriOf = { android.net.DummyUri() })
        val result = scanner.scanRoots(listOf(root), force = true)

        assertEquals(
            setOf("Gallery/Anime/", "Gallery/Anime621/", "Gallery/AnimeV3/", "Gallery/Anianiani/"),
            result.hiddenRelativePaths.toSet(),
        )
        assertEquals(10, result.media.size)
        assertEquals(6, result.media.count { it.relativePath == "Gallery/AnimeV3/" })
        assertTrue(result.media.all { it.isHidden })
    }

    @Test
    fun clearCachesAllowsFreshRescanAfterDirectoryContentsChange() {
        val root = temp.newFolder("storage2")
        val gallery = File(root, "Gallery").apply { mkdirs() }
        val hidden = File(gallery, "HiddenBox").apply { mkdirs() }
        File(hidden, ".nomedia").writeText("")
        File(hidden, "p1.jpg").writeBytes(byteArrayOf(1))

        val scanner = NomediaScanner(FakeContext(), uriOf = { android.net.DummyUri() })
        val first = scanner.scanRoots(listOf(root), force = false)
        assertEquals(1, first.media.size)

        File(hidden, "p2.png").writeBytes(byteArrayOf(2))
        scanner.clearCaches()
        val second = scanner.scanRoots(listOf(root), force = false)
        assertEquals(2, second.media.size)
    }
}
