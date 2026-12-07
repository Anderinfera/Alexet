package dev.ander.alexet.ui.gallery

import androidx.compose.runtime.DisposableEffect
import android.os.SystemClock
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.components.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import dev.ander.alexet.R
import dev.ander.alexet.data.ActiveDownload
import dev.ander.alexet.data.AlbumIds
import dev.ander.alexet.data.DownloadTracker
import dev.ander.alexet.data.FolderScrollPos
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.data.SortField
import dev.ander.alexet.ui.components.LocalFolderThumbEpoch
import dev.ander.alexet.ui.components.SquareThumbnail
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular

/** Outer padding of the media grid, shared with AiResultsLayer so Nexus lines stay pixel-aligned. */
internal val MediaGridOuterPadding = 4.dp
private val RestTileShape = RoundedCornerShape(AlexetDesignTokens.MediaTileCorner)
private val SelectedTileShape = RoundedCornerShape(12.dp)
// Preallocated 0.5dp-stepped shapes from 4dp to 12dp so selection animations allocate zero shapes per frame.
private val SelectedTransitionShapes = Array(17) { i -> RoundedCornerShape((4f + i * 0.5f).dp) }

private val MediaTileSelectSpring = spring<Float>(
    stiffness = Spring.StiffnessMediumLow,
    dampingRatio = Spring.DampingRatioMediumBouncy,
)
private val MediaTilePlacementSpring = spring<IntOffset>(
    stiffness = 180f,
    dampingRatio = 0.92f,
)
private val MediaTileCheckEnter = scaleIn(
    animationSpec = MediaTileSelectSpring,
    initialScale = 0.4f,
) + fadeIn(tween(150))
private val MediaTileCheckExit = scaleOut(
    animationSpec = tween(100),
    targetScale = 0.4f,
) + fadeOut(tween(100))
private val DownloadOverlayEnter = fadeIn(tween(180)) + scaleIn(
    animationSpec = MediaTileSelectSpring,
    initialScale = 0.92f,
)
private val DownloadOverlayExit = fadeOut(tween(140)) + scaleOut(
    animationSpec = tween(140),
    targetScale = 0.92f,
)

private class MediaListSnapshot(
    val safeMedia: List<GalleryMedia>,
    val mediaIds: Set<Long>,
    val orderedIds: List<Long>,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaTiles(
    media: List<GalleryMedia>,
    columns: Int,
    selectedIds: List<Long>,
    dimmed: Boolean,
    twoFingerDragEnabled: Boolean,
    onOpen: (GalleryMedia) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onTwoFingerStart: (Offset) -> Unit,
    onTwoFingerDrag: (Offset) -> Unit,
    onTwoFingerEnd: () -> Unit,
    modifier: Modifier = Modifier,
    albumId: Long = AlbumIds.NONE,
    initialScrollPos: FolderScrollPos? = null,
    onScrollPosChanged: ((Int, Int) -> Unit)? = null,
    onPlayVideo: (GalleryMedia) -> Unit = {},
    showFileNames: Boolean = false,
    hiddenIds: Set<Long> = emptySet(),
    onMarqueeSelect: (List<Long>) -> Unit = {},
    onTransientCountChange: (Int?) -> Unit = {},
    marqueeEnabled: Boolean = true,
    linearMarquee: Boolean = false,
    videoDoubleClickToGallery: Boolean = false,
    emptyMessage: String = stringResource(R.string.no_media),
    isLoading: Boolean = false,
    contentOrderMode: Boolean = false,
    onContentOrderMove: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState? = null,
    /** Drawn under the grid / over it, in the grid's coordinates (AI effects). */
    gridUnderlay: (@Composable androidx.compose.foundation.layout.BoxScope.(androidx.compose.foundation.lazy.grid.LazyGridState) -> Unit)? = null,
    gridOverlay: (@Composable androidx.compose.foundation.layout.BoxScope.(androidx.compose.foundation.lazy.grid.LazyGridState) -> Unit)? = null,
    scrollerOnRight: Boolean = false,
    scrollerEnabled: Boolean = true,
    scrollerSmooth: Boolean = true,
    isSecureFolder: Boolean = false,
    onDecryptFolderPermanently: (() -> Unit)? = null,
    forceScrollToTopOnNewContent: Boolean = false,
    /** Sort key shown in the scroller bubble; null = no bubble (random or custom order, search). */
    scrollLabelField: SortField? = null,
) {
    val activeDownloads = LocalActiveDownloads.current
    // Single pass: dedupe only if needed (zero list copy in the common case) + collect id set and ordered ids.
    val listSnapshot = remember(media) {
        val seen = HashSet<Long>((media.size * 4) / 3 + 1)
        val ids = ArrayList<Long>(media.size)
        var deduped: ArrayList<GalleryMedia>? = null
        for (i in media.indices) {
            val item = media[i]
            if (seen.add(item.id)) {
                ids.add(item.id)
                deduped?.add(item)
            } else if (deduped == null) {
                deduped = ArrayList<GalleryMedia>(media.size).apply {
                    for (j in 0 until i) add(media[j])
                }
            }
        }
        MediaListSnapshot(deduped ?: media, seen, ids)
    }
    val safeMedia = listSnapshot.safeMedia
    val scrollDateFormat = remember {
        val locale = java.util.Locale.getDefault()
        java.text.SimpleDateFormat(
            android.text.format.DateFormat.getBestDateTimePattern(locale, "dMMMyyyy"),
            locale,
        )
    }
    // Live selection during marquee stays local so we do not thrash ViewModel/uiState every move.
    // On regular taps we read `selectedIds` directly (no extra LaunchedEffect recomposition).
    var marqueeActive by remember { mutableStateOf(false) }
    var liveSelectedIds by remember { mutableStateOf(selectedIds) }
    var pendingMarqueeIds by remember { mutableStateOf<List<Long>?>(null) }
    if (pendingMarqueeIds != null && !marqueeActive) {
        LaunchedEffect(selectedIds) { pendingMarqueeIds = null }
    }
    val effectiveSelectedIds = if (marqueeActive) liveSelectedIds else (pendingMarqueeIds ?: selectedIds)
    val selectedIdSet = remember(effectiveSelectedIds) { effectiveSelectedIds.toSet() }
    // Tiles read the set through this State: captured as a value, every selection change
    // recomposed every visible tile.
    val selSet = rememberUpdatedState(selectedIdSet)
    if (safeMedia.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            if (isSecureFolder && onDecryptFolderPermanently != null) {
                SecureFolderBanner(onDecryptFolderPermanently = onDecryptFolderPermanently)
            }
            Box(Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                if (isLoading && LocalLightMode.current) {
                    // Light mode: a plain spinner instead of the morphing shapes.
                    androidx.compose.material3.CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                } else if (isLoading) {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                } else if (emptyMessage.isNotBlank()) {
                    val emptyIcon = when (albumId) {
                        AlbumIds.FAVORITES -> Icons.Rounded.StarOutline
                        AlbumIds.TRASH -> Icons.Rounded.DeleteOutline
                        else -> Icons.Rounded.PhotoLibrary
                    }
                    GalleryEmptyState(
                        icon = emptyIcon,
                        title = emptyMessage,
                    )
                }
            }
        }
        return
    }

    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val itemBounds = remember { TileBounds() }
    val mediaIds = listSnapshot.mediaIds
    val orderedIds = listSnapshot.orderedIds
    // Order numbers are shown only while reordering.
    val orderIndexById = remember(orderedIds, contentOrderMode) {
        if (contentOrderMode) {
            orderedIds.withIndex().associate { it.value to (it.index + 1) }
        } else {
            emptyMap<Long, Int>()
        }
    }
    val haptic = LocalHapticFeedback.current
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragFromIndex by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var dragGrabLocal by remember { mutableStateOf(Offset.Zero) }
    var dragFingerWindow by remember { mutableStateOf(Offset.Zero) }
    var dragItemWidthPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var lastOrderSwapUptime by remember { mutableLongStateOf(0L) }
    var gridHostCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val density = LocalDensity.current
    SideEffect { itemBounds.retainAll(mediaIds) }
    val start = rememberUpdatedState(onTwoFingerStart)
    val drag = rememberUpdatedState(onTwoFingerDrag)
    val end = rememberUpdatedState(onTwoFingerEnd)
    val selectedState = rememberUpdatedState(selectedIds)
    val mediaIdsState = rememberUpdatedState(mediaIds)
    val playVideo = rememberUpdatedState(onPlayVideo)
    val openItem = rememberUpdatedState(onOpen)
    val toggle = rememberUpdatedState(onToggleSelect)
    val orderedIdsState = rememberUpdatedState(orderedIds)
    val onContentOrderMoveState = rememberUpdatedState(onContentOrderMove)
    val dragFromIndexRef = remember { mutableIntStateOf(-1) }
    // Single tap on a video waits this long for a second one when double tap opens the in-app player.
    val tapScope = rememberCoroutineScope()
    var pendingVideoTap by remember { mutableStateOf<Job?>(null) }
    var pendingVideoTapId by remember { mutableLongStateOf(0L) }
    LaunchedEffect(videoDoubleClickToGallery, selectedIdSet.isEmpty()) {
        if (!videoDoubleClickToGallery || selectedIdSet.isNotEmpty()) pendingVideoTap?.cancel()
    }
    // Two fingers down on a pane holding the selection: the grid does not scroll under them.
    var twoFingerDragActive by remember { mutableStateOf(false) }
    val defaultGridState = androidx.compose.runtime.saveable.rememberSaveable(
        albumId.toString(),
        saver = androidx.compose.foundation.lazy.grid.LazyGridState.Saver,
    ) {
        androidx.compose.foundation.lazy.grid.LazyGridState(
            firstVisibleItemIndex = initialScrollPos?.index ?: 0,
            firstVisibleItemScrollOffset = initialScrollPos?.offset ?: 0,
        )
    }
    val gridState = gridState ?: defaultGridState

    var initialScrollRestored by remember(albumId) {
        mutableStateOf(gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0)
    }
    LaunchedEffect(albumId, initialScrollPos, safeMedia.isNotEmpty()) {
        if (!initialScrollRestored && initialScrollPos != null && safeMedia.isNotEmpty()) {
            if (initialScrollPos.index > 0 || initialScrollPos.offset > 0) {
                val targetIndex = initialScrollPos.index.coerceAtMost((safeMedia.size - 1).coerceAtLeast(0))
                gridState.scrollToItem(targetIndex, initialScrollPos.offset)
            }
            // Also for a folder saved at the top: otherwise every later saved position (written
            // while the user scrolls) restarted this and jerked the list back.
            initialScrollRestored = true
        }
    }

    var userScrolledAwayFromTop by remember(albumId) {
        mutableStateOf(
            FolderTopScrollReducer.initialAwayState(
                gridIndex = gridState.firstVisibleItemIndex,
                gridOffset = gridState.firstVisibleItemScrollOffset,
                initialIndex = initialScrollPos?.index ?: 0,
                initialOffset = initialScrollPos?.offset ?: 0,
            )
        )
    }

    var isScrollerDragging by remember(albumId) { mutableStateOf(false) }

    LaunchedEffect(gridState, albumId, forceScrollToTopOnNewContent) {
        snapshotFlow {
            val inProgress = gridState.isScrollInProgress || marqueeActive || (draggingId != null) || isScrollerDragging
            val isAway = gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0
            (if (isAway) 1 else 0) or (if (inProgress) 2 else 0)
        }.collect { flags ->
            val isAway = (flags and 1) != 0
            val inProgress = (flags and 2) != 0
            val syntheticIndex = if (isAway) 1 else 0
            val event = if (inProgress) {
                FolderTopScrollEvent.ScrollInProgress(syntheticIndex, 0)
            } else {
                FolderTopScrollEvent.ScrollIdle(syntheticIndex, 0)
            }
            val (nextState, action) = FolderTopScrollReducer.reduce(
                currentState = FolderTopScrollState(userScrolledAwayFromTop),
                event = event,
                forceScrollToTopOnNewContent = forceScrollToTopOnNewContent,
            )
            userScrolledAwayFromTop = nextState.userScrolledAwayFromTop
            if (action is FolderTopScrollAction.ScrollToTop && !marqueeActive && draggingId == null && !isScrollerDragging) {
                gridState.scrollToItem(0, 0)
            }
        }
    }

    var previousFirstMediaId by remember(albumId) { mutableStateOf<Long?>(null) }
    var previousMediaIdsSet by remember(albumId) { mutableStateOf<Set<Long>?>(null) }
    // New files asked for the top: done once the grid is still. A scroll call while it was
    // moving (a fling, the finger on it) was refused without a word, and the new files already
    // counted as seen, so the folder stayed where it was.
    var pendingTopScroll by remember(albumId) { mutableStateOf(false) }
    LaunchedEffect(userScrolledAwayFromTop, forceScrollToTopOnNewContent) {
        if (userScrolledAwayFromTop && !forceScrollToTopOnNewContent) {
            pendingTopScroll = false
        }
    }
    LaunchedEffect(gridState, albumId) {
        snapshotFlow {
            pendingTopScroll && !gridState.isScrollInProgress && !marqueeActive && draggingId == null && !isScrollerDragging
        }.collect { ready ->
            if (ready) {
                pendingTopScroll = false
                // Applied at the next layout, whatever item the keyed grid would hold in place.
                gridState.requestScrollToItem(0, 0)
            }
        }
    }

    LaunchedEffect(albumId, safeMedia, forceScrollToTopOnNewContent, contentOrderMode) {
        val currentFirstId = safeMedia.firstOrNull()?.id
        val currentIds = mediaIds
        val prevSet = previousMediaIdsSet

        if (contentOrderMode) {
            previousFirstMediaId = currentFirstId
            previousMediaIdsSet = currentIds
            pendingTopScroll = false
            return@LaunchedEffect
        }

        val hasNewFiles = if (prevSet == null) {
            false
        } else if (currentFirstId != null && currentFirstId !in prevSet) {
            true
        } else if (currentIds.size > 256) {
            withContext(Dispatchers.Default) { currentIds.any { it !in prevSet } }
        } else {
            currentIds.any { it !in prevSet }
        }
        previousFirstMediaId = currentFirstId
        previousMediaIdsSet = currentIds

        if (hasNewFiles) {
            val (nextState, action) = FolderTopScrollReducer.reduce(
                currentState = FolderTopScrollState(userScrolledAwayFromTop),
                event = FolderTopScrollEvent.NewContentArrived(hasNewFiles = true),
                forceScrollToTopOnNewContent = forceScrollToTopOnNewContent,
            )
            userScrolledAwayFromTop = nextState.userScrolledAwayFromTop
            if (action is FolderTopScrollAction.ScrollToTop) {
                pendingTopScroll = true
            }
        }
    }

    if (onScrollPosChanged != null && albumId != AlbumIds.NONE) {
        val scrollCallback by rememberUpdatedState(onScrollPosChanged)
        LaunchedEffect(gridState, albumId) {
            // Save scroll position when scroll settles instead of locking 120 times/sec during fling.
            snapshotFlow {
                if (!gridState.isScrollInProgress) {
                    gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
                } else {
                    null
                }
            }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { (index, offset) ->
                    scrollCallback(index, offset)
                }
        }
        DisposableEffect(gridState, albumId) {
            onDispose {
                scrollCallback(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
            }
        }
    }

    // While reordering: edge auto-scroll + keep gap under finger even when held still.
    LaunchedEffect(draggingId) {
        if (draggingId == null) return@LaunchedEffect
        val edgePx = with(density) { 72.dp.toPx() }
        val maxSpeed = with(density) { 34.dp.toPx() }
        var lastFrameNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            val dtScale = if (lastFrameNanos > 0L) {
                ((frameNanos - lastFrameNanos) / 16_666_667f).coerceIn(0.25f, 3f)
            } else {
                1f
            }
            lastFrameNanos = frameNanos
            val id = draggingId ?: break
            val host = gridHostCoords
            if (host != null && host.isAttached) {
                val local = host.windowToLocal(dragFingerWindow)
                val h = host.size.height.toFloat()
                val scrollDelta = when {
                    local.y < edgePx -> {
                        val t = ((edgePx - local.y) / edgePx).coerceIn(0f, 1f)
                        -maxSpeed * t * t * dtScale
                    }
                    local.y > h - edgePx -> {
                        val t = ((local.y - (h - edgePx)) / edgePx).coerceIn(0f, 1f)
                        maxSpeed * t * t * dtScale
                    }
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    if (scrollDelta > 0f) {
                        userScrolledAwayFromTop = true
                    }
                    gridState.dispatchRawDelta(scrollDelta)
                }
            }
            // Move gap toward finger — at most one row (±columns) per frame so a
            // bad hit-test cannot throw the item across the whole folder.
            val from = dragFromIndexRef.intValue
            if (from < 0) continue
            val bounds = itemBounds.inWindow()
            val target = bounds.entries
                .filter { (bid, _) -> bid != id }
                .minByOrNull { (_, rect) ->
                    val cx = (rect.left + rect.right) / 2f
                    val cy = (rect.top + rect.bottom) / 2f
                    val ddx = dragFingerWindow.x - cx
                    val ddy = dragFingerWindow.y - cy
                    ddx * ddx + ddy * ddy
                } ?: continue
            val toRect = target.value
            val toCx = (toRect.left + toRect.right) / 2f
            val toCy = (toRect.top + toRect.bottom) / 2f
            val ddx = dragFingerWindow.x - toCx
            val ddy = dragFingerWindow.y - toCy
            val distSq = ddx * ddx + ddy * ddy
            val reach = maxOf(toRect.width, toRect.height) * 0.72f
            if (distSq > reach * reach) continue
            val toIndex = orderedIdsState.value.indexOf(target.key)
            if (toIndex < 0 || toIndex == from) continue
            val cols = columns.coerceAtLeast(1)
            val indexDelta = kotlin.math.abs(toIndex - from)
            val adjacent = indexDelta == 1 || indexDelta == cols
            val slot = bounds[id]
            if (adjacent && slot != null) {
                val fromCx = (slot.left + slot.right) / 2f
                val fromCy = (slot.top + slot.bottom) / 2f
                val gate = 0.22f
                val gateX = fromCx + (toCx - fromCx) * gate
                val gateY = fromCy + (toCy - fromCy) * gate
                val horizontal = kotlin.math.abs(toCx - fromCx) >= kotlin.math.abs(toCy - fromCy)
                val crossed = if (horizontal) {
                    if (toCx >= fromCx) dragFingerWindow.x >= gateX else dragFingerWindow.x <= gateX
                } else {
                    if (toCy >= fromCy) dragFingerWindow.y >= gateY else dragFingerWindow.y <= gateY
                }
                if (!crossed) continue
            } else {
                val tight = minOf(toRect.width, toRect.height) * 0.45f
                if (!toRect.contains(dragFingerWindow) && distSq > tight * tight) continue
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastOrderSwapUptime < 32L) continue
            val step = indexDelta.coerceAtMost(cols)
            val dir = if (toIndex > from) 1 else -1
            val stepTo = from + dir * step
            if (stepTo == from) continue
            onContentOrderMoveState.value(from, stepTo)
            dragFromIndexRef.intValue = stepTo
            dragFromIndex = stepTo
            lastOrderSwapUptime = now
        }
    }
    MarqueeBox(
        enabled = marqueeEnabled && !contentOrderMode,
        // Paused while the fast-scroll thumb or two-finger drag is active.
        suspended = isScrollerDragging || twoFingerDragActive,
        itemBoundsInWindow = itemBounds,
        selectedIds = effectiveSelectedIds,
        orderedIds = orderedIds,
        linear = linearMarquee,
        onSelectIds = { ids ->
            val list = ids.toList()
            liveSelectedIds = list
            onTransientCountChange(list.size)
        },
        onSelectingChange = { active ->
            if (active) {
                liveSelectedIds = selectedIds
                pendingMarqueeIds = null
                marqueeActive = true
                onTransientCountChange(selectedIds.size)
            } else {
                marqueeActive = false
                pendingMarqueeIds = liveSelectedIds
                onTransientCountChange(null)
                onMarqueeSelect(liveSelectedIds)
            }
        },
        onAutoScroll = { delta ->
            if (delta > 0f) {
                userScrolledAwayFromTop = true
            }
            gridState.dispatchRawDelta(delta)
        },
        modifier = modifier
            .onGloballyPositioned { coords = it }
            .then(
                if (twoFingerDragEnabled) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            // Initial pass: the grid below sees these touches only after they are consumed here.
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            // Drag only from the pane that holds part of the selection;
                            // two fingers elsewhere must stay a plain scroll.
                            val paneIds = mediaIdsState.value
                            if (selectedState.value.none { it in paneIds }) return@awaitEachGesture
                            var started = false
                            var ended = false
                            var anchor: Offset? = null
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val changes = event.changes
                                    var pressedCount = 0
                                    var sumX = 0f
                                    var sumY = 0f
                                    var bottomPos = Offset.Zero
                                    var maxY = Float.NEGATIVE_INFINITY
                                    for (i in changes.indices) {
                                        val c = changes[i]
                                        if (c.pressed) {
                                            pressedCount++
                                            val p = c.position
                                            sumX += p.x
                                            sumY += p.y
                                            if (p.y > maxY) {
                                                maxY = p.y
                                                bottomPos = p
                                            }
                                        }
                                    }
                                    if (pressedCount >= 2) {
                                        if (!twoFingerDragActive) {
                                            twoFingerDragActive = true
                                            tapScope.launch { gridState.stopScroll() }
                                        }
                                        for (i in changes.indices) {
                                            val c = changes[i]
                                            if (c.pressed) c.consume()
                                        }
                                        if (!started) {
                                            // A still two-finger touch must not move files: wait for real movement.
                                            val centroid = Offset(sumX / pressedCount, sumY / pressedCount)
                                            val origin = anchor
                                            if (origin == null) {
                                                anchor = centroid
                                                continue
                                            }
                                            if ((centroid - origin).getDistance() <= viewConfiguration.touchSlop) continue
                                        }
                                        val window = coords?.takeIf { it.isAttached }?.localToWindow(bottomPos) ?: bottomPos
                                        if (!started) {
                                            started = true
                                            start.value(window)
                                        } else {
                                            drag.value(window)
                                        }
                                    } else if (!started && pressedCount == 1) {
                                        anchor = null
                                    } else if (started) {
                                        ended = true
                                        end.value()
                                        break
                                    } else if (pressedCount == 0) {
                                        break
                                    }
                                }
                            } finally {
                                twoFingerDragActive = false
                                if (started && !ended) {
                                    ended = true
                                    end.value()
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isSecureFolder && onDecryptFolderPermanently != null) {
                SecureFolderBanner(onDecryptFolderPermanently = onDecryptFolderPermanently)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onGloballyPositioned { gridHostCoords = it }
                    .then(
                        if (!contentOrderMode) {
                            Modifier
                        } else {
                            // Gesture on the grid host — NOT on Lazy items. Item-level
                            // pointerInput is cancelled when a fast reorder/scroll disposes
                            // the item ("throws" / auto-drops the drag).
                            Modifier.pointerInput(columns) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val pointerId = down.id
                                    var origin = down.position
                                    val slop = viewConfiguration.touchSlop
                                    val timeout = viewConfiguration.longPressTimeoutMillis
                                    val aborted = withTimeoutOrNull(timeout) {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == pointerId }
                                                ?: return@withTimeoutOrNull true
                                            if (!change.pressed) return@withTimeoutOrNull true
                                            if ((change.position - origin).getDistance() > slop) {
                                                return@withTimeoutOrNull true
                                            }
                                        }
                                    }
                                    if (aborted == true) return@awaitEachGesture
                                    val host = gridHostCoords?.takeIf { it.isAttached } ?: return@awaitEachGesture
                                    val originWindow = host.localToWindow(origin)
                                    val bounds = itemBounds.inWindow()
                                    val hit = bounds.entries.firstOrNull { (_, rect) ->
                                        rect.contains(originWindow)
                                    } ?: bounds.entries.minByOrNull { (_, rect) ->
                                        val cx = (rect.left + rect.right) / 2f
                                        val cy = (rect.top + rect.bottom) / 2f
                                        val dx = originWindow.x - cx
                                        val dy = originWindow.y - cy
                                        dx * dx + dy * dy
                                    }
                                    if (hit == null) return@awaitEachGesture
                                    val reach = maxOf(hit.value.width, hit.value.height) * 0.75f
                                    val hcx = (hit.value.left + hit.value.right) / 2f
                                    val hcy = (hit.value.top + hit.value.bottom) / 2f
                                    val hdx = originWindow.x - hcx
                                    val hdy = originWindow.y - hcy
                                    if (hdx * hdx + hdy * hdy > reach * reach) return@awaitEachGesture
                                    val idx = orderedIdsState.value.indexOf(hit.key)
                                    if (idx < 0) return@awaitEachGesture
                                    currentEvent.changes.forEach { it.consume() }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragFromIndexRef.intValue = idx
                                    dragFromIndex = idx
                                    draggingId = hit.key
                                    dragItemWidthPx = hit.value.width
                                    dragGrabLocal = Offset(
                                        originWindow.x - hit.value.left,
                                        originWindow.y - hit.value.top,
                                    )
                                    dragFingerWindow = originWindow
                                    dragOffset = Offset.Zero
                                    lastOrderSwapUptime = 0L
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == pointerId }
                                                ?: break
                                            change.consume()
                                            if (!change.pressed) break
                                            val hostNow = gridHostCoords
                                            dragFingerWindow = if (hostNow != null && hostNow.isAttached) {
                                                hostNow.localToWindow(change.position)
                                            } else {
                                                change.position
                                            }
                                        }
                                    } finally {
                                        draggingId = null
                                        dragItemWidthPx = 0f
                                        dragFromIndexRef.intValue = -1
                                        dragFromIndex = -1
                                        dragOffset = Offset.Zero
                                    }
                                }
                            }
                        },
                    ),
            ) {
                gridUnderlay?.invoke(this, gridState)
                val selectBackdrop = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                LazyVerticalGrid(
            columns = GridCells.Fixed(columns.coerceAtLeast(1)),
            state = gridState,
            userScrollEnabled = !marqueeActive && draggingId == null && !twoFingerDragActive,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    if (dimmed) {
                        drawRect(Color.Black.copy(alpha = 0.45f))
                    }
                },
            contentPadding = PaddingValues(
                start = MediaGridOuterPadding,
                top = MediaGridOuterPadding,
                end = MediaGridOuterPadding,
                bottom = MediaGridOuterPadding + bottomContentPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(AlexetDesignTokens.MediaGridGap),
            verticalArrangement = Arrangement.spacedBy(AlexetDesignTokens.MediaGridGap),
        ) {
            items(safeMedia, key = { it.id }) { item ->
                // A tile scrolled away keeps its last on-screen rect otherwise, and drag selection
                // or reordering could hit a file the user can't see.
                DisposableEffect(item.id) {
                    onDispose { itemBounds.remove(item.id) }
                }
                val selected by remember(item.id) {
                    derivedStateOf { item.id in selSet.value }
                }
                val anySelected by remember {
                    derivedStateOf { selSet.value.isNotEmpty() }
                }
                val orderNumber = if (contentOrderMode) orderIndexById[item.id] else null
                val isDraggingItem = draggingId == item.id
                val dimOthers = draggingId != null && !isDraggingItem
                // Only this tile follows its own download: the whole map changes every 250 ms.
                val download by remember(item.absolutePath, activeDownloads) {
                    derivedStateOf { DownloadTracker.lookup(activeDownloads(), item.absolutePath) }
                }
                val downloading = download != null
                // The edge between the panes moves: the tile follows it as it is, no own glide.
                val paneResizing = LocalPaneResizing.current.value
                // Most tiles are never selected: no animation is set up until one is.
                val selectProgressState = dev.ander.alexet.ui.components.deferredAnimateFloatAsState(
                    targetValue = if (selected && !contentOrderMode) 1f else 0f,
                    restingValue = 0f,
                    animationSpec = MediaTileSelectSpring,
                    label = "mediaTileSelectProgress",
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .then(
                            when {
                                marqueeActive || isDraggingItem || paneResizing -> Modifier
                                LocalLightMode.current -> Modifier
                                else -> Modifier.animateItem(
                                    placementSpec = MediaTilePlacementSpring,
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                )
                            }
                        )
                        // Only the coordinates: the bounds are worked out when a gesture needs them.
                        .onPlaced { itemBounds[item.id] = it }
                        .graphicsLayer {
                            translationX = 0f
                            translationY = 0f
                            shadowElevation = 0f
                            alpha = when {
                                isDraggingItem -> 0f
                                dimOthers -> 0.82f
                                else -> 1f
                            }
                        }
                        .then(
                            if (!contentOrderMode) {
                                Modifier.combinedClickable(
                                    onClick = {
                                        if (selSet.value.isNotEmpty()) {
                                            pendingVideoTap?.cancel()
                                            toggle.value(item.id)
                                        } else if (item.isVideo && videoDoubleClickToGallery) {
                                            val pending = pendingVideoTap
                                            if (pending?.isActive == true && pendingVideoTapId == item.id) {
                                                pending.cancel()
                                                openItem.value(item)
                                            } else {
                                                pending?.cancel()
                                                pendingVideoTapId = item.id
                                                pendingVideoTap = tapScope.launch {
                                                    delay(android.view.ViewConfiguration.getDoubleTapTimeout().toLong())
                                                    playVideo.value(item)
                                                }
                                            }
                                        } else if (item.isVideo) {
                                            pendingVideoTap?.cancel()
                                            playVideo.value(item)
                                        } else {
                                            pendingVideoTap?.cancel()
                                            openItem.value(item)
                                        }
                                    },
                                    // Long-press belongs to MarqueeBox when enabled.
                                    onLongClick = if (marqueeEnabled) {
                                        null
                                    } else {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            toggle.value(item.id)
                                        }
                                    },
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RestTileShape)
                            .drawBehind {
                                val p = selectProgressState.value
                                if (p > 0.001f) {
                                    drawRect(selectBackdrop.copy(alpha = selectBackdrop.alpha * p))
                                }
                            },
                    ) {
                        // Where a quick edit is making a video: the forge over the tile, no play icon or
                        // time under it; a copy not made yet shows its original's picture.
                        val forge = LocalQuickEditTile.current?.takeIf { it.matches(item) }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val p = selectProgressState.value
                                    if (p > 0.001f) {
                                        val insetScale = 1f - 0.13f * p
                                        scaleX = insetScale
                                        scaleY = insetScale
                                        shape = if (p >= 0.999f) {
                                            SelectedTileShape
                                        } else {
                                            SelectedTransitionShapes[(p * 16f).roundToInt().coerceIn(0, 16)]
                                        }
                                        clip = true
                                    }
                                },
                        ) {
                            SquareThumbnail(
                                media = if (forge?.target?.outputPath != null) forge.target.source else item,
                                showPlayIcon = !contentOrderMode && !downloading && forge == null,
                                thumbGeneration = LocalFolderThumbEpoch.current,
                                skipLoad = downloading,
                                showDuration = forge == null,
                                shape = RestTileShape,
                            )
                            DownloadTileOverlay(
                                download = download,
                                shape = RestTileShape,
                                modifier = Modifier.matchParentSize(),
                            )
                            forge?.let { tile -> QuickEditForgeOverlay(tile, Modifier.matchParentSize()) }
                            if (contentOrderMode && orderNumber != null) {
                                ContentOrderOverlay(
                                    orderNumber = orderNumber,
                                    dragging = isDraggingItem,
                                    columns = columns,
                                    shape = RestTileShape,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                            if (item.bucketId == AlbumIds.TRASH) {
                                val daysLeft = kotlin.math.max(0, 7 - ((System.currentTimeMillis() - item.dateAddedMs) / (24 * 60 * 60 * 1000L)).toInt())
                                val badgeText = when (daysLeft) {
                                    0 -> stringResource(R.string.days_remaining_today)
                                    1 -> stringResource(R.string.days_remaining_one)
                                    else -> stringResource(R.string.days_remaining, daysLeft)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(5.dp),
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall.tabular(),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            } else if (item.isHidden || item.id in hiddenIds) {
                                dev.ander.alexet.ui.components.HiddenBadge(
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(6.dp),
                                )
                            }
                        }
                        if (anySelected && !selected && !contentOrderMode) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.24f))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.88f), CircleShape),
                            )
                        }
                        dev.ander.alexet.ui.components.DeferredAnimatedVisibility(
                            visible = selected && !contentOrderMode,
                            enter = MediaTileCheckEnter,
                            exit = MediaTileCheckExit,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(5.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                    if (showFileNames) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                        )
                    }
                }
            }
        }
        gridOverlay?.invoke(this, gridState)
        val floatingId = draggingId
        if (contentOrderMode && floatingId != null) {
            val draggedMedia = safeMedia.find { it.id == floatingId }
            val host = gridHostCoords
            val previewWidthPx = itemBounds[floatingId]?.width ?: dragItemWidthPx
            if (draggedMedia != null && host != null && previewWidthPx > 0f && host.isAttached) {
                val orderNum = orderIndexById[floatingId]
                Box(
                    modifier = Modifier
                        .zIndex(40f)
                        // The finger is read here, when placing: read in composition, every move
                        // of it rebuilt the whole grid.
                        .offset {
                            val topLeft = if (host.isAttached) {
                                host.windowToLocal(Offset(dragFingerWindow.x - dragGrabLocal.x, dragFingerWindow.y - dragGrabLocal.y))
                            } else {
                                Offset.Zero
                            }
                            IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt())
                        }
                        .width(with(density) { previewWidthPx.toDp() })
                        .graphicsLayer {
                            scaleX = 1.04f
                            scaleY = 1.04f
                            shadowElevation = 12.dp.toPx()
                            alpha = 0.98f
                            shape = RestTileShape
                        },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RestTileShape),
                        ) {
                            SquareThumbnail(
                                media = draggedMedia,
                                showPlayIcon = false,
                                thumbGeneration = LocalFolderThumbEpoch.current,
                                shape = RestTileShape,
                            )
                            if (orderNum != null) {
                                ContentOrderOverlay(
                                    orderNumber = orderNum,
                                    dragging = true,
                                    columns = columns,
                                    shape = RestTileShape,
                                    modifier = Modifier.matchParentSize(),
                                )
                            }
                        }
                        if (showFileNames) {
                            Text(
                                text = draggedMedia.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                            )
                        }
                    }
                }
            }
        }
                if (scrollerEnabled && safeMedia.isNotEmpty() && !contentOrderMode) {
            FolderScroller(
                gridState = gridState,
                itemCount = safeMedia.size,
                columns = columns,
                isOnRight = scrollerOnRight,
                smooth = scrollerSmooth,
                bottomPadding = bottomContentPadding,
                onDraggingChange = { isScrollerDragging = it },
                labelFor = scrollLabelField?.let { field ->
                    { index -> safeMedia.getOrNull(index)?.let { ScrollLabels.label(it, field, scrollDateFormat) } }
                },
                modifier = Modifier
                    .align(if (scrollerOnRight) Alignment.CenterEnd else Alignment.CenterStart)
                    .zIndex(2f),
            )
        }
    }
}
}
}

@Composable
private fun SecureFolderBanner(
    onDecryptFolderPermanently: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = colors.primaryContainer,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.secure_folder_unlocked_desc),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSecondaryContainer,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = onDecryptFolderPermanently,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.surfaceContainerLowest,
                    contentColor = colors.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_decrypt_permanently),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ContentOrderOverlay(
    orderNumber: Int,
    dragging: Boolean,
    columns: Int,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val compact = columns >= 5
    val badgeHeight = if (compact) 28.dp else 40.dp
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = if (dragging) 0.34f else 0.24f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = if (dragging) 4.dp else 2.dp,
            modifier = Modifier
                .height(badgeHeight)
                .widthIn(min = badgeHeight),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = if (compact) 6.dp else 10.dp),
            ) {
                Text(
                    text = orderNumber.toString(),
                    style = (if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium).tabular(),
                    fontWeight = FontWeight.Bold,
                    color = if (dragging) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadTileOverlay(
    download: ActiveDownload?,
    shape: Shape = RestTileShape,
    modifier: Modifier = Modifier,
) {
    // Most tiles never download: no Transition for them (a fling created one per tile).
    dev.ander.alexet.ui.components.DeferredAnimatedVisibility(
        visible = download != null,
        enter = DownloadOverlayEnter,
        exit = DownloadOverlayExit,
        modifier = modifier,
    ) {
        val progress = download?.totalBytes?.takeIf { it > 0L }?.let { total ->
            (download.bytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }
        val percent = progress?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
        Box(
            Modifier
                .fillMaxSize()
                .clip(shape),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f)),
            )
            dev.ander.alexet.ui.components.DownloadBadge(
                percent = percent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
            )
            if (LocalLightMode.current) {
                // Light mode: a straight bar, no wave moving every frame.
                if (progress != null) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                    )
                } else {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                    )
                }
            } else if (progress != null) {
                LinearWavyProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                )
            } else {
                LinearWavyProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                )
            }
        }
    }
}

/**
 * Downloads in progress, read by each tile for itself (GalleryApp provides them): passed down as a
 * map, each change (every 250 ms) redrew every tile.
 */
val LocalActiveDownloads = androidx.compose.runtime.staticCompositionLocalOf<() -> Map<String, ActiveDownload>> { { emptyMap() } }
