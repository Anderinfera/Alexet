package dev.ander.alexet.ui.gallery

import dev.ander.alexet.data.ArchiveReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for [ArchiveBrowserDialog]'s [rowsIn] directory projection:
 * - Duplicate normalized file entries deduplicate to the first entry (preventing LazyColumn key crashes).
 * - Consecutive / leading / trailing slashes never create phantom empty-named folders and stay navigable.
 */
class ArchiveBrowserRowsTest {

    private fun fileEntry(path: String, size: Long = 100L) = ArchiveReader.Entry(
        path = path,
        isDirectory = false,
        size = size,
        modifiedMs = 0L,
        encrypted = false,
    )

    private fun dirEntry(path: String) = ArchiveReader.Entry(
        path = path,
        isDirectory = true,
        size = 0L,
        modifiedMs = 0L,
        encrypted = false,
    )

    @Test
    fun duplicateFileEntriesAtRootDeduplicateKeepingFirst() {
        val first = fileEntry("photo.jpg", size = 111L)
        val second = fileEntry("photo.jpg", size = 222L)
        val other = fileEntry("notes.txt", size = 50L)

        val rows = rowsIn(listOf(first, second, other), dir = "")
        assertEquals(2, rows.size)
        val photoRow = rows.first { it.name == "photo.jpg" }
        assertEquals(111L, photoRow.entry?.size)
        assertEquals("photo.jpg", photoRow.path)
    }

    @Test
    fun duplicateFileEntriesInSubfolderDeduplicateRowsAndFolderCount() {
        val entries = listOf(
            fileEntry("dir/a.jpg", size = 10L),
            fileEntry("dir/a.jpg", size = 20L),
            fileEntry("dir//a.jpg", size = 30L),
            fileEntry("dir/b.jpg", size = 40L),
        )

        val rootRows = rowsIn(entries, dir = "")
        assertEquals(1, rootRows.size)
        assertNull(rootRows[0].entry)
        assertEquals("dir", rootRows[0].name)
        assertEquals("dir", rootRows[0].path)
        assertEquals(2, rootRows[0].fileCount)

        val dirRows = rowsIn(entries, dir = "dir")
        assertEquals(2, dirRows.size)
        assertEquals(listOf("a.jpg", "b.jpg"), dirRows.map { it.name })
        assertEquals(10L, dirRows[0].entry?.size)
    }

    @Test
    fun consecutiveSlashesDoNotCreatePhantomBlankFoldersAndRemainNavigable() {
        val deepEntry = fileEntry("dir///sub//file.txt", size = 77L)
        val directDouble = fileEntry("dir//direct.txt", size = 55L)
        val leadingSlash = fileEntry("///root.jpg", size = 33L)
        val entries = listOf(deepEntry, directDouble, leadingSlash)

        val root = rowsIn(entries, dir = "")
        assertTrue("No row may have an empty name", root.none { it.name.isEmpty() })
        assertEquals(listOf("dir", "root.jpg"), root.map { it.name })
        assertEquals(2, root[0].fileCount)
        assertEquals("///root.jpg", root[1].path)

        val inDir = rowsIn(entries, dir = "dir")
        assertTrue("No row in dir may have an empty name", inDir.none { it.name.isEmpty() })
        assertEquals(listOf("sub", "direct.txt"), inDir.map { it.name })
        assertNull(inDir[0].entry)
        assertEquals("dir/sub", inDir[0].path)
        assertEquals(1, inDir[0].fileCount)
        assertNotNull(inDir[1].entry)
        assertEquals("dir//direct.txt", inDir[1].path)

        val inSub = rowsIn(entries, dir = "dir/sub")
        assertEquals(1, inSub.size)
        assertEquals("file.txt", inSub[0].name)
        assertEquals("dir///sub//file.txt", inSub[0].path)
        assertEquals(77L, inSub[0].entry?.size)
    }

    @Test
    fun directoryEntryWithExtraSlashesProducesCleanZeroCountFolder() {
        val rows = rowsIn(listOf(dirEntry("empty///")), dir = "")
        assertEquals(1, rows.size)
        assertNull(rows[0].entry)
        assertEquals("empty", rows[0].name)
        assertEquals("empty", rows[0].path)
        assertEquals(0, rows[0].fileCount)
    }
}
