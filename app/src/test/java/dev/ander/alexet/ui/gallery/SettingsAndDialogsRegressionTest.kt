package dev.ander.alexet.ui.gallery

import dev.ander.alexet.data.Album
import dev.ander.alexet.data.SelectionAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused regression tests for Settings & Dialogs bug fixes:
 * - NewPipe unset/secure album resolution
 * - Extra action-menu card non-empty invariant
 * - Wide-mode SettingsSubPageSlot close/detach lifecycle
 * - RenameDialog dotfile extension stripping, stale mode coercion, and confirm gating
 * - QuickEdit target MB parsing and original-size capping off-by-one
 * - PlayerSettingsPreviews auto-hide seconds clamping (no NaN / non-positive cycleMs)
 */
class SettingsAndDialogsRegressionTest {

    private fun album(id: Long, name: String, relativePath: String, isSecure: Boolean = false) = Album(
        id = id,
        name = name,
        cover = null,
        itemCount = 5,
        relativePath = relativePath,
        isSecure = isSecure,
    )

    @Test
    fun resolveNewpipeAlbumReturnsNullWhenUnsetDespiteSyntheticEmptyPathAlbums() {
        val favorites = album(1L, "Favorites", relativePath = "")
        val trash = album(2L, "Trash", relativePath = "")
        val downloads = album(3L, "NewPipe", relativePath = "Movies/NewPipe/")
        val secure = album(4L, "Vault", relativePath = "Movies/Vault/", isSecure = true)

        assertNull(resolveNewpipeAlbum("", listOf(favorites, trash, downloads), listOf(secure)))
        assertNull(resolveNewpipeAlbum("   ", listOf(favorites, trash), emptyList()))
        assertNull(resolveNewpipeAlbum("///", listOf(favorites, trash), emptyList()))
        assertNull(resolveNewpipeAlbum("Movies/Vault", listOf(favorites), listOf(secure)))

        val matched = resolveNewpipeAlbum("/movies/newpipe/", listOf(favorites, downloads), listOf(secure))
        assertNotNull(matched)
        assertEquals("NewPipe", matched?.name)
    }

    @Test
    fun anyExtraCardEmptiedDetectsEmptiedCard2AndCard3() {
        val card2 = listOf(SelectionAction.SHARE)
        val card3 = listOf(SelectionAction.RENAME, SelectionAction.DELETE)
        val oldBar = setOf(SelectionAction.COPY)

        // Moving SHARE onto the bar while editing Card 1 empties Card 2.
        assertTrue(anyExtraCardEmptied(listOf(card2, card3), oldBar, oldBar + SelectionAction.SHARE))
        // Moving RENAME onto the bar still leaves DELETE on Card 3 and SHARE on Card 2.
        assertFalse(anyExtraCardEmptied(listOf(card2, card3), oldBar, oldBar + SelectionAction.RENAME))
        // Editing Card 2 (skipIndex = 0) while moving Card 3's only action onto the bar is caught.
        val singleCard3 = listOf(SelectionAction.RENAME)
        assertTrue(
            anyExtraCardEmptied(
                extras = listOf(card2, singleCard3),
                oldBar = oldBar,
                newBar = oldBar + SelectionAction.RENAME,
                skipIndex = 0,
            ),
        )
        // Unchanged bar never triggers.
        assertFalse(anyExtraCardEmptied(listOf(card2, singleCard3), oldBar, oldBar))
    }

    @Test
    fun settingsSubPageSlotClosesActivePageAndIgnoresStaleDetach() {
        val slot = SettingsSubPageSlot()
        var closedFirst = 0
        var closedSecond = 0
        val page1: @androidx.compose.runtime.Composable () -> Unit = {}
        val page2: @androidx.compose.runtime.Composable () -> Unit = {}

        slot.close() // No-op when empty
        assertNull(slot.page)

        slot.attach(page1) { closedFirst++ }
        assertEquals(page1, slot.page)
        slot.close()
        assertEquals(1, closedFirst)

        // Replacing with page2 then detaching stale page1 must keep page2 active and closable.
        slot.attach(page2) { closedSecond++ }
        slot.detach(page1)
        assertEquals(page2, slot.page)
        slot.close()
        assertEquals(1, closedSecond)

        slot.detach(page2)
        assertNull(slot.page)
        slot.close()
        assertEquals(1, closedSecond)
    }

    @Test
    fun renameHelpersPreserveDotfilesCoerceStaleModesAndGateConfirm() {
        assertEquals(".nomedia", stripFileExtensionForRename(".nomedia"))
        assertEquals(".hidden", stripFileExtensionForRename(".hidden.txt"))
        assertEquals("photo", stripFileExtensionForRename("photo.jpg"))
        assertEquals("README", stripFileExtensionForRename("README"))

        assertEquals(2, coerceRenameSimpleMode(simpleMode = 3, canSwap = false, canReverseOrder = true))
        assertEquals(3, coerceRenameSimpleMode(simpleMode = 3, canSwap = true, canReverseOrder = true))
        assertEquals(2, coerceRenameSimpleMode(simpleMode = 4, canSwap = false, canReverseOrder = false))
        assertEquals(4, coerceRenameSimpleMode(simpleMode = 4, canSwap = false, canReverseOrder = true))

        // Blank / empty inputs cannot confirm on Simple tab.
        assertFalse(canConfirmRename(0, 0, 1, "", "", "", false, false))
        assertTrue(canConfirmRename(0, 0, 1, "_v2", "", "", false, false))
        assertFalse(canConfirmRename(0, 2, 1, "", "", "   ", false, false))
        assertTrue(canConfirmRename(0, 2, 1, "", "", "new_name", false, false))
        assertFalse(canConfirmRename(0, 2, 3, "", "", "   ", false, true))
        assertTrue(canConfirmRename(0, 2, 3, "", "old", "", false, true))
        // Pattern tab always confirms (falls back to default pattern).
        assertTrue(canConfirmRename(1, 2, 1, "", "", "", false, false))
    }

    @Test
    fun quickEditTargetParsingAndCappingHandleEdgeCases() {
        assertNull(parseQuickEditTargetMb(""))
        assertNull(parseQuickEditTargetMb("."))
        assertNull(parseQuickEditTargetMb("0"))
        assertNull(parseQuickEditTargetMb("0.0"))
        assertNull(parseQuickEditTargetMb("1.2.3"))
        assertEquals(2.5, parseQuickEditTargetMb("2.5")!!, 1e-6)
        assertEquals(2.5, parseQuickEditTargetMb("2,5")!!, 1e-6)

        val twoMb = 2L * 1024L * 1024L
        // Exact match with original must NOT be flagged as capped ("More than the original").
        assertEquals(twoMb to false, resolveQuickEditTargetBytes(2.0, originalBytes = twoMb))
        // Strictly larger than original caps to original and sets capped = true.
        assertEquals(twoMb to true, resolveQuickEditTargetBytes(5.0, originalBytes = twoMb))
        // Smaller than original keeps target and sets capped = false.
        assertEquals(1024L * 1024L to false, resolveQuickEditTargetBytes(1.0, originalBytes = twoMb))
        // Unknown original size (<= 0) never caps.
        assertEquals(twoMb to false, resolveQuickEditTargetBytes(2.0, originalBytes = 0L))
    }

    @Test
    fun safeAutoHideSecondsPreventsNaNAndCycleOverflow() {
        for (raw in listOf(Int.MIN_VALUE, -10, -2, -1, 0)) {
            val safe = safeAutoHideSeconds(raw)
            assertEquals(1, safe)
            val cycleMs = safe * 1000 + 1600
            assertTrue("cycleMs must be positive", cycleMs > 0)
            val sweep = 360f * (1f - seg(500f, 300f, 300f + safe * 1000f))
            assertFalse("sweepAngle must not be NaN", sweep.isNaN())
        }
        assertEquals(4, safeAutoHideSeconds(4))
        assertEquals(60, safeAutoHideSeconds(Int.MAX_VALUE))
        assertTrue(safeAutoHideSeconds(Int.MAX_VALUE) * 1000 + 1600 > 0)
    }
}
