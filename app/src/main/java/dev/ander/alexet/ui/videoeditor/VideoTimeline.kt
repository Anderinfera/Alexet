package dev.ander.alexet.ui.videoeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import dev.ander.alexet.ui.theme.tabular
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import dev.ander.alexet.R
import java.io.File
import kotlin.math.roundToInt

@Composable
fun VideoTimeline(
    state: VideoEditorStateHolder,
    onAddClipClick: () -> Unit,
    onAddAudioClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val project = state.project
    val totalDurationMs = project.totalTimelineDurationMs.coerceAtLeast(1000L)
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val audioTrackBg = Color(0xFF14532D)
    val audioTrackFg = Color(0xFFA7F3D0)
    val textTrackBg = Color(0xFF4C1D95)
    val textTrackFg = Color(0xFFDDD6FE)
    val headerBtnColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    )

    val startMarginDp = 20.dp
    val startMarginPx = with(density) { startMarginDp.toPx() }

    // Pixels per second calculation; the zoom is capped so a long timeline stays layable.
    val scale = TimelineZoom.effective(state.timelineScale, totalDurationMs)
    val zoomRange = TimelineZoom.range(totalDurationMs)
    val basePxPerSec = TimelineZoom.PX_PER_SECOND * scale
    val pxPerMs = basePxPerSec / 1000f

    val totalWidthPx = (totalDurationMs * pxPerMs).coerceAtLeast(400f)
    val totalWidthDp = with(density) { totalWidthPx.toDp() }

    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLowest)
            .padding(vertical = 4.dp),
    ) {
        // --- Timeline Header: Timecode & Quick Action Buttons ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Millisecond precision timer
            PlayheadTimecode(state, totalDurationMs)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                // Zoom Out / In
                FilledTonalIconButton(
                    onClick = { state.timelineScale = (scale / 1.3f).coerceIn(zoomRange) },
                    colors = headerBtnColors,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = { state.timelineScale = (scale * 1.3f).coerceIn(zoomRange) },
                    colors = headerBtnColors,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, modifier = Modifier.size(18.dp))
                }

                // Split Clip Button
                FilledTonalIconButton(
                    onClick = { state.splitSelectedClipAtPlayhead() },
                    colors = headerBtnColors,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Rounded.ContentCut,
                        contentDescription = stringResource(R.string.split_clip),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Add Clip Button
                FilledTonalIconButton(
                    onClick = onAddClipClick,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.primaryContainer,
                        contentColor = colors.onPrimaryContainer,
                    ),
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_clip),
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Delete Clip Button
                if (project.clips.size > 1) {
                    FilledTonalIconButton(
                        onClick = { state.removeSelectedClip() },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.errorContainer,
                            contentColor = colors.onErrorContainer,
                        ),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.delete_clip),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // --- Interactive Multi-Track Scrollable Timeline ---
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp),
        ) {
            val parentWidth = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState),
            ) {
                // Track Width Container — always at least full screen width
                val trackContentWidth = startMarginDp + totalWidthDp + 300.dp
                val effectiveTrackWidth = if (trackContentWidth < parentWidth) parentWidth else trackContentWidth
                Box(
                    modifier = Modifier
                        .width(effectiveTrackWidth)
                        .fillMaxHeight(),
                ) {
                // 1. Time Ruler (Top Bar)
                val currentTotalDurationMs by rememberUpdatedState(totalDurationMs)
                val currentPxPerMs by rememberUpdatedState(pxPerMs)
                TimelineRuler(
                    state = state,
                    totalDurationMs = totalDurationMs,
                    scale = scale,
                    pxPerMs = pxPerMs,
                    startMarginPx = startMarginPx,
                    backgroundColor = colors.surfaceContainerLow,
                    tickMajorColor = colors.onSurfaceVariant.copy(alpha = 0.55f),
                    tickMinorColor = colors.onSurfaceVariant.copy(alpha = 0.25f),
                )

                // 2. Track V1: Video Clips (height 60dp, offset 26dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 26.dp)
                        .height(60.dp),
                ) {
                    project.clips.forEachIndexed { index, clip ->
                        val isSelected = index == project.selectedClipIndex
                        val clipLeftPx = clip.timelineStartMs * pxPerMs
                        val clipWidthPx = clip.trimmedDurationMs * pxPerMs
                        val clipWidthDp = with(density) { clipWidthPx.toDp() }.coerceAtLeast(24.dp)
                        val clipLeftDp = startMarginDp + with(density) { clipLeftPx.toDp() }

                        var initialDragStartMs by remember(clip.id) { mutableLongStateOf(0L) }
                        val trimScratch = remember(clip.id) { TrimDragScratch() }

                        Box(
                            modifier = Modifier
                                .offset(x = clipLeftDp)
                                .width(clipWidthDp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceContainerHigh)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) colors.primaryContainer else colors.outlineVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .pointerInput(clip.id) {
                                    detectTapGestures {
                                        state.selectClip(index)
                                    }
                                }
                                .pointerInput(clip.id, pxPerMs) {
                                    // Drag clip along timeline with magnetic snapping
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            // From the project, not the captured clip: this gesture
                                            // handler outlives earlier moves of the same clip.
                                            val current = state.project.clips.find { it.id == clip.id }
                                            state.project.clips.indexOfFirst { it.id == clip.id }
                                                .takeIf { it >= 0 }?.let { state.selectClip(it) }
                                            initialDragStartMs = current?.timelineStartMs ?: clip.timelineStartMs
                                        },
                                        // The gesture is over: the next one is a new undo step and starts from where the item is.
                                        onDragEnd = { state.endGesture() },
                                        onDragCancel = { state.endGesture() },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                        // Not below 0: dragged past the start, the clip waited for
                                        // the finger to come all the way back.
                                        initialDragStartMs = (initialDragStartMs + deltaMs).coerceAtLeast(0L)
                                        state.moveClipTimeline(clip.id, initialDragStartMs)
                                    }
                                },
                        ) {
                            // Full Unobstructed Video Thumbnail Strip
                            AsyncImage(
                                // A video file is no image for the default decoders: the gallery's
                                // thumbnail fetcher reads a frame (and repairs broken metadata).
                                model = dev.ander.alexet.ui.components.MediaThumb(
                                    uri = clip.media.uri,
                                    id = clip.media.id,
                                    isVideo = clip.media.isVideo,
                                    path = clip.media.absolutePath,
                                ),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.92f),
                            )

                            // Top-left compact track badge & duration (CapCut style)
                            if (clipWidthDp >= 36.dp) {
                                val badgeLabel = if (clipWidthDp < 75.dp) "V${index + 1}" else "V${index + 1} • ${formatDurationMs(clip.trimmedDurationMs)}"
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.tabular().copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(
                                            start = 8.dp,
                                            top = 4.dp,
                                            end = 8.dp,
                                        )
                                        .background(colors.surfaceContainerLowest.copy(alpha = 0.78f), CircleShape)
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }

                        // Trim handles: thin ones on the edges, bigger ones outside when selected.
                        val currentClipState = rememberUpdatedState(clip)
                        val startRoom = if (isSelected) {
                            EdgeRoom(
                                canGrow = clip.startTrimMs > 0L && clip.timelineStartMs > 0L,
                                roomPx = roomBeforeItems(
                                    edgeMs = clip.timelineStartMs,
                                    selfId = clip.id,
                                    items = project.clips,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.timelineStartMs },
                                    endOf = { it.timelineStartMs + it.trimmedDurationMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val endRoom = if (isSelected) {
                            val clipEndMs = clip.timelineStartMs + clip.trimmedDurationMs
                            EdgeRoom(
                                canGrow = clip.endTrimMs < clip.sourceDurationMs,
                                roomPx = roomAfterItems(
                                    edgeMs = clipEndMs,
                                    selfId = clip.id,
                                    items = project.clips,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.timelineStartMs },
                                    endOf = { it.timelineStartMs + it.trimmedDurationMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val clipStartDrag = remember(clip.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = {
                                    val c = currentClipState.value
                                    state.isScrubbing = true
                                    state.project.clips.indexOfFirst { it.id == c.id }
                                        .takeIf { it >= 0 }?.let { state.selectClip(it) }
                                    trimScratch.startTrimMs = c.startTrimMs
                                    trimScratch.fixedRightMs = c.timelineStartMs + c.trimmedDurationMs
                                    var prevEnd = 0L
                                    val clips = state.project.clips
                                    for (i in clips.indices) {
                                        val other = clips[i]
                                        if (other.id != c.id) {
                                            val end = other.timelineStartMs + other.trimmedDurationMs
                                            if (end <= c.timelineStartMs && end > prevEnd) prevEnd = end
                                        }
                                    }
                                    trimScratch.prevEndMs = prevEnd
                                },
                                onDrag = { dragAmount ->
                                    val c = currentClipState.value
                                    val deltaMs = (dragAmount / pxPerMs * c.speed).toLong()
                                    val maxDurationTimeline = (trimScratch.fixedRightMs - trimScratch.prevEndMs).coerceAtLeast(0L)
                                    val minStart = (c.endTrimMs - (maxDurationTimeline * c.speed).toLong()).coerceAtLeast(0L)
                                    val maxStart = (c.endTrimMs - 150L).coerceAtLeast(minStart)
                                    trimScratch.startTrimMs = (trimScratch.startTrimMs + deltaMs).coerceIn(minStart, maxStart)
                                    val newTrimmedDur = ((c.endTrimMs - trimScratch.startTrimMs) / c.speed).toLong()
                                    val newTimelineStart = (trimScratch.fixedRightMs - newTrimmedDur).coerceAtLeast(trimScratch.prevEndMs)
                                    state.updateClipTrim(c.id, trimScratch.startTrimMs, c.endTrimMs, newTimelineStart)
                                    val actualStart = state.project.clips.find { it.id == c.id }?.timelineStartMs ?: newTimelineStart
                                    state.playheadMs = actualStart
                                },
                                // The gesture is over: the next one is a new undo step and starts from where the item is.
                                onEnd = {
                                    state.isScrubbing = false
                                    state.endGesture()
                                },
                            )
                        }
                        val clipEndDrag = remember(clip.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = {
                                    val c = currentClipState.value
                                    state.isScrubbing = true
                                    state.project.clips.indexOfFirst { it.id == c.id }
                                        .takeIf { it >= 0 }?.let { state.selectClip(it) }
                                    trimScratch.endTrimMs = c.endTrimMs
                                },
                                onDrag = { dragAmount ->
                                    val c = currentClipState.value
                                    val deltaMs = (dragAmount / pxPerMs * c.speed).toLong()
                                    val minEnd = (c.startTrimMs + 150L).coerceAtMost(c.sourceDurationMs)
                                    trimScratch.endTrimMs = (trimScratch.endTrimMs + deltaMs).coerceIn(minEnd, c.sourceDurationMs)
                                    state.updateClipTrim(c.id, c.startTrimMs, trimScratch.endTrimMs)
                                    val currentTrimmed = ((trimScratch.endTrimMs - c.startTrimMs) / c.speed).toLong()
                                    state.playheadMs = (c.timelineStartMs + currentTrimmed - 1L).coerceAtLeast(c.timelineStartMs)
                                },
                                onEnd = {
                                    state.isScrubbing = false
                                    state.endGesture()
                                },
                            )
                        }
                        EdgeHandles(
                            itemId = clip.id,
                            pxPerMs = pxPerMs,
                            leftDp = clipLeftDp,
                            widthDp = clipWidthDp,
                            selected = isSelected,
                            color = accent,
                            innerWidth = 5.dp,
                            // More of the video before its start, and room on the timeline for it.
                            startRoom = startRoom,
                            endRoom = endRoom,
                            startDrag = clipStartDrag,
                            endDrag = clipEndDrag,
                        )
                    }
                }

                // 3. Track A1: Audio Tracks (height 26dp, offset 92dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 92.dp)
                        .height(26.dp),
                ) {
                    project.audioTracks.forEach { audio ->
                        val isSelected = project.selectedAudioId == audio.id
                        val audioLeftPx = audio.timelineStartMs * pxPerMs
                        val audioWidthPx = (audio.trimmedDurationMs * pxPerMs).coerceAtLeast(36f)
                        val audioWidthDp = with(density) { audioWidthPx.toDp() }
                        val audioLeftDp = startMarginDp + with(density) { audioLeftPx.toDp() }

                        val audioScratch = remember(audio.id) { TrimDragScratch() }

                        Row(
                            modifier = Modifier
                                .offset(x = audioLeftDp)
                                .width(audioWidthDp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(audioTrackBg)
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                    color = if (isSelected) audioTrackFg else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .pointerInput(audio.id) {
                                    detectTapGestures { state.selectAudio(audio.id) }
                                }
                                .pointerInput(audio.id, pxPerMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { state.selectAudio(audio.id) },
                                        // The gesture is over: the next one is a new undo step and starts from where the item is.
                                        onDragEnd = { state.endGesture() },
                                        onDragCancel = { state.endGesture() },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                        state.moveAudioTimeline(audio.id, deltaMs)
                                    }
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = audioTrackFg, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                audio.displayName,
                                color = audioTrackFg,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val currentAudioState = rememberUpdatedState(audio)
                        val audioStartRoom = if (isSelected) {
                            EdgeRoom(
                                canGrow = audio.startTrimMs > 0L && audio.timelineStartMs > 0L,
                                roomPx = roomBeforeItems(
                                    edgeMs = audio.timelineStartMs,
                                    selfId = audio.id,
                                    items = project.audioTracks,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.timelineStartMs },
                                    endOf = { it.timelineStartMs + it.trimmedDurationMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val audioEndRoom = if (isSelected) {
                            val audioEndMs = audio.timelineStartMs + audio.trimmedDurationMs
                            EdgeRoom(
                                canGrow = audio.endTrimMs < audio.sourceDurationMs,
                                roomPx = roomAfterItems(
                                    edgeMs = audioEndMs,
                                    selfId = audio.id,
                                    items = project.audioTracks,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.timelineStartMs },
                                    endOf = { it.timelineStartMs + it.trimmedDurationMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val audioStartDrag = remember(audio.id, state, pxPerMs) {
                            // The left edge trims the start and keeps the end where it is (as video clips do).
                            EdgeDrag(
                                onStart = {
                                    val a = currentAudioState.value
                                    state.selectAudio(a.id)
                                    audioScratch.startTrimMs = a.startTrimMs
                                    audioScratch.fixedRightMs = a.timelineStartMs + a.trimmedDurationMs
                                },
                                onDrag = { dragAmount ->
                                    val a = currentAudioState.value
                                    val deltaMs = (dragAmount / pxPerMs).toLong()
                                    // Not past the start of the timeline: the end stays put.
                                    val minStart = (a.endTrimMs - audioScratch.fixedRightMs).coerceAtLeast(0L)
                                    val maxStart = (a.endTrimMs - 150L).coerceAtLeast(minStart)
                                    audioScratch.startTrimMs = (audioScratch.startTrimMs + deltaMs).coerceIn(minStart, maxStart)
                                    val newTimelineStart = (audioScratch.fixedRightMs - (a.endTrimMs - audioScratch.startTrimMs)).coerceAtLeast(0L)
                                    state.updateAudioDuration(a.id, audioScratch.startTrimMs, a.endTrimMs, newTimelineStart)
                                },
                                // The gesture is over: the next one is a new undo step and starts from where the item is.
                                onEnd = { state.endGesture() },
                            )
                        }
                        val audioEndDrag = remember(audio.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = {
                                    val a = currentAudioState.value
                                    state.selectAudio(a.id)
                                    audioScratch.endTrimMs = a.endTrimMs
                                },
                                onDrag = { dragAmount ->
                                    val a = currentAudioState.value
                                    val deltaMs = (dragAmount / pxPerMs).toLong()
                                    val minEnd = (a.startTrimMs + 150L).coerceAtMost(a.sourceDurationMs)
                                    audioScratch.endTrimMs = (audioScratch.endTrimMs + deltaMs).coerceIn(minEnd, maxOf(minEnd, a.sourceDurationMs))
                                    state.updateAudioDuration(a.id, a.startTrimMs, audioScratch.endTrimMs)
                                },
                                onEnd = { state.endGesture() },
                            )
                        }
                        EdgeHandles(
                            itemId = audio.id,
                            pxPerMs = pxPerMs,
                            leftDp = audioLeftDp,
                            widthDp = audioWidthDp,
                            selected = isSelected,
                            color = accent,
                            innerWidth = 7.dp,
                            startRoom = audioStartRoom,
                            endRoom = audioEndRoom,
                            startDrag = audioStartDrag,
                            endDrag = audioEndDrag,
                        )
                    }
                }

                // 4. Track T1: Text & Subtitles (height 24dp, offset 120dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 120.dp)
                        .height(24.dp),
                ) {
                    project.textOverlays.forEach { textOverlay ->
                        val isSelected = project.selectedTextId == textOverlay.id
                        val durMs = (textOverlay.endTimelineMs - textOverlay.startTimelineMs).coerceAtLeast(300L)
                        val overlayWidthPx = (durMs * pxPerMs).coerceAtLeast(36f)
                        val overlayWidthDp = with(density) { overlayWidthPx.toDp() }
                        val startOffsetPx = textOverlay.startTimelineMs * pxPerMs
                        val startOffsetDp = startMarginDp + with(density) { startOffsetPx.toDp() }

                        Row(
                            modifier = Modifier
                                .offset(x = startOffsetDp)
                                .width(overlayWidthDp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(textTrackBg)
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                    color = if (isSelected) textTrackFg else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .pointerInput(textOverlay.id) {
                                    detectTapGestures { state.selectText(textOverlay.id) }
                                }
                                .pointerInput(textOverlay.id, pxPerMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { state.selectText(textOverlay.id) },
                                        // The gesture is over: the next one is a new undo step and starts from where the item is.
                                        onDragEnd = { state.endGesture() },
                                        onDragCancel = { state.endGesture() },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                        state.moveTextTimeline(textOverlay.id, deltaMs)
                                    }
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = textTrackFg, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                textOverlay.text,
                                color = textTrackFg,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        val textStartRoom = if (isSelected) {
                            EdgeRoom(
                                canGrow = textOverlay.startTimelineMs > 0L,
                                roomPx = roomBeforeItems(
                                    edgeMs = textOverlay.startTimelineMs,
                                    selfId = textOverlay.id,
                                    items = project.textOverlays,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.startTimelineMs },
                                    endOf = { it.endTimelineMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val textEndRoom = if (isSelected) {
                            EdgeRoom(
                                canGrow = true,
                                roomPx = roomAfterItems(
                                    edgeMs = textOverlay.endTimelineMs,
                                    selfId = textOverlay.id,
                                    items = project.textOverlays,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.startTimelineMs },
                                    endOf = { it.endTimelineMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val textStartDrag = remember(textOverlay.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = { state.selectText(textOverlay.id) },
                                onDrag = { dragAmount -> state.updateTextStart(textOverlay.id, (dragAmount / pxPerMs).toLong()) },
                                // The gesture is over: the next one is a new undo step and starts from where the item is.
                                onEnd = { state.endGesture() },
                            )
                        }
                        val textEndDrag = remember(textOverlay.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = { state.selectText(textOverlay.id) },
                                onDrag = { dragAmount -> state.updateTextEnd(textOverlay.id, (dragAmount / pxPerMs).toLong()) },
                                onEnd = { state.endGesture() },
                            )
                        }
                        EdgeHandles(
                            itemId = textOverlay.id,
                            pxPerMs = pxPerMs,
                            leftDp = startOffsetDp,
                            widthDp = overlayWidthDp,
                            selected = isSelected,
                            color = accent,
                            innerWidth = 7.dp,
                            // A text has no source length: it grows until the start of the timeline.
                            startRoom = textStartRoom,
                            endRoom = textEndRoom,
                            startDrag = textStartDrag,
                            endDrag = textEndDrag,
                        )
                    }
                }

                // 5. Track S1: Stickers & Images (height 24dp, offset 146dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 146.dp)
                        .height(24.dp),
                ) {
                    project.imageOverlays.forEach { imageOverlay ->
                        val isSelected = project.selectedImageId == imageOverlay.id
                        val durMs = (imageOverlay.endTimelineMs - imageOverlay.startTimelineMs).coerceAtLeast(300L)
                        val overlayWidthPx = (durMs * pxPerMs).coerceAtLeast(36f)
                        val overlayWidthDp = with(density) { overlayWidthPx.toDp() }
                        val startOffsetPx = imageOverlay.startTimelineMs * pxPerMs
                        val startOffsetDp = startMarginDp + with(density) { startOffsetPx.toDp() }

                        Row(
                            modifier = Modifier
                                .offset(x = startOffsetDp)
                                .width(overlayWidthDp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.tertiaryContainer)
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                    color = if (isSelected) colors.onTertiaryContainer else Color.Transparent,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .pointerInput(imageOverlay.id) {
                                    detectTapGestures { state.selectImage(imageOverlay.id) }
                                }
                                .pointerInput(imageOverlay.id, pxPerMs) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { state.selectImage(imageOverlay.id) },
                                        // The gesture is over: the next one is a new undo step and starts from where the item is.
                                        onDragEnd = { state.endGesture() },
                                        onDragCancel = { state.endGesture() },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                        state.moveImageTimeline(imageOverlay.id, deltaMs)
                                    }
                                }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = colors.onTertiaryContainer, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.video_editor_track_sticker),
                                color = colors.onTertiaryContainer,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        val imageStartRoom = if (isSelected) {
                            EdgeRoom(
                                canGrow = imageOverlay.startTimelineMs > 0L,
                                roomPx = roomBeforeItems(
                                    edgeMs = imageOverlay.startTimelineMs,
                                    selfId = imageOverlay.id,
                                    items = project.imageOverlays,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.startTimelineMs },
                                    endOf = { it.endTimelineMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val imageEndRoom = if (isSelected) {
                            EdgeRoom(
                                canGrow = true,
                                roomPx = roomAfterItems(
                                    edgeMs = imageOverlay.endTimelineMs,
                                    selfId = imageOverlay.id,
                                    items = project.imageOverlays,
                                    pxPerMs = pxPerMs,
                                    idOf = { it.id },
                                    startOf = { it.startTimelineMs },
                                    endOf = { it.endTimelineMs },
                                ),
                            )
                        } else {
                            EmptyEdgeRoom
                        }
                        val imageStartDrag = remember(imageOverlay.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = { state.selectImage(imageOverlay.id) },
                                onDrag = { dragAmount -> state.updateImageStart(imageOverlay.id, (dragAmount / pxPerMs).toLong()) },
                                // The gesture is over: the next one is a new undo step and starts from where the item is.
                                onEnd = { state.endGesture() },
                            )
                        }
                        val imageEndDrag = remember(imageOverlay.id, state, pxPerMs) {
                            EdgeDrag(
                                onStart = { state.selectImage(imageOverlay.id) },
                                onDrag = { dragAmount -> state.updateImageEnd(imageOverlay.id, (dragAmount / pxPerMs).toLong()) },
                                onEnd = { state.endGesture() },
                            )
                        }
                        EdgeHandles(
                            itemId = imageOverlay.id,
                            pxPerMs = pxPerMs,
                            leftDp = startOffsetDp,
                            widthDp = overlayWidthDp,
                            selected = isSelected,
                            color = accent,
                            innerWidth = 7.dp,
                            // A sticker has no source length: it grows until the start of the timeline.
                            startRoom = imageStartRoom,
                            endRoom = imageEndRoom,
                            startDrag = imageStartDrag,
                            endDrag = imageEndDrag,
                        )
                    }
                }

                // 6. Crisp Playhead (error accent line with inverted triangle thumb)
                val playheadColor = colors.error
                val startMarginPx = with(density) { startMarginDp.toPx() }
                val halfThumbPx = with(density) { 20.dp.toPx() }

                Box(
                    modifier = Modifier
                        .offset {
                            val playheadOffsetPx = state.playheadMs * pxPerMs
                            IntOffset((startMarginPx + playheadOffsetPx - halfThumbPx).roundToInt(), 0)
                        }
                        .width(40.dp)
                        .fillMaxHeight()
                        .zIndex(100f),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    // Non-interactive vertical playhead line (leaves tracks below clickable)
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(playheadColor),
                    )

                    // Interactive thumb hitbox restricted to the ruler area (40dp x 28dp)
                    Box(
                        modifier = Modifier
                            .size(40.dp, 28.dp)
                            .pointerInput(state) {
                                var dragActive = false
                                try {
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            dragActive = true
                                            state.isScrubbing = true
                                        },
                                        onDragEnd = {
                                            dragActive = false
                                            state.isScrubbing = false
                                        },
                                        onDragCancel = {
                                            dragActive = false
                                            state.isScrubbing = false
                                        },
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val deltaMs = (dragAmount / currentPxPerMs).toLong()
                                        state.playheadMs = (state.playheadMs + deltaMs).coerceIn(0L, currentTotalDurationMs)
                                    }
                                } finally {
                                    if (dragActive) {
                                        state.isScrubbing = false
                                    }
                                }
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        // Inverted Triangle Thumb Marker
                        val thumbPath = remember { Path() }
                        Canvas(modifier = Modifier.size(14.dp, 11.dp)) {
                            thumbPath.rewind()
                            thumbPath.moveTo(0f, 0f)
                            thumbPath.lineTo(size.width, 0f)
                            thumbPath.lineTo(size.width / 2f, size.height)
                            thumbPath.close()
                            drawPath(thumbPath, playheadColor)
                        }
                    }
                }
            }
            }
        }
    }
}

private class TrimDragScratch {
    var startTrimMs: Long = 0L
    var endTrimMs: Long = 0L
    var fixedRightMs: Long = 0L
    var prevEndMs: Long = 0L
}

@Composable
private fun TimelineRuler(
    state: VideoEditorStateHolder,
    totalDurationMs: Long,
    scale: Float,
    pxPerMs: Float,
    startMarginPx: Float,
    backgroundColor: Color,
    tickMajorColor: Color,
    tickMinorColor: Color,
) {
    val currentTotalDurationMs by rememberUpdatedState(totalDurationMs)
    val currentPxPerMs by rememberUpdatedState(pxPerMs)
    val currentStartMarginPx by rememberUpdatedState(startMarginPx)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .background(backgroundColor)
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    state.isScrubbing = true
                    try {
                        fun scrubTo(x: Float) {
                            val clickedMs = ((x - currentStartMarginPx) / currentPxPerMs)
                                .toLong()
                                .coerceIn(0L, currentTotalDurationMs)
                            state.playheadMs = clickedMs
                        }
                        scrubTo(down.position.x)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            scrubTo(change.position.x)
                        }
                    } finally {
                        state.isScrubbing = false
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val secStep = when {
                scale > 2.0f -> 1L
                scale > 0.8f -> 2L
                scale > 0.1f -> 5L
                // Hours of video squeezed below the old minimum zoom: a tick a minute.
                else -> 60L
            }
            val majorTickHeight = size.height * 0.45f
            val minorTickHeight = size.height * 0.25f
            val strokeMajor = 1.dp.toPx()
            val strokeMinor = 0.8.dp.toPx()

            var curSec = 0L
            while (true) {
                val x = startMarginPx + (curSec * 1000L * pxPerMs)
                if (x > size.width) break

                // Major tick
                drawLine(
                    color = tickMajorColor,
                    start = Offset(x, size.height - majorTickHeight),
                    end = Offset(x, size.height),
                    strokeWidth = strokeMajor,
                )
                // Minor tick (half step)
                val halfX = startMarginPx + (curSec * 1000L + (secStep * 500L)) * pxPerMs
                if (halfX <= size.width) {
                    drawLine(
                        color = tickMinorColor,
                        start = Offset(halfX, size.height - minorTickHeight),
                        end = Offset(halfX, size.height),
                        strokeWidth = strokeMinor,
                    )
                }
                curSec += secStep
            }
        }
    }
}

/** Its own composable: the time changes every playback frame and only this text redraws. */
@Composable
private fun PlayheadTimecode(state: VideoEditorStateHolder, totalDurationMs: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = formatDurationMs(state.playheadMs),
            style = MaterialTheme.typography.labelLarge.tabular(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = " / ${formatDurationMs(totalDurationMs)}",
            style = MaterialTheme.typography.labelMedium.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun StringBuilder.appendTwoDigits(value: Long) {
    if (value in 0L..99L) {
        val v = value.toInt()
        append(('0'.code + v / 10).toChar())
        append(('0'.code + v % 10).toChar())
    } else {
        append(value)
    }
}

fun formatDurationMs(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val millis = (clamped % 1000L) / 10L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val hours = minutes / 60L
    val remMinutes = minutes % 60L
    return buildString(if (hours > 0L) 11 else 8) {
        if (hours > 0L) {
            appendTwoDigits(hours)
            append(':')
            appendTwoDigits(remMinutes)
        } else {
            appendTwoDigits(minutes)
        }
        append(':')
        appendTwoDigits(seconds)
        append('.')
        appendTwoDigits(millis)
    }
}

/**
 * Timeline zoom limits. The track is [PX_PER_SECOND] x zoom wide, and Compose can't lay out
 * anything wider than about 262 000 px: a long video at a high zoom crashed the editor. The track
 * now stays under [MAX_TRACK_PX]; a very long timeline may zoom out below [MIN] to fit.
 */
internal object TimelineZoom {
    const val MIN = 0.4f
    const val MAX = 4.0f
    const val PX_PER_SECOND = 50f
    const val MAX_TRACK_PX = 200_000f

    /** The highest zoom [durationMs] of timeline can take. */
    fun maxFor(durationMs: Long): Float =
        minOf(MAX, MAX_TRACK_PX / (PX_PER_SECOND * durationMs.coerceAtLeast(1L) / 1000f))

    fun range(durationMs: Long): ClosedFloatingPointRange<Float> {
        val max = maxFor(durationMs)
        return minOf(MIN, max)..max
    }

    /** [scale] as chosen, within what [durationMs] allows. */
    fun effective(scale: Float, durationMs: Long): Float = scale.coerceIn(range(durationMs))
}
