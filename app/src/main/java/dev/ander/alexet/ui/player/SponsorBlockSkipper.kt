package dev.ander.alexet.ui.player

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.ander.alexet.data.SponsorBlockCategory

/**
 * Follows the segments of the current video and skips those of the [autoSkip] categories as
 * playback reaches them. The player's progress ticker calls [skipSegmentReached].
 */
@UnstableApi
class SponsorBlockSkipper(
    private val player: Player,
    private val autoSkip: () -> Set<SponsorBlockCategory>,
    private val onSegmentsChanged: (List<SponsorSegment>) -> Unit,
    private val onSkipped: (SponsorBlockCategory) -> Unit,
) : Player.Listener {

    private var segments = emptyList<SponsorSegment>()
    private var lastPositionMs = 0L

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(Player.EVENT_TRACKS_CHANGED, Player.EVENT_TIMELINE_CHANGED)) {
            updateSegments(player.currentTracks.chapters(player.duration).toSponsorSegments(player.duration))
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        lastPositionMs = newPosition.positionMs
    }

    fun updateSegments(newSegments: List<SponsorSegment>) {
        if (newSegments == segments) return
        segments = newSegments
        onSegmentsChanged(newSegments)
    }

    fun skipSegmentReached(minPositionMs: Long = Long.MIN_VALUE) {
        if (segments.isEmpty()) return
        val autoSkip = autoSkip()
        val rawPositionMs = player.currentPosition
        val positionMs = if (
            minPositionMs >= 0L &&
            rawPositionMs < minPositionMs &&
            minPositionMs - rawPositionMs <= MESSAGE_POSITION_LAG_MS
        ) {
            minPositionMs
        } else {
            rawPositionMs
        }
        val segment = segments.autoSkipSegment(lastPositionMs, positionMs, autoSkip)
        lastPositionMs = positionMs
        if (segment == null) return
        val dur = player.duration
        val targetMs = (if (dur > 0L) segment.endMs.coerceAtMost(dur) else segment.endMs).coerceAtLeast(0L)
        lastPositionMs = targetMs
        player.seekTo(targetMs)
        onSkipped(segment.categories.first { it in autoSkip })
    }

    companion object {
        /** Max lag tolerated between ExoPlayer internal PlayerMessage delivery and Main PlaybackInfo. */
        internal const val MESSAGE_POSITION_LAG_MS = 1_000L
    }
}
