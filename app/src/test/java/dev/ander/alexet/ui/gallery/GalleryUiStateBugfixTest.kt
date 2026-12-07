package dev.ander.alexet.ui.gallery

import android.net.DummyUri
import dev.ander.alexet.data.Album
import dev.ander.alexet.data.AlbumIds
import dev.ander.alexet.data.GalleryMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GalleryUiStateBugfixTest {

    @Before
    fun setUp() {
        UiStateMemo.clear()
        FolderSortCache.clear()
    }

    private fun photo(
        id: Long,
        bucketId: Long,
        bucketName: String = "Camera",
        relativePath: String = "DCIM/Camera/",
        absolutePath: String = "/storage/emulated/0/DCIM/Camera/img_$id.jpg",
    ) = GalleryMedia(
        id = id,
        uri = DummyUri("content://media/external/images/media/$id"),
        displayName = "img_$id.jpg",
        mimeType = "image/jpeg",
        dateTakenMs = 1_700_000_000_000L + id,
        dateModifiedMs = 1_700_000_000_000L + id,
        dateAddedMs = 1_700_000_000_000L + id,
        sizeBytes = 1024L,
        width = 1000,
        height = 1000,
        durationMs = 0L,
        bucketId = bucketId,
        bucketName = bucketName,
        relativePath = relativePath,
        absolutePath = absolutePath,
    )

    @Test
    fun twoPaneWithTrashAndCamera_nonTrashViewerDoesNotTriggerInTrashOrHijackPager() {
        val cameraId = 42L
        val cam1 = photo(id = 1L, bucketId = cameraId)
        val cam2 = photo(id = 2L, bucketId = cameraId)
        val trashItem = photo(
            id = 99L,
            bucketId = AlbumIds.TRASH,
            bucketName = ".alexet_trash",
            relativePath = "",
            absolutePath = "/storage/emulated/0/.alexet_trash/99_img.jpg",
        )
        val cameraAlbum = Album(
            id = cameraId,
            name = "Camera",
            cover = cam1,
            itemCount = 2,
            relativePath = "DCIM/Camera",
        )

        val state = GalleryUiState(
            media = listOf(cam1, cam2, trashItem),
            albums = listOf(cameraAlbum),
            allAlbums = listOf(cameraAlbum),
            openFolderIds = listOf(AlbumIds.TRASH, cameraId),
            viewerMediaId = cam1.id,
        )

        assertFalse("Normal photo must NOT be treated as trashed", state.isTrashedMedia(cam1))
        assertTrue("Trash photo must be treated as trashed", state.isTrashedMedia(trashItem))
        assertFalse(
            "Opening a normal Camera photo while Trash is open in another pane must NOT set inTrash=true",
            state.inTrash,
        )
        val viewerListIds = state.currentViewerList().map { it.id }.toSet()
        assertEquals(setOf(cam1.id, cam2.id), viewerListIds)
    }

    @Test
    fun twoPaneWithTrashAndCamera_trashViewerTriggersInTrash() {
        val cameraId = 42L
        val cam1 = photo(id = 1L, bucketId = cameraId)
        val trashItem = photo(
            id = 99L,
            bucketId = AlbumIds.TRASH,
            bucketName = ".alexet_trash",
            relativePath = "",
            absolutePath = "/storage/emulated/0/.alexet_trash/99_img.jpg",
        )

        val state = GalleryUiState(
            media = listOf(cam1, trashItem),
            openFolderIds = listOf(AlbumIds.TRASH, cameraId),
            viewerMediaId = trashItem.id,
        )

        assertTrue("Opening a trashed item in viewer must set inTrash=true", state.inTrash)
        assertEquals(listOf(trashItem.id), state.currentViewerList().map { it.id })
    }

    @Test
    fun twoPaneWithTrashAndCamera_selectionScopesInTrashToSelectedFiles() {
        val cameraId = 42L
        val cam1 = photo(id = 1L, bucketId = cameraId)
        val trashItem = photo(
            id = 99L,
            bucketId = AlbumIds.TRASH,
            bucketName = ".alexet_trash",
            relativePath = "",
            absolutePath = "/storage/emulated/0/.alexet_trash/99_img.jpg",
        )

        val cameraSelected = GalleryUiState(
            media = listOf(cam1, trashItem),
            openFolderIds = listOf(AlbumIds.TRASH, cameraId),
            selectedFileIds = setOf(cam1.id),
            selectedFileIdsOrdered = listOf(cam1.id),
        )
        assertFalse("Selecting Camera files with Trash open in another pane must NOT be inTrash", cameraSelected.inTrash)

        val trashSelected = GalleryUiState(
            media = listOf(cam1, trashItem),
            openFolderIds = listOf(AlbumIds.TRASH, cameraId),
            selectedFileIds = setOf(trashItem.id),
            selectedFileIdsOrdered = listOf(trashItem.id),
        )
        assertTrue("Selecting Trash files must be inTrash", trashSelected.inTrash)

        val mixedSelected = GalleryUiState(
            media = listOf(cam1, trashItem),
            openFolderIds = listOf(AlbumIds.TRASH, cameraId),
            selectedFileIds = setOf(cam1.id, trashItem.id),
            selectedFileIdsOrdered = listOf(cam1.id, trashItem.id),
        )
        assertFalse("Mixed Trash + Camera selection must NOT treat all files as trashed", mixedSelected.inTrash)
    }

    @Test
    fun twoPaneOpenFolders_soleTrashIsInTrash_mixedOpenFoldersIsNot() {
        val cameraId = 42L
        val soleTrash = GalleryUiState(openFolderIds = listOf(AlbumIds.TRASH))
        assertTrue("Sole open Trash pane should report inTrash=true", soleTrash.inTrash)

        val mixed = GalleryUiState(openFolderIds = listOf(AlbumIds.TRASH, cameraId))
        assertFalse("Trash open alongside another folder must NOT report inTrash=true", mixed.inTrash)
    }

    @Test
    fun phoneFolder_returnsNullWhenDeletedOrMissingFromAlbums() {
        val existingAlbum = Album(id = 10L, name = "Camera", cover = null, itemCount = 3, relativePath = "DCIM/Camera")
        val stateDeleted = GalleryUiState(
            albums = listOf(existingAlbum),
            allAlbums = listOf(existingAlbum),
            phoneFolderId = 999L,
        )
        assertNull("Deleted folder must return null phoneFolder so exit guard triggers", stateDeleted.phoneFolder)

        val stateExisting = stateDeleted.copy(phoneFolderId = 10L)
        assertNotNull(stateExisting.phoneFolder)
        assertEquals("Camera", stateExisting.phoneFolder?.name)

        val stateTrash = stateDeleted.copy(phoneFolderId = AlbumIds.TRASH)
        assertEquals(AlbumIds.TRASH, stateTrash.phoneFolder?.id)

        val stateFavs = stateDeleted.copy(phoneFolderId = AlbumIds.FAVORITES)
        assertEquals(AlbumIds.FAVORITES, stateFavs.phoneFolder?.id)
    }

    @Test
    fun targetPanelSplitRatio_tabletopPreservesCustomRatio() {
        // Horizontal tabletop bend at 90° must preserve user's custom 40% vertical split instead of forcing 50/50.
        val tabletop = targetPanelSplitRatio(
            panelSplitPercent = 40,
            isBookMode = false,
            autoFoldSplitEnabled = true,
            hingeAngle = 90f,
            foldSplitAngleThreshold = 20f,
            isTabletop = true,
        )
        assertEquals(0.4f, tabletop, 0.0001f)

        // Vertical book bend at 90° (isTabletop = false) still triggers 50/50.
        val bookBend = targetPanelSplitRatio(
            panelSplitPercent = 40,
            isBookMode = false,
            autoFoldSplitEnabled = true,
            hingeAngle = 90f,
            foldSplitAngleThreshold = 20f,
            isTabletop = false,
        )
        assertEquals(0.5f, bookBend, 0.0001f)
    }
}
