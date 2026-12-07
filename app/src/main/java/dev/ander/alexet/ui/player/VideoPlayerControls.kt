@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package dev.ander.alexet.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ander.alexet.R
import dev.ander.alexet.integration.AnderLineConfig
import dev.ander.alexet.integration.PlayerShortcut
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.components.animateDpAsState
import dev.ander.alexet.ui.theme.tabular
import java.util.Locale
import kotlin.math.abs

private val PlayerTopScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.65f),
    0.70f to Color.Black.copy(alpha = 0.28f),
    1f to Color.Transparent,
)

private val PlayerBottomScrim = Brush.verticalGradient(
    0f to Color.Transparent,
    0.30f to Color.Black.copy(alpha = 0.32f),
    1f to Color.Black.copy(alpha = 0.75f),
)

@Composable
private fun playerControlButtonColors(active: Boolean = false): IconButtonColors =
    if (active) {
        IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    } else {
        IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
            contentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.28f),
            disabledContentColor = Color.White.copy(alpha = 0.35f),
        )
    }

private fun formatSpeedBadge(speed: Float): String {
    val formatted = String.format(Locale.getDefault(), "%.2f", speed)
        .trimEnd('0')
        .trimEnd('.', ',')
    return "${formatted}×"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPlayerTopControls(
    title: String,
    config: AnderLineConfig,
    contentScale: VideoContentScale,
    playbackSpeed: Float,
    isLooping: Boolean,
    onBack: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenScaleSheet: (() -> Unit)?,
    onToggleLoop: () -> Unit,
    onPlayElsewhere: (() -> Unit)?,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onEdit: (() -> Unit)? = null,
    /** Switches to the next audio track; null when the video has one or none. */
    onCycleAudioTrack: (() -> Unit)? = null,
    /** Switches to the next subtitle track, then off; null without subtitles. */
    onCycleSubtitles: (() -> Unit)? = null,
    /** Centred right under the title row. */
    belowTitle: (@Composable () -> Unit)? = null,
    /** An (i) button after the shortcuts that opens the details; null shows none. */
    onInfo: (() -> Unit)? = null,
    /** Whether the video goes on playing after the app is left. */
    backgroundPlay: Boolean = false,
    /** Turns background play on or off; null where it doesn't apply (private folders). */
    onToggleBackgroundPlay: (() -> Unit)? = null,
    /** Turns the screen between portrait and landscape; null when there is no window to turn. */
    onRotateScreen: (() -> Unit)? = null,
    /** Opens the "Shortcuts" dialog. */
    onOpenShortcuts: (() -> Unit)? = null,
    /** Opens the editor of the playback buttons' position. */
    onOpenButtonsPosition: (() -> Unit)? = null,
    /** Whether a subtitle track is currently selected. */
    subtitlesActive: Boolean = false,
    /** Hoisted 3-dot overflow menu state so auto-hide stays paused while the menu is open. */
    menuExpanded: Boolean? = null,
    onMenuExpandedChange: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var internalMenuExpanded by remember { mutableStateOf(false) }
    val resolvedMenuExpanded = menuExpanded ?: internalMenuExpanded
    val latestOnMenuExpandedChange by rememberUpdatedState(onMenuExpandedChange)
    fun setMenuExpanded(expanded: Boolean) {
        if (latestOnMenuExpandedChange != null) {
            latestOnMenuExpandedChange?.invoke(expanded)
        } else {
            internalMenuExpanded = expanded
        }
    }
    DisposableEffect(Unit) {
        onDispose { latestOnMenuExpandedChange?.invoke(false) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayerTopScrim)
            .statusBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Title Row (Back Button, Title, Menu Button)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilledTonalIconButton(
                onClick = onBack,
                shape = CircleShape,
                colors = playerControlButtonColors(active = false),
                modifier = Modifier.size(42.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.navigate_up),
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            // 3-dots Menu
            Box {
                FilledTonalIconButton(
                    onClick = { setMenuExpanded(true) },
                    shape = CircleShape,
                    colors = playerControlButtonColors(active = false),
                    modifier = Modifier.size(42.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                    )
                }

                DropdownMenu(
                    expanded = resolvedMenuExpanded,
                    onDismissRequest = { setMenuExpanded(false) },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.widthIn(min = 196.dp),
                ) {
                    if (onEdit != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit_video)) },
                            onClick = {
                                setMenuExpanded(false)
                                onEdit()
                            },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share)) },
                        onClick = {
                            setMenuExpanded(false)
                            onShare()
                        },
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.details)) },
                        onClick = {
                            setMenuExpanded(false)
                            onDetails()
                        },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                    )
                    if (onPlayElsewhere != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.play_in_other_player)) },
                            onClick = {
                                setMenuExpanded(false)
                                onPlayElsewhere()
                            },
                            leadingIcon = {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            },
                        )
                    }
                    if (onOpenShortcuts != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_shortcuts)) },
                            onClick = {
                                setMenuExpanded(false)
                                onOpenShortcuts()
                            },
                            leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        )
                    }
                    if (onOpenButtonsPosition != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.player_buttons_position)) },
                            onClick = {
                                setMenuExpanded(false)
                                onOpenButtonsPosition()
                            },
                            leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                        )
                    }
                }
            }
        }

        if (belowTitle != null) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                belowTitle()
            }
        }

        // Shortcuts Row (FlowRow below title row matching Next Player)
        val topShortcuts = config.visibleShortcuts.filter {
            it != PlayerShortcut.LOCK_CONTROLS && it != PlayerShortcut.PICTURE_IN_PICTURE
        }

        if (topShortcuts.isNotEmpty() || onInfo != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                topShortcuts.forEach { shortcut ->
                    when (shortcut) {
                        PlayerShortcut.PLAYBACK_SPEED -> {
                            val speedActive = abs(playbackSpeed - 1.0f) > 0.01f
                            if (speedActive) {
                                Surface(
                                    onClick = onOpenSpeedSheet,
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.height(40.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = stringResource(R.string.playback_speed),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = formatSpeedBadge(playbackSpeed),
                                            style = MaterialTheme.typography.labelMedium.tabular(),
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            } else {
                                FilledTonalIconButton(
                                    onClick = onOpenSpeedSheet,
                                    shape = CircleShape,
                                    colors = playerControlButtonColors(active = false),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = stringResource(R.string.playback_speed),
                                    )
                                }
                            }
                        }
                        PlayerShortcut.SCREEN_ROTATION -> if (onRotateScreen != null) {
                            FilledTonalIconButton(
                                onClick = onRotateScreen,
                                shape = CircleShape,
                                colors = playerControlButtonColors(active = false),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenRotation,
                                    contentDescription = stringResource(R.string.player_rotate_screen),
                                )
                            }
                        }
                        PlayerShortcut.VIDEO_CONTENT_SCALE -> if (onOpenScaleSheet != null) {
                            FilledTonalIconButton(
                                onClick = onOpenScaleSheet,
                                shape = CircleShape,
                                colors = playerControlButtonColors(active = contentScale != VideoContentScale.FIT),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AspectRatio,
                                    contentDescription = stringResource(R.string.video_scale),
                                )
                            }
                        }
                        PlayerShortcut.AUDIO_TRACK -> if (onCycleAudioTrack != null) {
                            FilledTonalIconButton(
                                onClick = onCycleAudioTrack,
                                shape = CircleShape,
                                colors = playerControlButtonColors(active = false),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Audiotrack,
                                    contentDescription = stringResource(R.string.player_audio_track),
                                )
                            }
                        }
                        PlayerShortcut.LOOP -> {
                            FilledTonalIconButton(
                                onClick = onToggleLoop,
                                shape = CircleShape,
                                colors = playerControlButtonColors(active = isLooping),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = stringResource(R.string.player_loop),
                                )
                            }
                        }
                        // Playlist and shuffle have no counterpart in the gallery viewer (the pager is
                        // the list): not shown rather than opening something unrelated.
                        PlayerShortcut.SUBTITLE_TRACK -> if (onCycleSubtitles != null) {
                            FilledTonalIconButton(
                                onClick = onCycleSubtitles,
                                shape = CircleShape,
                                colors = playerControlButtonColors(active = subtitlesActive),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Subtitles,
                                    contentDescription = stringResource(R.string.player_subtitles),
                                )
                            }
                        }
                        PlayerShortcut.PLAY_IN_BACKGROUND -> if (onToggleBackgroundPlay != null) {
                            FilledTonalIconButton(
                                onClick = onToggleBackgroundPlay,
                                shape = CircleShape,
                                colors = playerControlButtonColors(active = backgroundPlay),
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = if (backgroundPlay) Icons.Rounded.Headset else Icons.Rounded.HeadsetOff,
                                    contentDescription = stringResource(R.string.background_play_title),
                                )
                            }
                        }
                        else -> Unit
                    }
                }
                if (onInfo != null) {
                    FilledTonalIconButton(
                        onClick = onInfo,
                        shape = CircleShape,
                        colors = playerControlButtonColors(active = false),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = stringResource(R.string.details),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerCenterControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lightMode = LocalLightMode.current
    Row(
        modifier = modifier.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(36.dp, alignment = Alignment.CenterHorizontally),
    ) {
        // Previous Button
        FilledTonalIconButton(
            onClick = onPrevious,
            enabled = hasPrevious,
            shape = CircleShape,
            colors = playerControlButtonColors(active = false),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.previous_video),
                modifier = Modifier.size(28.dp),
            )
        }

        // Play / Pause Hero Button
        Box(contentAlignment = Alignment.Center) {
            if (isBuffering) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                    modifier = Modifier.size(68.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (lightMode) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(36.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                            )
                        } else {
                            LoadingIndicator(
                                modifier = Modifier.size(46.dp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            } else {
                FilledTonalIconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.size(68.dp),
                    shape = CircleShape,
                    colors = playerControlButtonColors(active = true),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.play_pause),
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
        }

        // Next Button
        FilledTonalIconButton(
            onClick = onNext,
            enabled = hasNext,
            shape = CircleShape,
            colors = playerControlButtonColors(active = false),
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.next_video),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
fun VideoPlayerBottomControls(
    playerState: VideoPlayerState,
    config: AnderLineConfig,
    onSeek: (Long) -> Unit,
    onToggleLock: () -> Unit,
    sponsorSegments: List<SponsorSegment> = emptyList(),
    /** Centred in the action row under the seek bar. */
    actionCenter: (@Composable () -> Unit)? = null,
    /** Shrinks the video into the small window over other apps; null when that is off. */
    onEnterPip: (() -> Unit)? = null,
    /** Reports whether the user is actively dragging the seekbar. */
    onDraggingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayerBottomScrim)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp)
            .padding(top = 24.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Time Row on left
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerTimeLabel(playerState)
            Spacer(modifier = Modifier.weight(1f))
        }

        // Custom Material You Seekbar matching Next Player
        PlayerStateSeekbar(
            playerState = playerState,
            onSeek = onSeek,
            sponsorSegments = sponsorSegments,
            onDraggingChange = onDraggingChange,
            modifier = Modifier.fillMaxWidth(),
        )

        // Bottom Action Row (Lock on start; the aspect ratio is a top shortcut)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (actionCenter != null) {
                Box(modifier = Modifier.align(Alignment.Center)) {
                    actionCenter()
                }
            }

            if (PlayerShortcut.LOCK_CONTROLS in config.visibleShortcuts) {
                FilledTonalIconButton(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(42.dp),
                    shape = CircleShape,
                    colors = playerControlButtonColors(active = false),
                    onClick = onToggleLock,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = stringResource(R.string.lock_controls),
                    )
                }
            }

            if (onEnterPip != null) {
                FilledTonalIconButton(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(42.dp),
                    shape = CircleShape,
                    colors = playerControlButtonColors(active = false),
                    onClick = onEnterPip,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = stringResource(R.string.pip_title),
                    )
                }
            }
        }
    }
}

/**
 * Position / duration, tap to show the time left. Its own composable: the position changes every
 * 200 ms while playing, and read in the bottom controls it recomposed all of them.
 */
@Composable
private fun PlayerTimeLabel(playerState: VideoPlayerState) {
    val primaryStyle = MaterialTheme.typography.labelLarge.tabular()
    val secondaryStyle = MaterialTheme.typography.bodyMedium.tabular()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { playerState.showRemainingTime = !playerState.showRemainingTime }
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = if (playerState.showRemainingTime) playerState.remainingFormatted else playerState.positionFormatted,
            style = primaryStyle,
            color = Color.White,
        )
        Text(
            text = " / ",
            style = secondaryStyle,
            color = Color.White.copy(alpha = 0.68f),
        )
        Text(
            text = playerState.durationFormatted,
            style = secondaryStyle,
            color = Color.White.copy(alpha = 0.78f),
        )
    }
}

/** The seek bar, reading the position here so only it recomposes as the video plays. */
@Composable
private fun PlayerStateSeekbar(
    playerState: VideoPlayerState,
    onSeek: (Long) -> Unit,
    sponsorSegments: List<SponsorSegment>,
    onDraggingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    MaterialYouPlayerSeekbar(
        positionMs = playerState.positionMs,
        durationMs = playerState.durationMs,
        onSeek = onSeek,
        sponsorSegments = sponsorSegments,
        onDraggingChange = onDraggingChange,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialYouPlayerSeekbar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    sponsorSegments: List<SponsorSegment> = emptyList(),
    onDraggingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val latestOnDraggingChange by rememberUpdatedState(onDraggingChange)
    DisposableEffect(Unit) {
        onDispose {
            if (isDragging) latestOnDraggingChange(false)
        }
    }

    val currentFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val sliderValue = if (isDragging) dragProgress else currentFraction

    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveTrackColor = Color.White.copy(alpha = 0.34f)
    val trackHeight = 8.dp
    val trackThumbGapWidth = 12.dp
    // Both track parts are drawn with this one path (a new one twice per frame before).
    val trackPath = remember { Path() }

    Slider(
        value = sliderValue,
        valueRange = 0f..1f,
        onValueChange = {
            if (!isDragging) {
                isDragging = true
                latestOnDraggingChange(true)
            }
            dragProgress = it
        },
        onValueChangeFinished = {
            isDragging = false
            latestOnDraggingChange(false)
            onSeek((dragProgress * durationMs).toLong())
        },
        modifier = modifier.height(28.dp),
        thumb = {
            val thumbWidth by animateDpAsState(if (isDragging) 8.dp else 4.dp, label = "thumbW")
            val thumbHeight by animateDpAsState(if (isDragging) 24.dp else 20.dp, label = "thumbH")
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .clip(CircleShape)
                    .background(primaryColor),
            )
        },
        track = { sliderState ->
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight),
            ) {
                val playedFraction = sliderState.value.coerceIn(0f, 1f)
                val playedPixels = size.width * playedFraction
                val endCornerRadius = size.height / 2f
                val insideCornerRadius = 2.dp.toPx()
                val gapHalf = trackThumbGapWidth.toPx() / 2f
                val leftEnd = (playedPixels - gapHalf).coerceIn(0f, size.width)
                val rightStart = (playedPixels + gapHalf).coerceIn(0f, size.width)

                // Inactive track (right side) + SponsorBlock segments clipped cleanly inside the rounded track pill.
                if (rightStart < size.width) {
                    drawTrackPartWithSegments(
                        path = trackPath,
                        startX = rightStart,
                        endX = size.width,
                        color = inactiveTrackColor,
                        startCornerRadius = insideCornerRadius,
                        endCornerRadius = endCornerRadius,
                        sponsorSegments = sponsorSegments,
                        durationMs = durationMs,
                    )
                }

                // Active track (left side) + SponsorBlock segments clipped cleanly inside the rounded track pill.
                if (leftEnd > 0f) {
                    drawTrackPartWithSegments(
                        path = trackPath,
                        startX = 0f,
                        endX = leftEnd,
                        color = primaryColor,
                        startCornerRadius = endCornerRadius,
                        endCornerRadius = insideCornerRadius,
                        sponsorSegments = sponsorSegments,
                        durationMs = durationMs,
                    )
                }
            }
        },
    )
}

/**
 * Draws one rounded half of the seekbar track and clips any intersecting SponsorBlock segments
 * strictly inside its rounded pill bounds so segments never bleed past rounded ends or across
 * the active thumb gap.
 */
private fun DrawScope.drawTrackPartWithSegments(
    path: Path,
    startX: Float,
    endX: Float,
    color: Color,
    startCornerRadius: Float,
    endCornerRadius: Float,
    sponsorSegments: List<SponsorSegment>,
    durationMs: Long,
) {
    val partWidth = endX - startX
    if (partWidth <= 0f) return
    val startCorner = CornerRadius(startCornerRadius, startCornerRadius)
    val endCorner = CornerRadius(endCornerRadius, endCornerRadius)
    val track = RoundRect(
        rect = Rect(Offset(startX, 0f), size = Size(partWidth, size.height)),
        topLeft = startCorner,
        topRight = endCorner,
        bottomRight = endCorner,
        bottomLeft = startCorner,
    )
    path.reset()
    path.addRoundRect(track)
    drawPath(path = path, color = color)

    if (sponsorSegments.isEmpty() || durationMs <= 0L) return
    val duration = durationMs.toFloat()
    clipPath(path) {
        sponsorSegments.forEach { segment ->
            val segStart = (size.width * (segment.startMs / duration).coerceIn(0f, 1f)).coerceIn(startX, endX)
            val segEnd = (size.width * (segment.endMs / duration).coerceIn(0f, 1f)).coerceIn(startX, endX)
            if (segEnd > segStart) {
                drawRect(
                    color = segment.color,
                    topLeft = Offset(segStart, 0f),
                    size = Size(segEnd - segStart, size.height),
                )
            }
        }
    }
}

@Composable
fun VerticalProgressIndicatorView(
    feedback: VerticalGestureFeedback,
    modifier: Modifier = Modifier,
) {
    val icon = when (feedback.type) {
        VerticalGestureType.BRIGHTNESS -> {
            when {
                feedback.percentage > 66 -> Icons.Rounded.BrightnessHigh
                feedback.percentage > 33 -> Icons.Rounded.BrightnessMedium
                else -> Icons.Rounded.BrightnessLow
            }
        }
        VerticalGestureType.VOLUME -> {
            when {
                feedback.percentage > 66 -> Icons.AutoMirrored.Rounded.VolumeUp
                feedback.percentage > 33 -> Icons.AutoMirrored.Rounded.VolumeDown
                feedback.percentage > 0 -> Icons.AutoMirrored.Rounded.VolumeMute
                else -> Icons.AutoMirrored.Rounded.VolumeOff
            }
        }
    }

    Surface(
        modifier = modifier
            .heightIn(max = 228.dp)
            .width(50.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "${feedback.percentage}%",
                style = MaterialTheme.typography.labelMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(12.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight((feedback.percentage / 100f).coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun DoubleTapSeekBubble(
    feedback: DoubleTapFeedback,
    modifier: Modifier = Modifier,
) {
    val isLeft = feedback.side == SeekSide.LEFT
    val icon = if (isLeft) Icons.Rounded.Replay10 else Icons.Rounded.Forward10
    val text = "${if (isLeft) "-" else "+"}${feedback.seconds}s"

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

/** The jump of a sideways seek swipe and where it lands, like Next Player: "+00:15" over "[12:34]". */
@Composable
fun SwipeSeekLabel(
    feedback: SwipeSeekFeedback,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Text(
            text = swipeSeekLabel(feedback.amountMs, feedback.targetMs),
            style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
        )
    }
}

@Composable
fun LongPressSpeedPill(
    speed: Float = 2.0f,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.fast_playback_speed, speed),
                style = MaterialTheme.typography.labelLarge.tabular().copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}
