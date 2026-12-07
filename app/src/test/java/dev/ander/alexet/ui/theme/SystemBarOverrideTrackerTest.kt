package dev.ander.alexet.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemBarOverrideTrackerTest {

    @Test
    fun liveUiModeChangesUpdateEffectiveDarkWhenNoOverlayActive() {
        val tracker = SystemBarOverrideTracker()

        assertFalse(tracker.setBaseDark(false))
        assertTrue(tracker.setBaseDark(true))
        assertFalse(tracker.setBaseDark(false))
    }

    @Test
    fun nestedPlayerInsideViewerDoesNotResetViewerToLightOnDispose() {
        val tracker = SystemBarOverrideTracker()
        tracker.setBaseDark(false) // Light gallery

        val viewerToken = Any()
        val playerToken = Any()

        assertTrue(tracker.putOverride(viewerToken, darkBackground = true))
        assertTrue(tracker.putOverride(playerToken, darkBackground = true))

        // Closing video player inside viewer must keep dark background (white icons)
        assertTrue(tracker.removeOverride(playerToken))
        // Closing viewer restores light gallery (dark icons)
        assertFalse(tracker.removeOverride(viewerToken))
    }

    @Test
    fun crossFadingViewerToPhotoEditorKeepsDarkIconsThroughout() {
        val tracker = SystemBarOverrideTracker()
        tracker.setBaseDark(false)

        val viewerToken = Any()
        val editorToken = Any()

        assertTrue(tracker.putOverride(viewerToken, darkBackground = true))
        // Editor mounts while viewer is still fading out
        assertTrue(tracker.putOverride(editorToken, darkBackground = true))
        // Viewer finishes exit animation and disposes
        assertTrue(tracker.removeOverride(viewerToken))
        // Editor closes -> restores light gallery
        assertFalse(tracker.removeOverride(editorToken))
    }

    @Test
    fun systemThemeChangeWhileViewerOpenIsRespectedOnViewerExit() {
        val tracker = SystemBarOverrideTracker()
        tracker.setBaseDark(false) // Started in light mode

        val viewerToken = Any()
        assertTrue(tracker.putOverride(viewerToken, darkBackground = true))

        // System switches to dark mode while viewer is open
        assertTrue(tracker.setBaseDark(true))

        // Exiting viewer must stay dark (new base theme), not revert to stale light mode
        assertTrue(tracker.removeOverride(viewerToken))
    }
}
