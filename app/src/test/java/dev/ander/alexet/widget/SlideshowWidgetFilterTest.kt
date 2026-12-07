package dev.ander.alexet.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlideshowWidgetFilterTest {

    @Test
    fun hidesPhotosInHiddenAlbumsOrHiddenMediaIds() {
        val hiddenMedia = setOf(101L, 202L)
        val hiddenAlbums = setOf(500L)

        assertFalse(SlideshowWidget.isAllowedWhenHiding(101L, 10L, hiddenMedia, hiddenAlbums))
        assertFalse(SlideshowWidget.isAllowedWhenHiding(303L, 500L, hiddenMedia, hiddenAlbums))
        assertTrue(SlideshowWidget.isAllowedWhenHiding(303L, 10L, hiddenMedia, hiddenAlbums))
        assertTrue(SlideshowWidget.isAllowedWhenHiding(null, null, hiddenMedia, hiddenAlbums))
    }
}
