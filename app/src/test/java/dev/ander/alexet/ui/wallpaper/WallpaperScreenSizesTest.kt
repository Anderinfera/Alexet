package dev.ander.alexet.ui.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperScreenSizesTest {

    @Test
    fun isLikelyFoldedClassifiesStandardPhoneAndCoverScreensAsFolded() {
        // 1080x2400 standard phone (no folding feature, no unfolded display observed yet)
        assertTrue(isLikelyFolded(foldableState = null, current = IntSize2(1080, 2400), unfoldedTarget = null))
        // Foldable cover screens (Pixel 9 Pro Fold, Galaxy Z Fold, 16:9 phone)
        assertTrue(isLikelyFolded(foldableState = null, current = IntSize2(1080, 2424), unfoldedTarget = null))
        assertTrue(isLikelyFolded(foldableState = null, current = IntSize2(968, 2376), unfoldedTarget = null))
        assertTrue(isLikelyFolded(foldableState = null, current = IntSize2(1080, 1920), unfoldedTarget = null))
        assertTrue(isLikelyFolded(foldableState = null, current = IntSize2(1440, 3120), unfoldedTarget = null))
    }

    @Test
    fun isLikelyFoldedClassifiesSquareAndInnerScreensAsUnfolded() {
        // Pixel 9 Pro Fold inner, Galaxy Z Fold inner, OnePlus Open inner, Pixel Fold inner
        assertFalse(isLikelyFolded(foldableState = null, current = IntSize2(2076, 2152), unfoldedTarget = null))
        assertFalse(isLikelyFolded(foldableState = null, current = IntSize2(1856, 2160), unfoldedTarget = null))
        assertFalse(isLikelyFolded(foldableState = null, current = IntSize2(2268, 2440), unfoldedTarget = null))
        assertFalse(isLikelyFolded(foldableState = null, current = IntSize2(2208, 1840), unfoldedTarget = null))
        assertFalse(isLikelyFolded(foldableState = null, current = null, unfoldedTarget = null))
    }

    @Test
    fun isLikelyFoldedDetectsSmallerAreaAgainstKnownUnfoldedTarget() {
        val unfolded = IntSize2(2076, 2152)
        assertTrue(isLikelyFolded(foldableState = null, current = IntSize2(1080, 2424), unfoldedTarget = unfolded))
        assertFalse(isLikelyFolded(foldableState = null, current = IntSize2(2076, 2152), unfoldedTarget = unfolded))
    }

    @Test
    fun parseWallpaperSidePxClampsBoundsAndPreventsOverflow() {
        assertEquals(1080, parseWallpaperSidePx("1080", fallback = 2424))
        assertEquals(MIN_WALLPAPER_SIDE_PX, parseWallpaperSidePx("50", fallback = 1080))
        assertEquals(MAX_WALLPAPER_SIDE_PX, parseWallpaperSidePx("10800", fallback = 1080))
        assertEquals(MAX_WALLPAPER_SIDE_PX, parseWallpaperSidePx("99999", fallback = 1080))
        // Int overflow falls back to clamped fallback instead of crashing or saving absurd dimensions
        assertEquals(1080, parseWallpaperSidePx("999999999999", fallback = 1080))
        assertEquals(MAX_WALLPAPER_SIDE_PX, parseWallpaperSidePx("", fallback = 20000))
    }
}
