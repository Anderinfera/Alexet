package dev.ander.alexet.ui.videoeditor

import android.content.ContextWrapper
import android.net.DummyUri
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.data.videoeditor.VideoClipItem
import dev.ander.alexet.data.videoeditor.VideoProjectState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoEditorStateHolderTest {

    private fun stubContext() = ContextWrapper(null)

    private fun sampleVideo(id: Long, durationMs: Long = 10_000L): GalleryMedia = GalleryMedia(
        id = id,
        uri = DummyUri("content://test/video/$id"),
        displayName = "clip_$id.mp4",
        mimeType = "video/mp4",
        dateTakenMs = 0L,
        dateModifiedMs = 0L,
        dateAddedMs = 0L,
        sizeBytes = 1024L,
        width = 1920,
        height = 1080,
        durationMs = durationMs,
        bucketId = 1L,
        bucketName = "Movies",
        relativePath = "Movies/",
    )

    @Test
    fun updateSpeedClampsPlayheadWhenTimelineShrinks() {
        val state = VideoEditorStateHolder(listOf(sampleVideo(1L, 10_000L)), stubContext())
        try {
            state.playheadMs = 9_500L
            state.updateSpeed(4.0f, applyToAll = false)
            assertEquals(2_500L, state.project.totalTimelineDurationMs)
            assertEquals(2_500L, state.playheadMs)
        } finally {
            state.release()
        }
    }

    @Test
    fun undoAndRedoClampPlayheadAndClearFramingLocks() {
        val clip1 = sampleVideo(1L, 5_000L)
        val clip2 = sampleVideo(2L, 5_000L)
        val state = VideoEditorStateHolder(listOf(clip1), stubContext())
        try {
            state.addClips(listOf(clip2), stubContext())
            assertEquals(10_000L, state.project.totalTimelineDurationMs)
            state.playheadMs = 9_000L
            state.framingLocked = true
            state.fitLocked = true

            // Undo removes clip2 (timeline shrinks to 5_000ms) -> playhead must clamp to 5_000ms
            state.undo()
            assertEquals(5_000L, state.project.totalTimelineDurationMs)
            assertEquals(5_000L, state.playheadMs)
            assertFalse(state.framingLocked)
            assertFalse(state.fitLocked)

            // Redo restores clip2 and also clears locks
            state.framingLocked = true
            state.redo()
            assertEquals(10_000L, state.project.totalTimelineDurationMs)
            assertFalse(state.framingLocked)
            assertFalse(state.fitLocked)
        } finally {
            state.release()
        }
    }

    @Test
    fun removeSelectedClipBumpsSeekGenerationAndClearsLocks() {
        val state = VideoEditorStateHolder(
            listOf(sampleVideo(1L, 4_000L), sampleVideo(2L, 6_000L)),
            stubContext(),
        )
        try {
            state.selectClip(1)
            state.playheadMs = 5_000L
            state.framingLocked = true
            state.fitLocked = true
            val beforeGen = state.seekGeneration

            state.removeSelectedClip()

            assertEquals(1, state.project.clips.size)
            assertEquals(0, state.project.selectedClipIndex)
            assertEquals(0L, state.playheadMs)
            assertEquals(beforeGen + 1, state.seekGeneration)
            assertFalse(state.framingLocked)
            assertFalse(state.fitLocked)
        } finally {
            state.release()
        }
    }

    @Test
    fun processDeathRestoreKeepsUserAddedClipsWithSyntheticIds() {
        val initial = sampleVideo(1L, 4_000L)
        val added = sampleVideo(999_999L, 3_000L)
        val restoredProject = VideoProjectState(
            clips = listOf(
                VideoClipItem(media = initial, sourceDurationMs = 4_000L, timelineStartMs = 0L, startTrimMs = 500L, endTrimMs = 3_500L),
                VideoClipItem(media = added, sourceDurationMs = 3_000L, timelineStartMs = 3_000L, startTrimMs = 0L, endTrimMs = 3_000L),
            ),
            selectedClipIndex = 1,
        )

        val state = VideoEditorStateHolder(listOf(initial), stubContext(), restored = restoredProject)
        try {
            assertEquals(2, state.project.clips.size)
            assertEquals(added.id, state.project.clips[1].media.id)
            assertEquals(500L, state.project.clips[0].startTrimMs)
            assertEquals(1, state.project.selectedClipIndex)
        } finally {
            state.release()
        }
    }

    @Test
    fun selectClipClearsFramingLocksAndActivePreviewClipFollowsPlayhead() {
        val state = VideoEditorStateHolder(
            listOf(sampleVideo(1L, 4_000L), sampleVideo(2L, 6_000L)),
            stubContext(),
        )
        try {
            state.framingLocked = true
            state.fitLocked = true
            state.selectClip(1)
            assertFalse(state.framingLocked)
            assertFalse(state.fitLocked)

            // Playhead in clip 0 while clip 1 is selected -> activePreviewClip targets clip 0
            state.playheadMs = 1_500L
            assertEquals(0, state.activePreviewClipIndex())
            assertEquals(1L, state.activePreviewClip()?.media?.id)

            // Playhead at timeline end (outside all clips) -> falls back to selectedClip (clip 1)
            state.playheadMs = 10_000L
            assertEquals(1, state.activePreviewClipIndex())
            assertEquals(2L, state.activePreviewClip()?.media?.id)
        } finally {
            state.release()
        }
    }

    @Test
    fun previousAndNextClipTargetNavigateCorrectlyAcrossGapsAndEnd() {
        val clips = listOf(
            VideoClipItem(media = sampleVideo(1L, 3_000L), sourceDurationMs = 3_000L, timelineStartMs = 0L, startTrimMs = 0L, endTrimMs = 3_000L),
            VideoClipItem(media = sampleVideo(2L, 3_000L), sourceDurationMs = 3_000L, timelineStartMs = 5_000L, startTrimMs = 0L, endTrimMs = 3_000L),
        )
        val total = 8_000L

        // In gap [3000, 5000): prev -> Clip 0 (0ms), next -> Clip 1 (5000ms)
        assertEquals(0L, previousClipTargetMs(clips, 4_000L))
        assertEquals(5_000L, nextClipTargetMs(clips, 4_000L, total))

        // At timeline end (8000ms): prev -> Clip 1 (5000ms), next -> stays at end (8000ms)
        assertEquals(5_000L, previousClipTargetMs(clips, 8_000L))
        assertEquals(8_000L, nextClipTargetMs(clips, 8_000L, total))

        // Inside Clip 1 (6000ms): prev -> Clip 0 (0ms), next -> end (8000ms)
        assertEquals(0L, previousClipTargetMs(clips, 6_000L))
        assertEquals(8_000L, nextClipTargetMs(clips, 6_000L, total))
    }

    @Test
    fun snapTimestampMatchesDirectScanAndExclusion() {
        val clip1 = VideoClipItem(media = sampleVideo(1L, 3_000L), sourceDurationMs = 3_000L, timelineStartMs = 0L, startTrimMs = 0L, endTrimMs = 3_000L)
        val clip2 = VideoClipItem(media = sampleVideo(2L, 3_000L), sourceDurationMs = 3_000L, timelineStartMs = 5_000L, startTrimMs = 0L, endTrimMs = 3_000L)
        val state = VideoEditorStateHolder(
            listOf(clip1.media),
            stubContext(),
            restored = VideoProjectState(clips = listOf(clip1, clip2)),
        )
        try {
            state.playheadMs = 2_000L
            // Snaps to playhead within threshold
            assertEquals(2_000L, state.snapTimestamp(2_120L, thresholdMs = 200L))
            // Snaps to clip2 start when clip1 is excluded
            assertEquals(5_000L, state.snapTimestamp(4_900L, excludeId = clip1.id, thresholdMs = 200L))
            // Excludes clip2's own boundaries when snapping clip2
            assertEquals(4_900L, state.snapTimestamp(4_900L, excludeId = clip2.id, thresholdMs = 200L))
            // Snaps to 0L
            assertEquals(0L, state.snapTimestamp(150L, excludeId = clip1.id, thresholdMs = 200L))
            // Unchanged outside threshold
            assertEquals(3_800L, state.snapTimestamp(3_800L, thresholdMs = 200L))
        } finally {
            state.release()
        }
    }
}
