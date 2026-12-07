package dev.ander.alexet.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.net.DummyUri
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataBugfixRegressionTest {

    @get:Rule
    val temp = TemporaryFolder()

    private class FakeFilesContext(
        private val dir: File,
        private val prefs: SharedPreferences? = null,
    ) : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getFilesDir(): File = dir
        override fun getExternalFilesDir(type: String?): File? = null
        override fun getExternalFilesDirs(type: String?): Array<File> = emptyArray()
        override fun getPackageName(): String = "dev.ander.alexet"
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
            prefs ?: throw UnsupportedOperationException("prefs not configured")
    }

    private class ConfigurableMemoryPrefs : SharedPreferences {
        val data = HashMap<String, Any?>()
        @Volatile var failCommit = false
        @Volatile var commitCount = 0

        override fun getAll(): MutableMap<String, *> = synchronized(data) { HashMap(data) }
        override fun getString(key: String, defValue: String?): String? = synchronized(data) { data[key] as? String ?: defValue }
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            synchronized(data) { (data[key] as? Set<String>)?.toMutableSet() ?: defValues }
        override fun getInt(key: String, defValue: Int): Int = synchronized(data) { data[key] as? Int ?: defValue }
        override fun getLong(key: String, defValue: Long): Long = synchronized(data) { data[key] as? Long ?: defValue }
        override fun getFloat(key: String, defValue: Float): Float = synchronized(data) { data[key] as? Float ?: defValue }
        override fun getBoolean(key: String, defValue: Boolean): Boolean = synchronized(data) { data[key] as? Boolean ?: defValue }
        override fun contains(key: String): Boolean = synchronized(data) { data.containsKey(key) }
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = HashMap<String, Any?>()
            private val removed = HashSet<String>()
            private var clear = false
            override fun putString(key: String, value: String?) = apply { pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { pending[key] = values?.toSet() }
            override fun putInt(key: String, value: Int) = apply { pending[key] = value }
            override fun putLong(key: String, value: Long) = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
            override fun remove(key: String) = apply { removed += key }
            override fun clear() = apply { clear = true }
            override fun commit(): Boolean {
                commitCount++
                if (failCommit) return false
                apply()
                return true
            }
            override fun apply() {
                synchronized(data) {
                    if (clear) data.clear()
                    removed.forEach { data.remove(it) }
                    data.putAll(pending)
                }
            }
        }
    }

    private fun sampleMedia(
        id: Long,
        name: String = "f$id.jpg",
        path: String? = "/storage/emulated/0/DCIM/$name",
        size: Long = 128L,
        isOtherFile: Boolean = false,
    ) = GalleryMedia(
        id = id,
        uri = DummyUri("content://media/external/images/media/$id"),
        displayName = name,
        mimeType = if (isOtherFile) "text/plain" else "image/jpeg",
        dateTakenMs = 1_000L,
        dateModifiedMs = 1_000L,
        dateAddedMs = 1_000L,
        sizeBytes = size,
        width = 100,
        height = 100,
        durationMs = 0L,
        bucketId = 10L,
        bucketName = "Camera",
        relativePath = "DCIM/",
        absolutePath = path,
        isOtherFile = isOtherFile,
    )

    // --- #1 & #13: FolderDeleteQueue cancel persistence & isOtherFile JSON round-trip ---

    @Test
    fun folderDeleteQueueCancelPersistsToDiskAndPreservesIsOtherFile() {
        val dir = temp.newFolder("fdq")
        val ctx = FakeFilesContext(dir)
        val queueFile = File(dir, "folder_delete_queue.json")
        FolderDeleteQueue.resetForTest()
        try {
            val mediaA = sampleMedia(1L, "photo.jpg", isOtherFile = false)
            val otherB = sampleMedia(2L, "notes.pdf", isOtherFile = true)

            FolderDeleteQueue.seedForTest(ctx, albumId = 100L, name = "FolderA", items = listOf(mediaA), toTrash = false, running = true)
            FolderDeleteQueue.seedForTest(ctx, albumId = 200L, name = "FolderB", items = listOf(otherB), toTrash = true, running = false)
            FolderDeleteQueue.flushFileOpsForTest()

            assertTrue(queueFile.isFile)
            val beforeCancel = FolderDeleteQueue.decodeItemsForTest(queueFile.readText()) { DummyUri(it) }
            assertEquals(setOf(100L, 200L), beforeCancel.keys)
            assertFalse(beforeCancel.getValue(100L).single().isOtherFile)
            assertTrue(beforeCancel.getValue(200L).single().isOtherFile)

            // Cancel waiting FolderB: must immediately persist removal from folder_delete_queue.json.
            FolderDeleteQueue.cancel(200L)
            FolderDeleteQueue.flushFileOpsForTest()

            assertTrue(queueFile.isFile)
            val afterWaitingCancel = FolderDeleteQueue.decodeItemsForTest(queueFile.readText()) { DummyUri(it) }
            assertEquals(setOf(100L), afterWaitingCancel.keys)

            // Cancel running FolderA: must remove it from persisted queue (deleting file when empty).
            FolderDeleteQueue.cancel(100L)
            FolderDeleteQueue.flushFileOpsForTest()

            assertFalse("persisted queue file should be deleted once all folders are cancelled", queueFile.exists())
        } finally {
            FolderDeleteQueue.resetForTest()
        }
    }

    // --- #10: SettingsStore cold-start flush, legacy key cleanup, fileColumns, failed commit, ABA ---

    @Test
    fun settingsStoreColdStartFlushCleansLegacyKeysAndKeepsFileColumns() = runBlocking {
        val prefs = ConfigurableMemoryPrefs()
        prefs.data["detected_wallpaper_folded_w"] = 1080
        prefs.data["detected_wallpaper_folded_h"] = 2400
        prefs.data["detected_wallpaper_unfolded_w"] = 2208
        prefs.data["detected_wallpaper_unfolded_h"] = 1840

        val store = SettingsStore(FakeFilesContext(temp.newFolder("settings1"), prefs))
        store.setGridColumns(5)
        store.flush()

        assertFalse(prefs.contains("detected_wallpaper_folded_w"))
        assertFalse(prefs.contains("detected_wallpaper_folded_h"))
        assertFalse(prefs.contains("detected_wallpaper_unfolded_w"))
        assertFalse(prefs.contains("detected_wallpaper_unfolded_h"))

        val reloaded = SettingsStore(FakeFilesContext(temp.newFolder("settings1b"), prefs)).settings.value
        assertEquals(5, reloaded.gridColumns)
        assertEquals(3, reloaded.fileColumns)
    }

    @Test
    fun settingsStoreFailedCommitKeepsDirtyAndRetriesOnNextFlush() = runBlocking {
        val prefs = ConfigurableMemoryPrefs()
        val store = SettingsStore(FakeFilesContext(temp.newFolder("settings2"), prefs))

        prefs.failCommit = true
        store.setGridColumns(7)
        store.flush()
        assertEquals(3, SettingsStore(FakeFilesContext(temp.newFolder("settings2b"), prefs)).settings.value.gridColumns)

        // Commit now succeeds: a bare flush (without another update) must retry and persist 7.
        prefs.failCommit = false
        store.flush()
        assertEquals(7, SettingsStore(FakeFilesContext(temp.newFolder("settings2c"), prefs)).settings.value.gridColumns)
    }

    @Test
    fun settingsStoreAbaUpdatePersistsReturnToOriginalValue() = runBlocking {
        val prefs = ConfigurableMemoryPrefs()
        val store = SettingsStore(FakeFilesContext(temp.newFolder("settings3"), prefs))
        store.setGridColumns(6)
        store.flush()
        assertEquals(6, SettingsStore(FakeFilesContext(temp.newFolder("settings3b"), prefs)).settings.value.gridColumns)

        store.setGridColumns(3)
        store.flush()
        assertEquals(3, SettingsStore(FakeFilesContext(temp.newFolder("settings3c"), prefs)).settings.value.gridColumns)
    }

    // --- #11: SecureFolderManager.lockFolder wipes SecretKey under path aliases/casing ---

    @Test
    fun secureFolderManagerLockFolderWipesKeyUnderPathAliases() {
        val parent = temp.newFolder("vault_parent")
        val vault = File(parent, "SecretVault").apply { mkdirs() }
        File(parent, "sub").mkdirs()
        val nonCanonicalAlias = File(parent, "sub/../SecretVault")
        val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

        SecureFolderManager.lockAll()
        try {
            SecureFolderManager.unlockFolder(nonCanonicalAlias, key)
            assertNotNull(SecureFolderManager.getActiveKey(vault))
            assertNotNull(SecureFolderManager.getActiveKey(nonCanonicalAlias))
            assertNotNull(SecureFolderManager.getActiveKeyForFile(File(vault, "photo.jpg.enc")))
            assertTrue(SecureFolderManager.isFolderUnlocked(vault))

            // Lock via canonical path: must wipe BOTH canonical and alias keys.
            SecureFolderManager.lockFolder(vault)

            assertNull("canonical lookup must return null after lock", SecureFolderManager.getActiveKey(vault))
            assertNull("alias lookup must return null after lock", SecureFolderManager.getActiveKey(nonCanonicalAlias))
            assertNull("file lookup must return null after lock", SecureFolderManager.getActiveKeyForFile(File(vault, "photo.jpg.enc")))
            assertFalse(SecureFolderManager.isFolderUnlocked(vault))
            assertFalse(SecureFolderManager.isFolderUnlocked(nonCanonicalAlias))
        } finally {
            SecureFolderManager.lockAll()
        }
    }

    // --- #14: NomediaScanner.isKnownFileName does not skip dirs ending in short/word extensions ---

    @Test
    fun nomediaScannerDoesNotSkipDirsWithShortOrAmbiguousExtensions() {
        val dirs = listOf(
            "com.google.android.apps.maps.go",
            "project.rs",
            "module.c",
            "headers.h",
            "docs.md",
            "frontend.ts",
            "bundle.js",
            "scripts.py",
            "bin.sh",
            "notes.pages",
            "sheet.numbers",
            "vault.key",
            "debug.log",
            "backup.tar",
            "rootfs.img",
            ".jpg",
        )
        for (dir in dirs) {
            assertFalse("directory '$dir' must not be skipped pre-stat", NomediaScanner.isKnownFileName(dir))
        }

        val root = temp.newFolder("nomedia_ext_dirs")
        val goSecret = File(root, "Android/media/com.example.go/Secret").apply { mkdirs() }
        File(goSecret, ".nomedia").writeText("")
        File(goSecret, "a.jpg").writeBytes(byteArrayOf(1, 2, 3))

        val mdSecret = File(root, "docs.md/Hidden").apply { mkdirs() }
        File(mdSecret, ".nomedia").writeText("")
        File(mdSecret, "b.png").writeBytes(byteArrayOf(4, 5, 6))

        val scanner = NomediaScanner(FakeFilesContext(temp.newFolder("nomedia_ctx")), uriOf = { DummyUri() })
        val result = scanner.scanRoots(listOf(root), force = true)
        assertEquals(
            setOf("Android/media/com.example.go/Secret/", "docs.md/Hidden/"),
            result.hiddenRelativePaths.toSet(),
        )
        assertEquals(2, result.media.size)
    }

    // --- #12 & #20: TrashManager duplicate synthetic IDs & 0-byte file support ---

    @Test
    fun trashManagerPreservesDuplicateSyntheticIdsAcrossReloadAndIndependentDelete() = runBlocking {
        val filesDir = temp.newFolder("trash_app")
        val workDir = temp.newFolder("trash_work")
        val ctx = FakeFilesContext(filesDir)
        val manager = TrashManager(ctx)
        // Wait for init load to complete.
        manager.purgeExpired()

        val targetPath = File(workDir, "hidden.jpg")
        val syntheticId = NomediaScanner.syntheticId(targetPath.absolutePath)

        // First trash at path P.
        targetPath.writeBytes(byteArrayOf(1, 2, 3, 4))
        val firstMedia = sampleMedia(syntheticId, "hidden.jpg", path = targetPath.absolutePath, size = 4L)
        val firstTrashed = manager.moveToTrash(listOf(firstMedia))
        assertEquals(1, firstTrashed.size)
        assertEquals(syntheticId, firstTrashed.single().id)

        // Recreate file at exact same path P (same syntheticId) and trash again.
        Thread.sleep(5L)
        targetPath.writeBytes(byteArrayOf(9, 8, 7, 6, 5))
        val secondMedia = sampleMedia(syntheticId, "hidden.jpg", path = targetPath.absolutePath, size = 5L)
        val secondTrashed = manager.moveToTrash(listOf(secondMedia))
        assertEquals(1, secondTrashed.size)
        assertEquals(syntheticId, secondTrashed.single().id)

        // Reload with a fresh TrashManager instance (simulating restart).
        val reloaded = TrashManager(ctx)
        reloaded.purgeExpired()
        // Allow StateFlow combine to emit latest _indexedItems.
        val allItems = waitForTrashCount(reloaded, 2)
        assertEquals(2, allItems.size)
        assertEquals(2, allItems.map { it.id }.toSet().size)
        assertEquals(2, allItems.map { it.trashFilePath }.toSet().size)
        assertTrue(allItems.all { File(it.trashFilePath).isFile })

        // Permanently delete only the first entry: the second must remain intact on disk and in index.
        val toDelete = allItems.first()
        val survivor = allItems.last()
        assertEquals(1, reloaded.deletePermanently(listOf(toDelete)))
        assertFalse(File(toDelete.trashFilePath).exists())
        assertTrue(File(survivor.trashFilePath).isFile)

        val remaining = waitForTrashCount(reloaded, 1)
        assertEquals(1, remaining.size)
        assertEquals(survivor.trashFilePath, remaining.single().trashFilePath)

        // Restore the survivor into a target dir.
        val restoreDir = temp.newFolder("trash_restore")
        val restored = reloaded.restore(listOf(survivor), targetDir = restoreDir)
        assertEquals(1, restored.size)
        assertTrue(restored.single().isFile)
        assertEquals(0, waitForTrashCount(reloaded, 0).size)
    }

    @Test
    fun trashManagerSupportsZeroByteFiles() = runBlocking {
        val filesDir = temp.newFolder("trash_zero_app")
        val workDir = temp.newFolder("trash_zero_work")
        val ctx = FakeFilesContext(filesDir)
        val manager = TrashManager(ctx)
        manager.purgeExpired()

        val emptyFile = File(workDir, "empty.txt").apply { writeBytes(ByteArray(0)) }
        val media = sampleMedia(-42L, "empty.txt", path = emptyFile.absolutePath, size = 0L, isOtherFile = true)
        val trashed = manager.moveToTrash(listOf(media))
        assertEquals(1, trashed.size)
        assertTrue(File(trashed.single().trashFilePath).isFile)
        assertEquals(0L, File(trashed.single().trashFilePath).length())

        val restoreDir = temp.newFolder("trash_zero_restore")
        val restored = manager.restore(trashed, targetDir = restoreDir)
        assertEquals(1, restored.size)
        assertTrue(restored.single().isFile)
        assertEquals(0L, restored.single().length())
    }

    private fun waitForTrashCount(manager: TrashManager, expected: Int): List<TrashedItem> {
        val deadline = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadline) {
            val current = manager.items.value
            if (current.size == expected) return current
            Thread.sleep(20L)
        }
        return manager.items.value
    }

    // --- #18: StartupRecovery snapshot isolates active copies from leftover cleanup ---

    @Test
    fun startupRecoverySnapshotDoesNotDeleteActiveCopyNotedAfterLaunch() {
        val filesDir = temp.newFolder("recovery_files")
        val storageDir = temp.newFolder("recovery_storage")
        val ctx = FakeFilesContext(filesDir)

        val leftover = File(storageDir, ".tmp_old.part").apply { writeText("old") }
        StartupRecovery.notePartial(ctx, leftover)

        // Synchronous snapshot at startup moves pending_partials.txt -> pending_partials.recovering.
        StartupRecovery.snapshotPartialsForRecovery(ctx)

        // Active copy starts right after launch before async deleteLeftoverPartials runs.
        val active = File(storageDir, ".tmp_active.part").apply { writeText("active") }
        StartupRecovery.notePartial(ctx, active)

        // Async cleanup runs now.
        StartupRecovery.deleteLeftoverPartials(ctx)

        assertFalse("pre-launch leftover partial must be deleted", leftover.exists())
        assertTrue("active copy started after launch must NOT be deleted", active.exists())
        val activeLog = File(filesDir, "pending_partials.txt")
        assertTrue(activeLog.isFile)
        assertTrue(activeLog.readText().contains(active.absolutePath))
    }

    // --- #16: DuplicateFinder.identicalGroups monotonic, non-reentrant onProgress ---

    @Test
    fun duplicateFinderIdenticalGroupsReportsMonotonicSerializedProgress() = runBlocking {
        val files = ArrayList<GalleryMedia>()
        val data = HashMap<Long, ByteArray>()
        var nextId = 1L
        for (group in 1..40) {
            val size = 512 + group * 17
            val payload = ByteArray(size) { ((it + group) % 251).toByte() }
            val a = sampleMedia(nextId++, "g${group}_a.jpg", path = "/s/g${group}_a.jpg", size = size.toLong())
            val b = sampleMedia(nextId++, "g${group}_b.jpg", path = "/s/g${group}_b.jpg", size = size.toLong())
            files += a
            files += b
            data[a.id] = payload
            data[b.id] = payload.copyOf()
        }

        val inCallback = AtomicBoolean(false)
        var reentrant = false
        var lastProgress = -1f
        var decreased = false
        var calls = 0

        val groups = DuplicateFinder.identicalGroups(files, { ByteArrayInputStream(data.getValue(it.id)) }) { p ->
            if (!inCallback.compareAndSet(false, true)) reentrant = true
            try {
                if (p < lastProgress) decreased = true
                lastProgress = p
                calls++
            } finally {
                inCallback.set(false)
            }
        }

        assertEquals(40, groups.size)
        assertFalse("onProgress must not be invoked concurrently", reentrant)
        assertFalse("onProgress must never decrease", decreased)
        assertTrue(calls > 0)
        assertEquals(1f, lastProgress, 0.0001f)
    }

    // --- #22: ExifUtils.stripExifExceptDate rejects unsupported formats without copying ---

    @Test
    fun exifUtilsRejectsUnsupportedFormatsImmediatelyWithoutLeavingTempFiles() {
        val dir = temp.newFolder("exif_unsupported")
        for (ext in listOf("heic", "heif", "dng", "cr2", "nef")) {
            val file = File(dir, "sample.$ext").apply {
                writeBytes(byteArrayOf(1, 2, 3, 4))
                setLastModified(1_700_000_000_000L)
            }
            val origMod = file.lastModified()
            assertFalse(".$ext must be rejected", ExifUtils.stripExifExceptDate(file))
            assertEquals(origMod, file.lastModified())
            assertEquals(4L, file.length())
        }
        val leftoverTemps = dir.listFiles { f -> f.name.contains(".alexet-exif.") }.orEmpty()
        assertTrue("no temp files should be created for unsupported formats", leftoverTemps.isEmpty())
    }
}
