package dev.ander.alexet.ui.gallery

import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ViewerAndMediaInfoTest {

    @Test
    fun selectionSummaryTitleHasNoDanglingSeparatorForMixedAlbumsAndMultipleFiles() {
        val title = buildSelectionSummaryTitle(
            albumNames = listOf("Camera"),
            mediaNames = listOf("IMG_001.jpg", "IMG_002.jpg", "IMG_003.jpg"),
            formatSelectedCount = { "$it selected" },
        )
        assertEquals("Camera · 3 selected", title)
    }

    @Test
    fun selectionSummaryTitleHandlesSingleFileAndAlbumOnlyCases() {
        assertEquals(
            "Camera · IMG_001.jpg",
            buildSelectionSummaryTitle(
                albumNames = listOf("Camera"),
                mediaNames = listOf("IMG_001.jpg"),
                formatSelectedCount = { "$it selected" },
            ),
        )
        assertEquals(
            "2 selected",
            buildSelectionSummaryTitle(
                albumNames = emptyList(),
                mediaNames = listOf("a.jpg", "b.jpg"),
                formatSelectedCount = { "$it selected" },
            ),
        )
        assertEquals(
            "Camera, Downloads",
            buildSelectionSummaryTitle(
                albumNames = listOf("Camera", "Downloads"),
                mediaNames = emptyList(),
                formatSelectedCount = { "$it selected" },
            ),
        )
    }

    @Test
    fun formatDateUpdatesWhenDefaultTimeZoneChanges() {
        val original = TimeZone.getDefault()
        try {
            val timestamp = 1_700_000_000_000L // 2023-11-14T22:13:20Z
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val utcText = formatDate(timestamp)

            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            val tokyoText = formatDate(timestamp)

            assertNotEquals("formatDate must not serve stale timezone after TimeZone change", utcText, tokyoText)
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
