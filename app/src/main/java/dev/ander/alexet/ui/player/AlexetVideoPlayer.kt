package dev.ander.alexet.ui.player

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.aspectRatio
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import dev.ander.alexet.R
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import dev.ander.alexet.ui.components.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.res.stringResource
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.theme.AlexetTheme
import dev.ander.alexet.ui.theme.SystemBarAppearance
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.sync.withLock
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.SubtitleView
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.integration.rememberAnderLineConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.isActive

@OptIn(UnstableApi::class)
@Composable
fun AlexetVideoPlayer(
    media: GalleryMedia,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onBack: () -> Unit,
    externalPlayerAvailable: Boolean,
    onPlayElsewhere: () -> Unit,
    onShare: () -> Unit,
    onDetails: () -> Unit,
    onEdit: (() -> Unit)? = {},
    hasPrevious: Boolean = false,
    hasNext: Boolean = false,
    onPrevious: () -> Unit = {},
    onNext: () -> Unit = {},
    playerConfig: dev.ander.alexet.integration.AnderLineConfig? = null,
    /** Shown with the controls, just under the title / under the seek bar. */
    topArrow: (@Composable () -> Unit)? = null,
    bottomArrow: (@Composable () -> Unit)? = null,
    /** Starts playing as soon as it is loaded (not after a return to a paused video). */
    autoplay: Boolean = false,
    /** A sideways swipe seeks. */
    horizontalSeek: Boolean = false,
    /** An (i) button after the shortcuts opens the details (in place of the arrow under the title). */
    infoButton: Boolean = false,
    /** Speed, loop and screen proportions come from (and are saved to) the config, for every video. */
    rememberState: Boolean = false,
    /** Saves a change of the player's config. */
    onUpdatePlayerConfig: ((dev.ander.alexet.integration.AnderLineConfig) -> dev.ander.alexet.integration.AnderLineConfig) -> Unit = {},
    /** Keeps the window's orientation from before the rotate button; null: given back when this player goes. */
    orientationKeeper: ScreenOrientationKeeper? = null,
    /** The viewer's one player, taken by this page instead of building (and releasing) its own. */
    sharedPlayer: SharedVideoPlayer? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // Read from the settings only when no config is given (the gallery always gives one).
    val fallbackConfig = if (playerConfig == null) rememberAnderLineConfig() else null
    // Audio: no picture, so no brightness swipe (that side changes the volume too).
    val isAudio = media.isAudio
    // Remembered: a new copy on every recomposition kept everything that takes it from skipping.
    val config = remember(playerConfig, fallbackConfig, isAudio) {
        (playerConfig ?: fallbackConfig!!).let { if (isAudio) it.copy(enableBrightnessSwipeGesture = false) else it }
    }
    val playerState = rememberVideoPlayerState(media.id) {
        if (rememberState) {
            playbackSpeed = config.rememberedSpeed
            contentScale = runCatching { VideoContentScale.valueOf(config.rememberedContentScale) }.getOrDefault(VideoContentScale.FIT)
        }
    }

    // Where playback was when the app went to the background: a killed process starts there again.
    var savedPositionMs by androidx.compose.runtime.saveable.rememberSaveable(media.id) { androidx.compose.runtime.mutableLongStateOf(0L) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showScaleSheet by remember { mutableStateOf(false) }
    var isLooping by androidx.compose.runtime.saveable.rememberSaveable(media.id) { mutableStateOf(rememberState && config.rememberedLoop) }
    var showShortcuts by remember { mutableStateOf(false) }
    var isSeekbarDragging by remember { mutableStateOf(false) }
    var topMenuExpanded by remember { mutableStateOf(false) }
    // The playback buttons' position being edited (not saved until done), null when not editing.
    var editingButtons by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    val editingWasPlaying = remember { booleanArrayOf(false) }
    val swipeSeekWasPlaying = remember { booleanArrayOf(false) }
    val ownOrientationKeeper = remember { ScreenOrientationKeeper() }
    val rotationKeeper = orientationKeeper ?: ownOrientationKeeper
    var playPauseFlash by remember { mutableStateOf<PlayPauseFlash?>(null) }
    var playPauseFlashKey by remember { androidx.compose.runtime.mutableIntStateOf(0) }

    val isEncryptedVideo = remember(media.absolutePath) {
        media.absolutePath?.endsWith(dev.ander.alexet.data.SecureFolderManager.ENC_EXTENSION) == true
    }

    // The small window over other apps: the video alone, opened with the player's button.
    val activity = remember(context) { context.findActivity() }
    if (orientationKeeper == null) {
        DisposableEffect(Unit) { onDispose { ownOrientationKeeper.restore(activity) } }
    }
    val inPip by PictureInPicture.active.collectAsStateWithLifecycle()
    val pipSupported = remember(context) { PictureInPicture.isSupported(context) }
    val pipButtonShown = config.pipButton && pipSupported && !isAudio && !isEncryptedVideo && activity != null
    // Set while the window opens: the pause that comes with it must not stop the video.
    val pipOpening = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    // Sound after the app is left. Never for private videos: their folder locks with the app.
    val backgroundAllowed by androidx.compose.runtime.rememberUpdatedState(config.autoBackgroundPlay && !isEncryptedVideo)

    // The private folder of this video is open. A lock (app left, folder left) turns it off: the
    // player then drops the video, and its decrypted bytes are wiped, instead of resuming
    // without the password when the app comes back.
    val unlockedPaths by dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.collectAsState()
    val folderUnlocked = remember(unlockedPaths, media.absolutePath) {
        isEncryptedVideo && isPathUnlocked(media.absolutePath, unlockedPaths)
    }

    val playerHolder = remember(media.id, media.uri) {
        object : androidx.compose.runtime.RememberObserver {
            /** This page's hold on the viewer's shared player. */
            val token = Any()
            // Audio focus: other sound pauses while it plays, a call pauses it; unplugged
            // headphones pause it (it may play on in the background).
            private val attributes = androidx.media3.common.AudioAttributes.Builder()
                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                .setContentType(
                    if (media.isAudio) androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC
                    else androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE,
                )
                .build()
            // Application context: the player may live on in its own threads after the screen.
            private val build = { appContext: Context ->
                ExoPlayer.Builder(appContext)
                    .setLoadControl(localLoadControl(isAudio = media.isAudio))
                    .experimentalSetDynamicSchedulingEnabled(true)
                    .setAudioAttributes(attributes, true)
                    .setHandleAudioBecomingNoisy(true)
                    .build()
            }
            val player: ExoPlayer = (
                sharedPlayer?.acquire(token, build)?.also { it.setAudioAttributes(attributes, true) }
                    ?: build(context.applicationContext)
                ).apply {
                val filePath = media.absolutePath
                val file = if (filePath != null) java.io.File(filePath) else null
                val isEnc = file != null && file.name.endsWith(dev.ander.alexet.data.SecureFolderManager.ENC_EXTENSION)
                if (!isEnc) {
                    // The title shows in the media notification.
                    setMediaItem(
                        MediaItem.Builder()
                            .setUri(media.uri)
                            .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(media.displayName).build())
                            .build(),
                    )
                    prepare()
                }
                // Plays at once only in the player mode, and not when it comes back after a
                // process restart (it was left paused at the saved position).
                playWhenReady = autoplay && savedPositionMs == 0L
            }
            private var released = false
            override fun onRemembered() {}
            override fun onForgotten() { doRelease() }
            override fun onAbandoned() { doRelease() }
            private fun doRelease() {
                if (!released) {
                    released = true
                    if (sharedPlayer != null) {
                        // Kept for the next page; cleared only if this page still holds it.
                        sharedPlayer.handBack(token)
                    } else {
                        dev.ander.alexet.integration.BackgroundPlayback.stop(context, player)
                        player.clearMediaItems()
                        player.release()
                    }
                }
            }
        }
    }
    val exoPlayer = playerHolder.player
    /** This page still holds the player (with a shared one, the next page may have taken it). */
    val holdsPlayer = { sharedPlayer == null || sharedPlayer.isHeldBy(playerHolder.token) }

    // A speed or loop restored after a process restart is applied to the new player.
    LaunchedEffect(playerHolder) {
        if (playerState.playbackSpeed != 1f) exoPlayer.playbackParameters = PlaybackParameters(playerState.playbackSpeed)
        if (isLooping) exoPlayer.repeatMode = Player.REPEAT_MODE_ONE
    }

    LaunchedEffect(media.id, media.uri, playerHolder, folderUnlocked) {
        if (!isEncryptedVideo && savedPositionMs > 0L) exoPlayer.seekTo(savedPositionMs)
        if (isEncryptedVideo) {
            val file = media.absolutePath?.let { java.io.File(it) } ?: return@LaunchedEffect
            // Looks the folder up on disk (canonical paths): not on the main thread.
            val key = if (folderUnlocked) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    dev.ander.alexet.data.SecureFolderManager.getActiveKeyForFile(file)
                }
            } else {
                null
            }
            if (key == null) {
                // Locked: nothing of the video stays loaded (a stream would go on decrypting).
                if (holdsPlayer()) {
                    exoPlayer.playWhenReady = false
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                }
                return@LaunchedEffect
            }
            val origName = file.name.removeSuffix(dev.ander.alexet.data.SecureFolderManager.ENC_EXTENSION)
            val mime = dev.ander.alexet.data.NomediaScanner.mimeOf(java.io.File(origName)) ?: "video/mp4"
            val mediaItem = MediaItem.Builder()
                .setUri(media.uri)
                .setMimeType(mime)
                .build()
            val streamable = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                EncryptedVideoDataSource.canStream(file, key)
            }
            if (streamable) {
                if (!holdsPlayer()) return@LaunchedEffect
                if (!isPathUnlocked(file.absolutePath, dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.value)) {
                    exoPlayer.playWhenReady = false
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                    return@LaunchedEffect
                }
                // Decrypted chunk by chunk while playing: nothing large is held in memory.
                val mediaSource = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory {
                    EncryptedVideoDataSource(file, key)
                }.createMediaSource(mediaItem)
                exoPlayer.setMediaSource(mediaSource)
                exoPlayer.prepare()
                if (savedPositionMs > 0L) exoPlayer.seekTo(savedPositionMs)
                // Watch for vault lock directly so background lockAll() clears the stream and
                // wipes cached chunks even while WindowRecomposer is paused in ON_STOP.
                dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.first { paths ->
                    !isPathUnlocked(file.absolutePath, paths)
                }
                if (holdsPlayer()) {
                    exoPlayer.playWhenReady = false
                    exoPlayer.stop()
                    exoPlayer.clearMediaItems()
                }
                return@LaunchedEffect
            }
            // Older (version 1) files can only be decrypted whole: one at a time, and only if they
            // fit, or swiping through several large videos ran out of memory.
            val plainSize = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                dev.ander.alexet.data.SecureFolderManager.plaintextSize(file)
            }
            if (plainSize > LEGACY_DECRYPT_LIMIT_BYTES) {
                android.widget.Toast.makeText(
                    context,
                    context.getString(R.string.secure_video_ram_limit_error),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
                return@LaunchedEffect
            }
            // Private copy owned by this player; kept out of the RAM cache so it cannot be wiped mid-playback
            val bytes = legacyDecryptLock.withLock {
                if (!holdsPlayer() || !isPathUnlocked(file.absolutePath, dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.value)) {
                    return@LaunchedEffect
                }
                var decrypted: ByteArray? = null
                try {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        dev.ander.alexet.data.SecureRamCache.getOrDecrypt(file, key, cache = false).also { decrypted = it }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    // Swiped away while decrypting: the finished copy is nobody's, wipe it off Main.
                    decrypted?.let { dev.ander.alexet.data.SecureRamCache.wipeAsync(it) }
                    throw e
                }
            }
            if (bytes != null) {
                val stillUnlocked = isPathUnlocked(file.absolutePath, dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.value)
                if (!holdsPlayer() || !stillUnlocked) {
                    if (holdsPlayer() && !stillUnlocked) {
                        exoPlayer.playWhenReady = false
                        exoPlayer.stop()
                        exoPlayer.clearMediaItems()
                    }
                    dev.ander.alexet.data.SecureRamCache.wipeAsync(bytes)
                    return@LaunchedEffect
                }
                val dataSourceFactory = androidx.media3.datasource.DataSource.Factory {
                    androidx.media3.datasource.ByteArrayDataSource(bytes)
                }
                val mediaSource = androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(mediaItem)
                try {
                    exoPlayer.setMediaSource(mediaSource)
                    exoPlayer.prepare()
                    if (savedPositionMs > 0L) exoPlayer.seekTo(savedPositionMs)
                    // Wake immediately on lockAll() / lockFolder() even while stopped (when
                    // WindowRecomposer pauses recomposition) so plaintext bytes are wiped at once.
                    dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.first { paths ->
                        !isPathUnlocked(file.absolutePath, paths)
                    }
                } finally {
                    // Locked or disposed: the player lets go of the bytes first, then the decrypted
                    // video is wiped from RAM. A shared player already taken by the next page was
                    // cleared then (no longer holding these bytes).
                    runCatching {
                        if (holdsPlayer()) {
                            exoPlayer.playWhenReady = false
                            exoPlayer.stop()
                            exoPlayer.clearMediaItems()
                        }
                    }
                    dev.ander.alexet.data.SecureRamCache.wipeAsync(bytes)
                }
            } else {
                android.widget.Toast.makeText(
                    context,
                    context.getString(R.string.secure_video_ram_limit_error),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    var lifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    // Attach Lifecycle observer
    DisposableEffect(lifecycleOwner, playerHolder) {
        // Once the app is left the player gives its (hardware) decoder back, and on return it
        // loads again where it was, paused. Two exceptions: the small window plays on, and with
        // background playback a playing video goes on as sound only, with the media notification.
        var stoppedInBackground = false
        var playingInBackground = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    savedPositionMs = exoPlayer.currentPosition
                    val toPip = !isEncryptedVideo && (pipOpening.getAndSet(false) || activity?.isInPictureInPictureMode == true)
                    when {
                        toPip -> Unit
                        backgroundAllowed && exoPlayer.isPlaying &&
                            dev.ander.alexet.integration.BackgroundPlayback.start(context, exoPlayer) -> playingInBackground = true
                        else -> exoPlayer.pause()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    lifecycleStarted = false
                    savedPositionMs = exoPlayer.currentPosition
                    if (playingInBackground) {
                        // Nobody sees the picture: it is not decoded (battery), only the sound, with offload.
                        exoPlayer.setVideoTrackDisabled(true, offload = true)
                    } else {
                        exoPlayer.playWhenReady = false
                        runCatching { exoPlayer.setForegroundMode(false) }
                        exoPlayer.stop()
                        stoppedInBackground = true
                    }
                }
                Lifecycle.Event.ON_START -> {
                    lifecycleStarted = true
                    if (playingInBackground) {
                        exoPlayer.setVideoTrackDisabled(false, offload = false)
                    } else if (stoppedInBackground) {
                        stoppedInBackground = false
                        if (sharedPlayer != null) runCatching { exoPlayer.setForegroundMode(true) }
                        if (isEncryptedVideo && !isPathUnlocked(media.absolutePath, dev.ander.alexet.data.SecureFolderManager.unlockedFolderPaths.value)) {
                            // Vault locked while stopped: drop the video immediately before
                            // Compose recomposes so no locked frame can decrypt or render.
                            if (holdsPlayer()) {
                                exoPlayer.playWhenReady = false
                                exoPlayer.stop()
                                exoPlayer.clearMediaItems()
                            }
                        } else if (holdsPlayer() && exoPlayer.mediaItemCount > 0) {
                            // Nothing to load when the video was dropped meanwhile (its folder locked).
                            exoPlayer.prepare()
                            exoPlayer.seekTo(savedPositionMs)
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> if (playingInBackground) {
                    // Back in the app: the notification goes, the video plays on here.
                    playingInBackground = false
                    dev.ander.alexet.integration.BackgroundPlayback.stop(context, exoPlayer)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (playingInBackground) {
                exoPlayer.setVideoTrackDisabled(false)
                dev.ander.alexet.integration.BackgroundPlayback.stop(context, exoPlayer)
            }
        }
    }

    // The small window's play / pause button.
    if (inPip && !isEncryptedVideo) {
        DisposableEffect(playerHolder) {
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(c: Context, intent: android.content.Intent) {
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                    } else {
                        if (playerState.isEnded) exoPlayer.seekTo(0L)
                        exoPlayer.play()
                    }
                }
            }
            androidx.core.content.ContextCompat.registerReceiver(
                context,
                receiver,
                android.content.IntentFilter(PictureInPicture.ACTION_PLAY_PAUSE),
                androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            onDispose { context.unregisterReceiver(receiver) }
        }
    }

    // SponsorBlock segments of this video, read from its chapters.
    var sponsorSegments by remember(playerHolder) { mutableStateOf(emptyList<SponsorSegment>()) }
    val autoSkipCategories by androidx.compose.runtime.rememberUpdatedState(
        if (config.sponsorBlockEnabled) config.sponsorBlockAutoSkip else emptySet(),
    )
    val sponsorBlockSkipper = remember(playerHolder) {
        SponsorBlockSkipper(
            player = exoPlayer,
            autoSkip = { autoSkipCategories },
            onSegmentsChanged = { sponsorSegments = it },
            onSkipped = { category ->
                android.widget.Toast.makeText(
                    context,
                    context.getString(R.string.sponsorblock_skipped, context.getString(category.nameRes)),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }
    // Video size for the "original" (pixel for pixel) scale mode.
    var videoPixels by remember(playerHolder) { mutableStateOf<androidx.media3.common.VideoSize?>(null) }
    // (audio tracks, subtitle tracks) of the current video, for the track shortcuts.
    var trackCounts by remember(playerHolder) { mutableStateOf(0 to 0) }
    var subtitlesActive by remember(playerHolder) { mutableStateOf(false) }
    // The video's still frame (the one the page showed while swiping to it) stays until the player
    // draws its first frame: the page no longer goes black in between.
    var firstFrameShown by remember(playerHolder) { mutableStateOf(false) }

    // Single combined ExoPlayer listener + SponsorBlock registration (replaces 5 separate DisposableEffects).
    DisposableEffect(playerHolder) {
        fun updateTracks(tracks: androidx.media3.common.Tracks) {
            // Counted like cycleTrack picks them (playable only), or the button could do nothing.
            trackCounts = tracks.groups.count { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSupported } to
                tracks.groups.count { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT && it.isSupported }
            subtitlesActive = tracks.groups.any { it.type == androidx.media3.common.C.TRACK_TYPE_TEXT && it.isSelected }
        }
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playerState.isPlaying = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                playerState.isBuffering = playbackState == Player.STATE_BUFFERING
                playerState.isEnded = playbackState == Player.STATE_ENDED
                val dur = exoPlayer.duration
                if (dur > 0L) {
                    playerState.durationMs = dur
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                playerState.positionMs = newPosition.positionMs
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                videoPixels = videoSize.takeIf { it.width > 0 && it.height > 0 }
            }

            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
                updateTracks(tracks)
            }

            override fun onRenderedFirstFrame() {
                firstFrameShown = true
            }
        }
        videoPixels = exoPlayer.videoSize.takeIf { it.width > 0 && it.height > 0 }
        updateTracks(exoPlayer.currentTracks)
        exoPlayer.addListener(listener)
        exoPlayer.addListener(sponsorBlockSkipper)

        onDispose {
            exoPlayer.removeListener(sponsorBlockSkipper)
            exoPlayer.removeListener(listener)
            // Released once, by the remembered holder (it also clears the media items first).
            if (playerState.windowBrightnessOverridden) {
                restoreWindowBrightness(context)
                playerState.windowBrightnessOverridden = false
                playerState.gestureBrightness = -1f
            }
        }
    }
    val shownSegments = if (config.sponsorBlockEnabled) sponsorSegments else emptyList()
    val currentSegment by remember(shownSegments, playerState) {
        androidx.compose.runtime.derivedStateOf {
            shownSegments.skippableSegmentAt(playerState.positionMs, playerState.durationMs)
        }
    }

    // Periodic progress ticker: only runs while controls are visible in foreground (no 5 Hz wakeups
    // during full-screen playback, PiP, or screen-off background audio).
    val pollUi = controlsVisible && !inPip && lifecycleStarted
    LaunchedEffect(playerHolder, playerState.isPlaying, pollUi) {
        if (pollUi) {
            playerState.positionMs = exoPlayer.currentPosition
            val dur = exoPlayer.duration
            if (dur > 0L) playerState.durationMs = dur
        }
        if (!playerState.isPlaying) return@LaunchedEffect
        if (pollUi) {
            while (isActive && playerState.isPlaying) {
                playerState.positionMs = exoPlayer.currentPosition
                val dur = exoPlayer.duration
                if (dur > 0L) playerState.durationMs = dur
                sponsorBlockSkipper.skipSegmentReached()
                delay(200L)
            }
        }
    }

    // When controls are hidden or playing in background, schedule exact ExoPlayer PlayerMessages
    // at every SponsorBlock segment's start and end so both auto-skip and manual SponsorSkipButton
    // stay in sync without waking up 5 times per second.
    DisposableEffect(playerHolder, playerState.isPlaying, pollUi, shownSegments, config.sponsorBlockAutoSkip) {
        if (pollUi || !playerState.isPlaying || shownSegments.isEmpty()) {
            return@DisposableEffect onDispose {}
        }
        val initialDur = exoPlayer.duration
        if (initialDur > 0L) playerState.durationMs = initialDur
        playerState.positionMs = exoPlayer.currentPosition
        // Handle segments already entered (e.g. startMs == 0L or chapters arriving after playback starts).
        sponsorBlockSkipper.skipSegmentReached()
        playerState.positionMs = exoPlayer.currentPosition

        val autoSkipCats = config.sponsorBlockAutoSkip
        val messages = ArrayList<androidx.media3.exoplayer.PlayerMessage>(shownSegments.size * 2)
        for (seg in shownSegments) {
            val isAutoSkip = seg.categories.any { it in autoSkipCats }
            val startPos = seg.startMs.coerceAtLeast(0L)
            val startMsg = exoPlayer.createMessage { _, _ ->
                val dur = exoPlayer.duration
                if (dur > 0L) playerState.durationMs = dur
                if (isAutoSkip) {
                    sponsorBlockSkipper.skipSegmentReached(minPositionMs = startPos)
                }
                val pos = exoPlayer.currentPosition
                playerState.positionMs = if (
                    pos < startPos &&
                    startPos - pos <= SponsorBlockSkipper.MESSAGE_POSITION_LAG_MS
                ) {
                    startPos
                } else {
                    pos
                }
            }
                .setLooper(exoPlayer.applicationLooper)
                .setPosition(startPos)
                .setDeleteAfterDelivery(false)
                .send()
            messages += startMsg

            val endPos = seg.endMs.coerceAtLeast(startPos)
            val endMsg = exoPlayer.createMessage { _, _ ->
                val dur = exoPlayer.duration
                if (dur > 0L) playerState.durationMs = dur
                val pos = exoPlayer.currentPosition
                playerState.positionMs = if (
                    pos < endPos &&
                    endPos - pos <= SponsorBlockSkipper.MESSAGE_POSITION_LAG_MS
                ) {
                    endPos
                } else {
                    pos
                }
            }
                .setLooper(exoPlayer.applicationLooper)
                .setPosition(endPos)
                .setDeleteAfterDelivery(false)
                .send()
            messages += endMsg
        }
        onDispose {
            messages.forEach { runCatching { it.cancel() } }
        }
    }

    // Auto-hide controls when playing (paused while dragging seekbar or interacting with menus/sheets).
    val autoHideDelayMs = (config.controllerAutoHideTimeout * 1000L).coerceAtLeast(2000L)
    val autoHidePaused = playerState.controlsLocked ||
        editingButtons != null ||
        isSeekbarDragging ||
        topMenuExpanded ||
        showSpeedSheet ||
        showScaleSheet ||
        showShortcuts
    LaunchedEffect(controlsVisible, playerState.isPlaying, autoHidePaused) {
        if (controlsVisible && playerState.isPlaying && !autoHidePaused) {
            delay(autoHideDelayMs)
            onToggleControls()
        }
    }

    // The video's shape as shown (the player turns rotated videos itself).
    val pipWidth = videoPixels?.let { v -> (v.width * v.pixelWidthHeightRatio).toInt() } ?: 0
    val pipHeight = videoPixels?.height ?: 0
    if (!isEncryptedVideo && (pipButtonShown || inPip)) {
        LaunchedEffect(inPip, playerState.isPlaying, pipWidth, pipHeight) {
            // Ready before the window opens, and kept up to date while it is shown.
            runCatching {
                activity?.setPictureInPictureParams(PictureInPicture.params(context, pipWidth, pipHeight, playerState.isPlaying))
            }
        }
    }
    val enterPip: (() -> Unit)? = if (pipButtonShown) {
        {
            pipOpening.set(true)
            val opened = PictureInPicture.enter(activity, PictureInPicture.params(context, pipWidth, pipHeight, playerState.isPlaying))
            if (!opened) pipOpening.set(false)
        }
    } else {
        null
    }
    // Previous / play / next, placed by the caller (their saved position, or the editor's preview).
    val centerControls: @Composable (Modifier) -> Unit = { placement ->
        VideoPlayerCenterControls(
            isPlaying = playerState.isPlaying,
            isBuffering = playerState.isBuffering,
            hasPrevious = hasPrevious,
            hasNext = hasNext,
            onPlayPause = {
                if (playerState.isPlaying) {
                    exoPlayer.pause()
                } else {
                    if (playerState.isEnded) {
                        exoPlayer.seekTo(0L)
                    }
                    exoPlayer.play()
                }
            },
            onPrevious = onPrevious,
            onNext = onNext,
            modifier = placement,
        )
    }

    val scale = playerState.contentScale
    val density = androidx.compose.ui.platform.LocalDensity.current
    val surfaceModifier = when {
        scale.forcedAspect != null -> Modifier.aspectRatio(scale.forcedAspect)
        scale.pixelExact && videoPixels != null -> with(density) {
            val v = videoPixels!!
            val (w, h) = if (v.unappliedRotationDegrees == 90 || v.unappliedRotationDegrees == 270) v.height to v.width else v.width to v.height
            Modifier.requiredSize((w * v.pixelWidthHeightRatio).toDp(), h.toDp())
        }
        else -> Modifier.fillMaxSize()
    }

    // Always render player controls, HUD overlays, sheets, and dialogs in dark M3 Expressive.
    // Skip redundant nested AlexetTheme/dynamicDarkColorScheme when already inside a dark theme
    // (e.g. ViewerPane), while still guaranteeing dark system bar contrast.
    EnsureDarkPlayerTheme {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        if (isAudio) {
            AudioVisual(
                media = media,
                isPlaying = playerState.isPlaying,
                isBuffering = playerState.isBuffering,
                isEnded = playerState.isEnded,
                speed = playerState.playbackSpeed,
                onReplay = {
                    exoPlayer.seekTo(0L)
                    exoPlayer.play()
                },
                modifier = Modifier.fillMaxSize(),
            )
            // The screen stays on while it plays (screen off would pause it, as for videos).
            val view = androidx.compose.ui.platform.LocalView.current
            DisposableEffect(view, playerState.isPlaying) {
                view.keepScreenOn = playerState.isPlaying
                onDispose { view.keepScreenOn = false }
            }
        } else
        // Lightweight video surface (AspectRatioFrameLayout + SurfaceView + SubtitleView):
        // avoids inflating PlayerView's hidden PlayerControlView (~30 views + RecyclerView).
        AndroidView(
            factory = { viewContext ->
                LightweightVideoSurface(viewContext).apply {
                    resizeMode = playerState.contentScale.resizeMode
                    attach(exoPlayer)
                }
            },
            onRelease = { view ->
                view.detach()
            },
            update = { view ->
                view.attach(exoPlayer)
                view.resizeMode = playerState.contentScale.resizeMode
                view.keepScreenOn = playerState.isPlaying
            },
            modifier = surfaceModifier,
        )
        if (!isAudio && !firstFrameShown) {
            dev.ander.alexet.ui.components.MediaThumbnail(
                media = media,
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                thumbnail = false,
                showPlayIcon = false,
                showDuration = false,
                shape = androidx.compose.ui.graphics.RectangleShape,
            )
        }

        if (!inPip) {
            // Gesture detector layer
            VideoPlayerGestureDetector(
                playerState = playerState,
                controlsVisible = controlsVisible,
                // While the buttons are moved, a tap hides nothing.
                onToggleControls = if (editingButtons == null) onToggleControls else ({}),
                config = config,
                horizontalSeek = horizontalSeek && editingButtons == null,
                // A gesture's last call can come after the page was left (its coroutine is
                // cancelled then): the shared player belongs to the next video by that time, so
                // nothing is done to it.
                onSwipeSeekStart = {
                    if (!holdsPlayer()) return@VideoPlayerGestureDetector 0L
                    // Paused while scrubbing (the frames follow the finger), resumed afterwards.
                    swipeSeekWasPlaying[0] = exoPlayer.playWhenReady
                    exoPlayer.pause()
                    exoPlayer.setScrubbingModeEnabled(true)
                    exoPlayer.currentPosition
                },
                onSwipeSeekPreview = { targetMs ->
                    if (!holdsPlayer()) return@VideoPlayerGestureDetector
                    exoPlayer.seekTo(targetMs)
                    playerState.positionMs = targetMs
                },
                onSwipeSeekEnd = { targetMs ->
                    if (!holdsPlayer()) return@VideoPlayerGestureDetector
                    exoPlayer.setScrubbingModeEnabled(false)
                    if (targetMs != null) {
                        exoPlayer.seekTo(targetMs)
                        playerState.positionMs = targetMs
                    }
                    if (swipeSeekWasPlaying[0]) exoPlayer.play()
                    swipeSeekWasPlaying[0] = false
                },
                onSeekRelative = { deltaMs ->
                    if (!holdsPlayer()) return@VideoPlayerGestureDetector
                    val dur = exoPlayer.duration
                    val maxPos = if (dur > 0L) dur else Long.MAX_VALUE
                    val newPos = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, maxPos)
                    exoPlayer.seekTo(newPos)
                    playerState.positionMs = newPos
                },
                onSetPlaybackSpeedTemporary = { tempSpeed ->
                    if (!holdsPlayer()) return@VideoPlayerGestureDetector
                    val targetSpeed = tempSpeed ?: playerState.playbackSpeed
                    exoPlayer.playbackParameters = PlaybackParameters(targetSpeed)
                },
                onTogglePlayPause = {
                    val nowPlaying = !playerState.isPlaying
                    if (playerState.isPlaying) {
                        exoPlayer.pause()
                    } else {
                        if (playerState.isEnded) exoPlayer.seekTo(0L)
                        exoPlayer.play()
                    }
                    playPauseFlash = if (nowPlaying) PlayPauseFlash.PLAY else PlayPauseFlash.PAUSE
                    playPauseFlashKey++
                },
                modifier = Modifier.fillMaxSize(),
            )

            // A double tap in the middle: the new state flashes in the centre.
            PlayPauseFlashIcon(
                flash = playPauseFlash,
                key = playPauseFlashKey,
                modifier = Modifier.align(Alignment.Center),
            )

            // Visual Gesture Feedback Indicators
            GestureFeedbackOverlays(playerState, longPressSpeed = config.longPressControlsSpeed)

            // Full UI Controls Layer
            AnimatedVisibility(
                visible = controlsVisible && !playerState.controlsLocked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize(),
            ) {
                // No dimming layer over the picture while the controls show.
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (editingButtons == null) VideoPlayerTopControls(
                        title = media.displayName,
                        config = config,
                        contentScale = playerState.contentScale,
                        playbackSpeed = playerState.playbackSpeed,
                        isLooping = isLooping,
                        onBack = onBack,
                        onOpenSpeedSheet = { showSpeedSheet = true },
                        onOpenScaleSheet = if (isAudio) null else ({ showScaleSheet = true }),
                        onToggleLoop = {
                            isLooping = !isLooping
                            exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            if (rememberState) {
                                val loop = isLooping
                                onUpdatePlayerConfig { it.copy(rememberedLoop = loop) }
                            }
                        },
                        onPlayElsewhere = if (isAudio || isEncryptedVideo || !externalPlayerAvailable) null else ({
                            exoPlayer.pause()
                            onPlayElsewhere()
                        }),
                        onShare = onShare,
                        onDetails = onDetails,
                        onInfo = if (infoButton) onDetails else null,
                        onEdit = onEdit,
                        onCycleAudioTrack = if (trackCounts.first > 1) ({ cycleTrack(exoPlayer, androidx.media3.common.C.TRACK_TYPE_AUDIO, allowOff = false) }) else null,
                        onCycleSubtitles = if (trackCounts.second > 0) ({ cycleTrack(exoPlayer, androidx.media3.common.C.TRACK_TYPE_TEXT, allowOff = true) }) else null,
                        subtitlesActive = subtitlesActive,
                        backgroundPlay = config.autoBackgroundPlay,
                        // Private folders never play in the background: no switch there.
                        onToggleBackgroundPlay = if (isEncryptedVideo) null else ({
                            onUpdatePlayerConfig { it.copy(autoBackgroundPlay = !it.autoBackgroundPlay) }
                        }),
                        onRotateScreen = activity?.let { a -> { rotationKeeper.rotate(a) } },
                        onOpenShortcuts = { showShortcuts = true },
                        onOpenButtonsPosition = {
                            editingWasPlaying[0] = exoPlayer.playWhenReady
                            exoPlayer.pause()
                            editingButtons = config.controlButtonsX to config.controlButtonsY
                        },
                        belowTitle = topArrow,
                        menuExpanded = topMenuExpanded,
                        onMenuExpandedChange = { topMenuExpanded = it },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )

                    // While edited, the buttons are drawn by the editor (over its tap-to-finish layer).
                    if (editingButtons == null) {
                        centerControls(
                            Modifier.align(
                                BiasAlignment(positionToBias(config.controlButtonsX), positionToBias(config.controlButtonsY)),
                            ),
                        )
                    }

                    VideoPlayerBottomControls(
                        playerState = playerState,
                        config = config,
                        onSeek = { targetMs ->
                            exoPlayer.seekTo(targetMs)
                            playerState.positionMs = targetMs
                        },
                        onToggleLock = {
                            playerState.controlsLocked = !playerState.controlsLocked
                        },
                        sponsorSegments = shownSegments,
                        actionCenter = bottomArrow,
                        onEnterPip = enterPip,
                        onDraggingChange = { isSeekbarDragging = it },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            // Playback that reaches the end stops the ticker, so the position alone doesn't show it.
            currentSegment?.takeIf { !playerState.controlsLocked && !playerState.isEnded }?.let { segment ->
                SponsorSkipButton(
                    segment = segment,
                    controlsVisible = controlsVisible,
                    onSkip = {
                        val dur = exoPlayer.duration
                        val targetMs = (if (dur > 0L) segment.endMs.coerceAtMost(dur) else segment.endMs).coerceAtLeast(0L)
                        exoPlayer.seekTo(targetMs)
                    },
                    modifier = Modifier.align(Alignment.BottomEnd),
                )
            }

            // Locked controls single button
            if (controlsVisible && playerState.controlsLocked) {
                FilledTonalIconButton(
                    onClick = { playerState.controlsLocked = false },
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(24.dp)
                        .size(44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = stringResource(R.string.lock_controls),
                    )
                }
            }

            editingButtons?.let { (x, y) ->
                PlayerButtonsPositionEditor(
                    x = x,
                    y = y,
                    onChange = { newX, newY -> editingButtons = newX to newY },
                    onFinish = {
                        onUpdatePlayerConfig { it.copy(controlButtonsX = x, controlButtonsY = y) }
                        editingButtons = null
                        if (editingWasPlaying[0]) exoPlayer.play()
                        editingWasPlaying[0] = false
                    },
                    preview = { placement -> centerControls(placement) },
                )
            }
        }
    }

    // Modal Overlays
    if (showSpeedSheet && !inPip) {
        PlaybackSpeedSheet(
            currentSpeed = playerState.playbackSpeed,
            onSelectSpeed = { newSpeed ->
                playerState.playbackSpeed = newSpeed
                exoPlayer.playbackParameters = PlaybackParameters(newSpeed)
                if (rememberState) onUpdatePlayerConfig { it.copy(rememberedSpeed = newSpeed) }
            },
            onDismiss = { showSpeedSheet = false },
            // Slider steps: played at once, saved when the slide ends.
            onSlideSpeed = { newSpeed ->
                playerState.playbackSpeed = newSpeed
                exoPlayer.playbackParameters = PlaybackParameters(newSpeed)
            },
        )
    }

    if (showScaleSheet && !inPip) {
        VideoScaleSheet(
            currentScale = playerState.contentScale,
            onSelectScale = { newScale ->
                playerState.contentScale = newScale
                if (rememberState) onUpdatePlayerConfig { it.copy(rememberedContentScale = newScale.name) }
            },
            onDismiss = { showScaleSheet = false },
        )
    }

    if (showShortcuts && !inPip) {
        PlayerShortcutsDialog(
            shortcuts = config.visibleShortcuts,
            onChange = { shortcuts -> onUpdatePlayerConfig { it.copy(visibleShortcuts = shortcuts) } },
            onDismiss = { showShortcuts = false },
        )
    }
    }
}

/**
 * Ensures dark M3 Expressive styling and dark-background system bar contrast without re-resolving
 * `dynamicDarkColorScheme` on every video swipe when already hosted inside a dark theme (e.g. ViewerPane).
 */
@Composable
private fun EnsureDarkPlayerTheme(content: @Composable () -> Unit) {
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        SystemBarAppearance(darkBackground = true)
        content()
    } else {
        AlexetTheme(darkTheme = true, content = content)
    }
}

/**
 * What a gesture shows while it goes on (seek bubble, volume or brightness bar, swipe seek time,
 * long press speed). Its own composable: these change with every move of the finger, and read in
 * the player they recomposed all of it.
 */
@Composable
private fun BoxScope.GestureFeedbackOverlays(playerState: VideoPlayerState, longPressSpeed: Float) {
    playerState.activeDoubleTap?.let { feedback ->
        DoubleTapSeekBubble(
            feedback = feedback,
            modifier = Modifier
                .align(if (feedback.side == SeekSide.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 48.dp),
        )
    }

    playerState.activeVerticalGesture?.let { feedback ->
        VerticalProgressIndicatorView(
            feedback = feedback,
            modifier = Modifier
                .align(if (feedback.type == VerticalGestureType.BRIGHTNESS) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(horizontal = 32.dp),
        )
    }

    playerState.swipeSeek?.let { feedback ->
        SwipeSeekLabel(feedback = feedback, modifier = Modifier.align(Alignment.Center))
    }

    if (playerState.isLongPressSpeedActive) {
        LongPressSpeedPill(
            speed = longPressSpeed,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 16.dp),
        )
    }
}

private enum class PlayPauseFlash { PLAY, PAUSE }

/** The play or pause sign, shown big for a moment and faded out (each flash restarts it). */
@Composable
private fun PlayPauseFlashIcon(flash: PlayPauseFlash?, key: Int, modifier: Modifier = Modifier) {
    if (flash == null) return
    val lightMode = LocalLightMode.current
    val alpha = remember { androidx.compose.animation.core.Animatable(0f) }
    val scale = remember { androidx.compose.animation.core.Animatable(0.84f) }
    LaunchedEffect(key, lightMode) {
        alpha.snapTo(0.95f)
        scale.snapTo(if (lightMode) 1f else 0.84f)
        if (lightMode) {
            delay(360L)
            alpha.snapTo(0f)
        } else {
            kotlinx.coroutines.coroutineScope {
                launch { scale.animateTo(1.12f, androidx.compose.animation.core.tween(520)) }
                launch {
                    delay(200L)
                    alpha.animateTo(0f, androidx.compose.animation.core.tween(320))
                }
            }
        }
    }
    Box(
        modifier = modifier
            .size(80.dp)
            .graphicsLayer {
                this.alpha = alpha.value
                scaleX = scale.value
                scaleY = scale.value
            }
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (flash == PlayPauseFlash.PLAY) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(44.dp),
        )
    }
}

private fun restoreWindowBrightness(context: Context) {
    val activity = context.findActivity() ?: return
    val window = activity.window
    val lp = window.attributes
    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    window.attributes = lp
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Selects the next track group of [type] (after the last one: off, when [allowOff]).
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private fun cycleTrack(player: androidx.media3.common.Player, type: Int, allowOff: Boolean) {
    val groups = player.currentTracks.groups.filter { it.type == type && it.isSupported }
    if (groups.isEmpty()) return
    val current = groups.indexOfFirst { it.isSelected }
    val next = current + 1
    val builder = player.trackSelectionParameters.buildUpon().clearOverridesOfType(type)
    if (next >= groups.size && allowOff) {
        builder.setTrackTypeDisabled(type, true)
    } else {
        val group = groups[next % groups.size]
        builder.setTrackTypeDisabled(type, false)
            .setOverrideForType(androidx.media3.common.TrackSelectionOverride(group.mediaTrackGroup, 0))
    }
    player.trackSelectionParameters = builder.build()
}

/** Local-media load control: avoids Media3's ~33 MB burst per video swipe / multi-player RAM. */
@OptIn(UnstableApi::class)
internal fun localLoadControl(isAudio: Boolean = false): DefaultLoadControl =
    DefaultLoadControl.Builder()
        .setBufferDurationsMs(1_000, 15_000, 500, 1_000)
        .setTargetBufferBytes(if (isAudio) 4 * 1024 * 1024 else 12 * 1024 * 1024)
        .setPrioritizeTimeOverSizeThresholds(true)
        .build()

/** The picture is not decoded (sound only) while [disabled]; enables DSP audio offload in background. */
@OptIn(UnstableApi::class)
private fun Player.setVideoTrackDisabled(disabled: Boolean, offload: Boolean = false) {
    val offloadPrefs = AudioOffloadPreferences.Builder()
        .setAudioOffloadMode(
            if (offload) AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
            else AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED,
        )
        .setIsSpeedChangeSupportRequired(true)
        .build()
    trackSelectionParameters = trackSelectionParameters.buildUpon()
        .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, disabled)
        .setAudioOffloadPreferences(offloadPrefs)
        .build()
}

/** Largest version 1 private video decrypted into memory for playback. */
private const val LEGACY_DECRYPT_LIMIT_BYTES = 256L * 1024L * 1024L

private fun isPathUnlocked(path: String?, unlockedPaths: Set<String>): Boolean {
    if (path.isNullOrEmpty() || unlockedPaths.isEmpty()) return false
    return unlockedPaths.any { dir -> path.startsWith(dir.trimEnd('/') + "/") }
}

private val legacyDecryptLock = kotlinx.coroutines.sync.Mutex()

/**
 * Drop-in replacement for PlayerView(useController = false) using only AspectRatioFrameLayout,
 * SurfaceView, and SubtitleView — skips inflating unused PlayerControlView/RecyclerView trees.
 */
@OptIn(UnstableApi::class)
private class LightweightVideoSurface(context: Context) : android.widget.FrameLayout(context) {
    private val aspectFrame = AspectRatioFrameLayout(context)
    private val surfaceView = android.view.SurfaceView(context)
    private val subtitleView = SubtitleView(context)
    private var attachedPlayer: ExoPlayer? = null

    private val listener = object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
            applyVideoAspect(videoSize)
        }

        override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) {
            subtitleView.setCues(cueGroup.cues)
        }
    }

    var resizeMode: Int
        get() = aspectFrame.resizeMode
        set(value) {
            aspectFrame.resizeMode = value
        }

    init {
        setBackgroundColor(android.graphics.Color.BLACK)
        aspectFrame.addView(
            surfaceView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        addView(
            aspectFrame,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, android.view.Gravity.CENTER),
        )
        subtitleView.setUserDefaultStyle()
        subtitleView.setUserDefaultTextSize()
        addView(
            subtitleView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    fun attach(player: ExoPlayer) {
        if (attachedPlayer === player) return
        detach()
        attachedPlayer = player
        player.addListener(listener)
        player.setVideoSurfaceView(surfaceView)
        applyVideoAspect(player.videoSize)
        subtitleView.setCues(player.currentCues.cues)
    }

    fun detach() {
        val prev = attachedPlayer ?: return
        attachedPlayer = null
        prev.removeListener(listener)
        prev.clearVideoSurfaceView(surfaceView)
        subtitleView.setCues(emptyList())
    }

    private fun applyVideoAspect(videoSize: androidx.media3.common.VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
            aspectFrame.setAspectRatio((videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height)
        }
    }
}
