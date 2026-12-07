package dev.ander.alexet.ui.gallery

import dev.ander.alexet.ui.components.aiglow.aiGlint
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.components.AnimatedVisibility
import dev.ander.alexet.ui.components.DeferredCrossfade
import dev.ander.alexet.ui.components.deferredAnimateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import dev.ander.alexet.ui.components.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.ui.res.stringResource
import dev.ander.alexet.R
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.ander.alexet.data.Album
import dev.ander.alexet.data.AlbumIds
import dev.ander.alexet.data.FolderDeleteProgress
import dev.ander.alexet.data.folderDownloadPercent
import dev.ander.alexet.ui.components.DownloadBadge
import dev.ander.alexet.ui.components.HiddenBadge
import dev.ander.alexet.ui.components.LocalFolderCoverBumps
import dev.ander.alexet.ui.components.NameMixerBadge
import dev.ander.alexet.ui.components.LocalFolderThumbEpoch
import dev.ander.alexet.ui.components.MediaThumbnail
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular

internal fun folderCardCorner(columns: Int): Dp = when {
    columns >= 5 -> 10.dp
    columns == 4 -> 14.dp
    else -> AlexetDesignTokens.FolderCardCorner
}

internal fun folderGridGap(columns: Int): Dp = when {
    columns <= 3 -> 8.dp
    columns == 4 -> 6.dp
    else -> 4.dp
}

internal val FolderGridHorizontalPadding = 12.dp
internal val FolderGridVerticalPadding = 8.dp

private val FolderStampedSpring = spring<Float>(
    stiffness = Spring.StiffnessMediumLow,
    dampingRatio = Spring.DampingRatioMediumBouncy,
)
private val FolderPulseFadeSpec = tween<Float>(durationMillis = 600, easing = LinearEasing)
private val FolderPulseSnapSpec = snap<Float>()
private val FolderDownloadEnter = scaleIn(
    animationSpec = FolderStampedSpring,
    initialScale = 0.4f,
) + fadeIn(animationSpec = tween(durationMillis = 150))
private val FolderDownloadExit = scaleOut(
    animationSpec = tween(durationMillis = 100),
    targetScale = 0.4f,
) + fadeOut(animationSpec = tween(durationMillis = 100))
private val FolderStampedEnter = fadeIn(animationSpec = tween(durationMillis = 150))
private val FolderStampedExit = fadeOut(animationSpec = tween(durationMillis = 120))

/** The dark 3-stop gradient scrim under a folder's name; one for all tiles. */
private val FolderNameBand = Brush.verticalGradient(
    0f to Color.Transparent,
    0.48f to Color.Black.copy(alpha = 0.32f),
    1f to Color.Black.copy(alpha = 0.78f),
)

/** Shared expressive empty state used by FolderGrid, MediaTiles, and GalleryApp. */
@Composable
internal fun GalleryEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
@Suppress("UNUSED_PARAMETER")
fun FolderGrid(
    albums: List<Album>,
    columns: Int,
    visibleRows: Int,
    hoveredAlbumId: Long,
    stampedAlbumIds: Set<Long>,
    hasFileSelection: Boolean,
    folderDragEnabled: Boolean,
    dimmed: Boolean,
    onAlbumClick: (Long) -> Unit,
    onStamp: (Long) -> Unit,
    onFolderDragStart: (Long) -> Unit,
    onFolderDrag: (Offset) -> Unit,
    onFolderDragEnd: () -> Unit,
    /** A tile's layout coordinates (its window bounds are worked out when read); null: no drop target. */
    onAlbumBounds: (Long, LayoutCoordinates?) -> Unit,
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
    selectedAlbumIds: Set<Long> = emptySet(),
    /** False where folders are only picked (no selection to keep), e.g. the sticker picker. */
    selectionEnabled: Boolean = true,
    hiddenAlbumIds: Set<Long> = emptySet(),
    anonymousAlbumIds: Set<Long> = emptySet(),
    highlightedAlbumId: Long = AlbumIds.NONE,
    onToggleAlbum: (Long) -> Unit = {},
    onMarqueeSelect: (List<Long>) -> Unit = {},
    onTransientCountChange: (Int?) -> Unit = {},
    isLoading: Boolean = false,
    downloadingAlbumIds: Set<Long> = emptySet(),
    /** Read by each tile (a delete's progress changes every batch): the grid itself does not recompose for it. */
    deletingFolders: () -> Map<Long, FolderDeleteProgress> = { emptyMap() },
    onCancelFolderDelete: (Long) -> Unit = {},
    /** Under the tiles; clear when a background picture lies below the grid. */
    containerColor: Color = MaterialTheme.colorScheme.surface,
) {
    val safeAlbums = remember(albums) { albums.distinctBy { it.id } }
    if (safeAlbums.isEmpty() && isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            if (LocalLightMode.current) {
                // Light mode: a plain spinner instead of the morphing shapes.
                androidx.compose.material3.CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
            } else {
                LoadingIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp),
                )
            }
        }
        return
    }
    if (safeAlbums.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            GalleryEmptyState(
                icon = Icons.Rounded.PhotoLibrary,
                title = stringResource(R.string.empty_gallery),
                subtitle = stringResource(R.string.empty_folders_subtitle),
            )
        }
        return
    }

    val clampedColumns = columns.coerceIn(1, 30)
    val cardCorner = folderCardCorner(clampedColumns)
    val cardShape = remember(cardCorner) { RoundedCornerShape(cardCorner) }
    val gridGap = folderGridGap(clampedColumns)
    val compact = clampedColumns >= 4

    val itemBounds = remember { TileBounds() }
    val albumIds = remember(safeAlbums) { safeAlbums.map { it.id }.toSet() }
    SideEffect { itemBounds.retainAll(albumIds) }

    var marqueeActive by remember { mutableStateOf(false) }
    var liveSelectedAlbumIds by remember { mutableStateOf(selectedAlbumIds.toList()) }
    LaunchedEffect(selectedAlbumIds) {
        if (!marqueeActive) liveSelectedAlbumIds = selectedAlbumIds.toList()
    }
    val displayAlbumIdSet = remember(liveSelectedAlbumIds) { liveSelectedAlbumIds.toSet() }
    // Stable holder: each tile's derivedStateOf is not recreated when a new provider lambda arrives.
    val deletingFoldersState = rememberUpdatedState(deletingFolders)
    MarqueeBox(
        modifier = modifier
            .fillMaxSize()
            .background(containerColor),
        enabled = selectionEnabled && !folderDragEnabled,
        itemBoundsInWindow = itemBounds,
        selectedIds = liveSelectedAlbumIds,
        onSelectIds = { ids ->
            liveSelectedAlbumIds = ids
            onTransientCountChange(ids.size)
        },
        onSelectingChange = { active ->
            if (active) {
                liveSelectedAlbumIds = selectedAlbumIds.toList()
                marqueeActive = true
                onTransientCountChange(selectedAlbumIds.size)
            } else {
                marqueeActive = false
                onTransientCountChange(null)
                onMarqueeSelect(liveSelectedAlbumIds)
            }
        },
        onAutoScroll = { gridState.dispatchRawDelta(it) },
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(clampedColumns),
            state = gridState,
            userScrollEnabled = !marqueeActive,
            contentPadding = PaddingValues(
                horizontal = FolderGridHorizontalPadding,
                vertical = FolderGridVerticalPadding,
            ),
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    if (dimmed) {
                        drawRect(Color.Black.copy(alpha = 0.45f))
                    }
                },
            horizontalArrangement = Arrangement.spacedBy(gridGap),
            verticalArrangement = Arrangement.spacedBy(gridGap),
        ) {
            items(safeAlbums, key = { it.id }) { album ->
                // A disposed tile (scrolled away, or grid replaced by folder/search layer)
                // must stop being a drop target.
                DisposableEffect(album.id) {
                    onDispose {
                        onAlbumBounds(album.id, null)
                        itemBounds.remove(album.id)
                    }
                }
                val deleting by remember(album.id) {
                    derivedStateOf { deletingFoldersState.value()[album.id] }
                }
                FolderTile(
                    album = album,
                    shape = cardShape,
                    compact = compact,
                    deleting = deleting,
                    onCancelDelete = { onCancelFolderDelete(album.id) },
                    hovered = album.id == hoveredAlbumId,
                    highlighted = album.id == highlightedAlbumId,
                    stamped = album.id in stampedAlbumIds || album.id in displayAlbumIdSet,
                    hidden = album.id in hiddenAlbumIds || album.legacyBucketIds.any { it in hiddenAlbumIds },
                    isAnonymous = album.id in anonymousAlbumIds,
                    downloading = album.id in downloadingAlbumIds,
                    folderDragEnabled = folderDragEnabled && !hasFileSelection && displayAlbumIdSet.isEmpty(),
                    onClick = {
                        when {
                            displayAlbumIdSet.isNotEmpty() -> onToggleAlbum(album.id)
                            hasFileSelection -> onStamp(album.id)
                            else -> onAlbumClick(album.id)
                        }
                    },
                    onLongClick = {
                        when {
                            hasFileSelection -> onStamp(album.id)
                            else -> onToggleAlbum(album.id)
                        }
                    },
                    onDragStart = { onFolderDragStart(album.id) },
                    onDrag = onFolderDrag,
                    onDragEnd = onFolderDragEnd,
                    onBounds = {
                        // A folder being deleted is no drop target and can't be marquee-selected.
                        if (deleting == null) {
                            onAlbumBounds(album.id, it)
                            itemBounds[album.id] = it
                        } else {
                            onAlbumBounds(album.id, null)
                            itemBounds.remove(album.id)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun LazyGridItemScope.FolderTile(
    album: Album,
    shape: Shape,
    compact: Boolean,
    deleting: FolderDeleteProgress?,
    onCancelDelete: () -> Unit,
    hovered: Boolean,
    highlighted: Boolean,
    stamped: Boolean,
    hidden: Boolean,
    isAnonymous: Boolean = false,
    downloading: Boolean = false,
    folderDragEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onBounds: (LayoutCoordinates) -> Unit,
) {
    // Most tiles never pulse, hover or get stamped: nothing animates until one first does.
    // Values are read in graphicsLayer/draw scopes so animations never recompose FolderTile.
    val pulseAlphaState = deferredAnimateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        restingValue = 0f,
        animationSpec = if (highlighted) FolderPulseSnapSpec else FolderPulseFadeSpec,
        label = "tilePulse",
    )
    val hoverScaleState = deferredAnimateFloatAsState(
        targetValue = if (hovered) 1.05f else 1f,
        restingValue = 1f,
        label = "folderHover",
    )
    val stampedScaleState = deferredAnimateFloatAsState(
        targetValue = if (stamped) 0.94f else 1f,
        restingValue = 1f,
        animationSpec = FolderStampedSpring,
        label = "folderStampedScale",
    )
    val isPulsing by remember(pulseAlphaState) { derivedStateOf { pulseAlphaState.value > 0.01f } }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val onBoundsRef = rememberUpdatedState(onBounds)
    val dragStart = rememberUpdatedState(onDragStart)
    val drag = rememberUpdatedState(onDrag)
    LaunchedEffect(deleting != null, coords) {
        coords?.takeIf { it.isAttached }?.let { onBoundsRef.value(it) }
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            // The edge between the panes moves: the tile follows it as it is, no own glide.
            .then(if (LocalLightMode.current || LocalPaneResizing.current.value) Modifier else Modifier.animateItem())
            .zIndex(if (hovered || isPulsing) 2f else 0f)
            .graphicsLayer {
                val currentScale = maxOf(hoverScaleState.value, 1f + 0.05f * pulseAlphaState.value) * stampedScaleState.value
                scaleX = currentScale
                scaleY = currentScale
            }
            .onPlaced { layout ->
                coords = layout
                // Only the coordinates: the bounds are worked out when a gesture needs them.
                onBounds(layout)
            }
            .clip(shape)
            .then(
                if (deleting != null) {
                    // Locked until the deleting ends: no opening, selecting or dragging.
                    Modifier
                } else if (folderDragEnabled) {
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onLongClick = {
                            dragStart.value()
                            coords?.takeIf { it.isAttached }?.let { layout ->
                                val center = Offset(
                                    layout.size.width / 2f,
                                    layout.size.height / 2f,
                                )
                                drag.value(layout.localToWindow(center))
                            }
                        },
                    )
                } else {
                    Modifier.clickable(onClick = onClick)
                },
            ),
    ) {
        // The last progress stays drawn while the tile fades back (cancelled, some files left).
        var lastDeleting by remember { mutableStateOf(deleting) }
        if (deleting != null) lastDeleting = deleting
        DeferredCrossfade(targetState = deleting != null, label = "folderDeleting") { isDeleting ->
            val progress = lastDeleting
            if (isDeleting && progress != null) {
                DeletingFolderCover(progress = progress, onCancel = onCancelDelete, shape = shape)
            } else {
                FolderCover(
                    album = album,
                    stamped = stamped,
                    highlighted = highlighted,
                    highlightActive = isPulsing,
                    highlightAlphaProvider = { pulseAlphaState.value },
                    hidden = hidden,
                    isAnonymous = isAnonymous,
                    downloading = downloading,
                    shape = shape,
                    compact = compact,
                )
            }
        }
    }
}

/**
 * A folder being deleted: its name and count give way to a trash can inside a ring that fills
 * as the files go, with Cancel below (left out on tiles too small for it; the notification
 * has Cancel too).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeletingFolderCover(
    progress: FolderDeleteProgress,
    onCancel: () -> Unit,
    shape: Shape = RoundedCornerShape(AlexetDesignTokens.FolderCardCorner),
) {
    val fractionState = animateFloatAsState(
        targetValue = progress.fraction,
        animationSpec = tween(durationMillis = 400),
        label = "folderDeleteFraction",
    )
    // Light mode: no endless animation, the trash stays upright. Waiting in line: no swing either,
    // so no frame-by-frame animation runs then.
    val light = LocalLightMode.current
    val swingState: androidx.compose.runtime.State<Float>? = if (light || !progress.running) {
        null
    } else {
        val tilt = rememberInfiniteTransition(label = "trashTilt")
        tilt.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "trashSwing",
        )
    }
    val description = stringResource(R.string.folder_delete_in_progress)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics { contentDescription = "$description ${progress.name}: ${progress.done} / ${progress.total}" },
        contentAlignment = Alignment.Center,
    ) {
        val side = minOf(maxWidth, maxHeight)
        val showCancel = side >= 104.dp
        val ring = side * if (showCancel) 0.44f else 0.60f
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(ring), contentAlignment = Alignment.Center) {
                if (light) {
                    // Light mode: a plain ring, no wave moving every frame.
                    androidx.compose.material3.CircularProgressIndicator(
                        progress = { fractionState.value },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer,
                    )
                } else {
                    CircularWavyProgressIndicator(
                        progress = { fractionState.value },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(ring * 0.46f)
                        .graphicsLayer {
                            // A gentle swing while files are going; still while waiting in line.
                            // Read here (draw phase), not in composition: no recomposition per frame.
                            if (progress.running) rotationZ = 7f * (swingState?.value ?: 0f)
                        },
                )
            }
            if (showCancel) {
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onCancel,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun FolderCover(
    album: Album,
    modifier: Modifier = Modifier,
    stamped: Boolean = false,
    highlighted: Boolean = false,
    highlightAlpha: Float = 0f,
    highlightActive: Boolean = highlightAlpha > 0.01f,
    highlightAlphaProvider: (() -> Float)? = null,
    hidden: Boolean = false,
    isAnonymous: Boolean = false,
    downloading: Boolean = false,
    shape: Shape = RoundedCornerShape(AlexetDesignTokens.FolderCardCorner),
    compact: Boolean = false,
) {
    Box(modifier.fillMaxSize().clip(shape)) {
        val cover = album.cover
        val hiddenCover = LocalHiddenCoverConfig.current
        if ((album.isHidden || hidden) && !album.isSecure && hiddenCover.style != dev.ander.alexet.data.HiddenCoverStyle.OFF) {
            val epoch = LocalFolderThumbEpoch.current
            val bump = LocalFolderCoverBumps.current[album.id] ?: 0
            HiddenFolderCover(
                cover = cover,
                config = hiddenCover,
                thumbGeneration = if (bump > 0) bump else epoch,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (album.isSecure) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .padding(bottom = if (compact) 14.dp else 20.dp)
                        .size(if (compact) 40.dp else 52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(if (compact) 20.dp else 26.dp),
                        )
                    }
                }
            }
        } else if (cover != null) {
            val epoch = LocalFolderThumbEpoch.current
            val bump = LocalFolderCoverBumps.current[album.id] ?: 0
            val generation = if (bump > 0) bump else epoch
            // The newest file being made by a quick edit has no picture yet: the cover shows its
            // original's, as the file's tile does.
            val shown = LocalQuickEditTile.current
                ?.takeIf { it.target.outputPath != null && it.matches(cover) }
                ?.target?.source ?: cover
            val cacheKey = "thumb-${shown.id}-${shown.dateModifiedMs}"
            MediaThumbnail(
                media = shown,
                modifier = Modifier.fillMaxSize(),
                showPlayIcon = false,
                showDuration = false,
                shape = RectangleShape,
                cacheKey = cacheKey,
                thumbGeneration = generation,
                isFolderCover = true,
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .padding(bottom = if (compact) 14.dp else 20.dp)
                        .size(if (compact) 40.dp else 52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(if (compact) 20.dp else 26.dp),
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (compact) 64.dp else 80.dp)
                .background(FolderNameBand),
        )
        // Light mode: the names without their blurred shadow (the dark band under them stays).
        val textShadows = !LocalLightMode.current
        val baseTitleStyle = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium
        val baseCountStyle = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall).tabular()
        val nameStyle = remember(baseTitleStyle, textShadows) {
            baseTitleStyle.copy(
                color = Color.White,
                shadow = if (!textShadows) null else Shadow(
                    color = Color.Black.copy(alpha = 0.50f),
                    offset = Offset(0f, 1f),
                    blurRadius = 4f,
                ),
            )
        }
        val countStyle = remember(baseCountStyle, textShadows) {
            baseCountStyle.copy(
                color = Color.White.copy(alpha = 0.88f),
                shadow = if (!textShadows) null else Shadow(
                    color = Color.Black.copy(alpha = 0.45f),
                    offset = Offset(0f, 1f),
                    blurRadius = 3f,
                ),
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = if (compact) 8.dp else 12.dp,
                    end = if (compact) 8.dp else 12.dp,
                    bottom = if (compact) 8.dp else 10.dp,
                ),
        ) {
            Text(
                text = album.name.ifBlank { "—" },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = nameStyle,
            )
            Text(
                text = if (album.otherCount > 0) "${album.itemCount} (+${album.otherCount})" else album.itemCount.toString(),
                maxLines = 1,
                style = countStyle,
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (album.isHidden || hidden) HiddenBadge()
            if (isAnonymous) NameMixerBadge()
            // Most tiles never show downloads: nothing is set up until one first does.
            dev.ander.alexet.ui.components.DeferredAnimatedVisibility(
                visible = downloading,
                enter = FolderDownloadEnter,
                exit = FolderDownloadExit,
            ) {
                // Only this tile follows its downloads: the whole map changes every 250 ms.
                val activeDownloads = LocalActiveDownloads.current
                val percent by remember(album, activeDownloads) {
                    derivedStateOf { folderDownloadPercent(album, activeDownloads()) }
                }
                DownloadBadge(percent = percent)
            }
        }
        if (!stamped && highlightActive) {
            val primary = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val a = highlightAlphaProvider?.invoke() ?: highlightAlpha
                        if (a > 0.01f) drawRect(primary.copy(alpha = 0.21f * a))
                    },
            )
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val a = highlightAlphaProvider?.invoke() ?: highlightAlpha
                        alpha = a.coerceIn(0f, 1f)
                    }
                    .border(
                        3.dp,
                        primary.copy(alpha = 0.55f),
                        shape,
                    ),
            )
        }
        dev.ander.alexet.ui.components.DeferredAnimatedVisibility(
            visible = stamped,
            enter = FolderStampedEnter,
            exit = FolderStampedExit,
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(3.dp, MaterialTheme.colorScheme.primary, shape),
            )
        }
        dev.ander.alexet.ui.components.DeferredAnimatedVisibility(
            visible = stamped,
            enter = scaleIn(
                animationSpec = FolderStampedSpring,
                initialScale = 0.4f,
            ) + fadeIn(animationSpec = tween(durationMillis = 150)),
            exit = scaleOut(
                animationSpec = tween(durationMillis = 100),
                targetScale = 0.4f,
            ) + fadeOut(animationSpec = tween(durationMillis = 100)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        // AI search: the folders it covers shine (provided around their grid). On its own layer:
        // each frame of the border redraws only the border, not the cover under it.
        val glint = dev.ander.alexet.ui.components.aiglow.LocalAiGlint.current
        if (glint != null) {
            Box(Modifier.matchParentSize().graphicsLayer().aiGlint(glint))
        }
    }
}
