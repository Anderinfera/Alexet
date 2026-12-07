package dev.ander.alexet.ui.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineZoomTest {

    private fun trackPx(scale: Float, durationMs: Long) = TimelineZoom.PX_PER_SECOND * scale * durationMs / 1000f

    @Test
    fun shortVideosKeepTheFullZoom() {
        val minute = 60_000L
        assertEquals(TimelineZoom.MAX, TimelineZoom.maxFor(minute), 0f)
        assertEquals(TimelineZoom.MIN..TimelineZoom.MAX, TimelineZoom.range(minute))
        assertEquals(2.5f, TimelineZoom.effective(2.5f, minute), 0f)
    }

    @Test
    fun theTrackNeverOutgrowsWhatComposeCanLayOut() {
        // Compose can't lay out anything wider than about 262 000 px.
        for (minutes in listOf(10L, 22L, 30L, 66L, 90L, 240L, 600L)) {
            val duration = minutes * 60_000L
            val widest = trackPx(TimelineZoom.effective(TimelineZoom.MAX, duration), duration)
            assertTrue("$minutes min: $widest px", widest <= TimelineZoom.MAX_TRACK_PX + 1f)
            val narrowest = trackPx(TimelineZoom.effective(0f, duration), duration)
            assertTrue("$minutes min: $narrowest px", narrowest <= TimelineZoom.MAX_TRACK_PX + 1f)
        }
    }

    @Test
    fun aVeryLongTimelineZoomsOutBelowTheUsualMinimum() {
        val tenHours = 10 * 3_600_000L
        val range = TimelineZoom.range(tenHours)
        assertTrue(range.endInclusive < TimelineZoom.MIN)
        assertEquals(range.endInclusive, range.start, 0f)
    }

    @Test
    fun formatDurationMsMatchesExpectedFormattingAcrossRanges() {
        assertEquals("00:00.00", formatDurationMs(0L))
        assertEquals("00:00.00", formatDurationMs(-500L))
        assertEquals("00:00.09", formatDurationMs(95L))
        assertEquals("01:05.23", formatDurationMs(65_239L))
        assertEquals("59:59.99", formatDurationMs(3_599_999L))
        assertEquals("01:00:00.00", formatDurationMs(3_600_000L))
        assertEquals("01:02:03.04", formatDurationMs(3_723_040L))
        assertEquals("100:00:00.00", formatDurationMs(360_000_000L))
    }

    @Test
    fun roomBeforeAndAfterItemsMatchPairScan() {
        data class Item(val id: String, val start: Long, val end: Long)
        val items = listOf(
            Item("a", 0L, 1_000L),
            Item("b", 1_500L, 3_000L),
            Item("c", 3_200L, 4_000L),
        )
        val pxPerMs = 0.05f
        for (self in items) {
            val others = items.filter { it.id != self.id }.map { it.start to it.end }
            assertEquals(
                roomBefore(self.start, others, pxPerMs),
                roomBeforeItems(self.start, self.id, items, pxPerMs, { it.id }, { it.start }, { it.end }),
            )
            assertEquals(
                roomAfter(self.end, others, pxPerMs),
                roomAfterItems(self.end, self.id, items, pxPerMs, { it.id }, { it.start }, { it.end }),
            )
        }
    }
}
