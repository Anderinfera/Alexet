package dev.ander.alexet.data.videoeditor

import android.net.DummyUri
import dev.ander.alexet.data.GalleryMedia
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoExportRemuxTest {

    private fun sampleClip(
        startTrimMs: Long = 0L,
        endTrimMs: Long = 10_000L,
        rotation: Int = 0,
        isMuted: Boolean = false,
        volume: Float = 1.0f,
    ): VideoClipItem {
        val media = GalleryMedia(
            id = 10L,
            uri = DummyUri(),
            displayName = "clip.mp4",
            mimeType = "video/mp4",
            dateTakenMs = 0L,
            dateModifiedMs = 0L,
            dateAddedMs = 0L,
            sizeBytes = 5_000_000L,
            width = 1920,
            height = 1080,
            durationMs = 10_000L,
            bucketId = 1L,
            bucketName = "Movies",
            relativePath = "Movies/",
        )
        return VideoClipItem(
            media = media,
            sourceDurationMs = 10_000L,
            startTrimMs = startTrimMs,
            endTrimMs = endTrimMs,
            rotation = rotation,
            isMuted = isMuted,
            volume = volume,
        )
    }

    @Test
    fun canRemuxFastPathRespectsQualitySliderAndPresetForMp4() {
        val project = VideoProjectState(clips = listOf(sampleClip()))

        // Default VideoExportConfig has qualityPercent = 85 -> must NOT bypass Transformer.
        assertFalse(VideoExportEngine.canRemuxFastPath(project, VideoExportConfig()))
        assertFalse(VideoExportEngine.canRemuxFastPath(project, VideoExportConfig(qualityPercent = 10, quality = ExportQuality.LOW)))
        assertFalse(VideoExportEngine.canRemuxFastPath(project, VideoExportConfig(qualityPercent = 95, quality = ExportQuality.HIGH)))
        assertFalse(VideoExportEngine.canRemuxFastPath(project, VideoExportConfig(qualityPercent = 100, quality = ExportQuality.MEDIUM)))
        assertFalse(VideoExportEngine.canRemuxFastPath(project, VideoExportConfig(qualityPercent = 100, quality = ExportQuality.LOW)))

        // Full 100% + HIGH + Original resolution/aspect + no bitrate override -> allowed.
        assertTrue(
            VideoExportEngine.canRemuxFastPath(
                project,
                VideoExportConfig(qualityPercent = 100, quality = ExportQuality.HIGH),
            ),
        )
        // Explicit bitrate or CBR still falls back to Transformer.
        assertFalse(
            VideoExportEngine.canRemuxFastPath(
                project,
                VideoExportConfig(qualityPercent = 100, quality = ExportQuality.HIGH, videoBitrate = 4_000_000),
            ),
        )
        assertFalse(
            VideoExportEngine.canRemuxFastPath(
                project,
                VideoExportConfig(qualityPercent = 100, quality = ExportQuality.HIGH, constantBitrate = true),
            ),
        )
    }

    @Test
    fun canRemuxFastPathAllowsAudioOnlyWithStartTrim() {
        val trimmed = VideoProjectState(clips = listOf(sampleClip(startTrimMs = 2_000L)))
        assertFalse(
            VideoExportEngine.canRemuxFastPath(
                trimmed,
                VideoExportConfig(format = ExportFormat.MP4, qualityPercent = 100, quality = ExportQuality.HIGH),
            ),
        )
        assertTrue(
            VideoExportEngine.canRemuxFastPath(
                trimmed,
                VideoExportConfig(format = ExportFormat.AUDIO_ONLY),
            ),
        )
    }

    @Test
    fun remuxFpsCompatibilityRejectsUnknownSourceFpsWhenCapIsSet() {
        // Unknown / VFR source FPS must not silently bypass an explicit FPS cap.
        assertFalse(VideoExportEngine.isRemuxFpsCompatible(targetFps = 30, sourceFps = null))
        assertFalse(VideoExportEngine.isRemuxFpsCompatible(targetFps = 30, sourceFps = 0f))
        assertFalse(VideoExportEngine.isRemuxFpsCompatible(targetFps = 30, sourceFps = Float.NaN))

        // No FPS cap (fps <= 0) allows unknown source FPS.
        assertTrue(VideoExportEngine.isRemuxFpsCompatible(targetFps = 0, sourceFps = null))
        assertTrue(VideoExportEngine.isRemuxFpsCompatible(targetFps = 0, sourceFps = 60f))

        // Known source FPS compared against target cap (+0.5 tolerance).
        assertTrue(VideoExportEngine.isRemuxFpsCompatible(targetFps = 30, sourceFps = 30f))
        assertTrue(VideoExportEngine.isRemuxFpsCompatible(targetFps = 30, sourceFps = 29.97f))
        assertFalse(VideoExportEngine.isRemuxFpsCompatible(targetFps = 30, sourceFps = 60f))
    }
}
