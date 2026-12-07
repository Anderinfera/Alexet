package dev.ander.alexet.ui.gallery

import android.content.Context
import android.net.Uri
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.components.AnimatedVisibility
import dev.ander.alexet.ui.components.DialogActionRow
import dev.ander.alexet.ui.components.DialogCard
import dev.ander.alexet.ui.components.DialogCardDivider
import dev.ander.alexet.ui.components.DialogMessageCard
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import dev.ander.alexet.ui.components.animateFloatAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import dev.ander.alexet.ui.components.AnimatedContent
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.aspectRatio
import dev.ander.alexet.ui.components.SquareThumbnail
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import kotlin.math.roundToInt
import dev.ander.alexet.ui.editor.PhotoEditorTab
import dev.ander.alexet.ui.wallpaper.WallpaperCropRequest
import dev.ander.alexet.ui.wallpaper.WallpaperCropScreen
import dev.ander.alexet.ui.wallpaper.currentWindowSize
import dev.ander.alexet.ui.wallpaper.findActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditOff
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import dev.ander.alexet.data.SecureFolderManager
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import dev.ander.alexet.data.FolderScrollPos
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale
import android.app.Activity
import android.provider.DocumentsContract
import android.view.WindowManager
import dev.ander.alexet.R
import android.os.Build
import dev.ander.alexet.data.Album
import dev.ander.alexet.data.AlbumIds
import dev.ander.alexet.data.ContentViewMode
import dev.ander.alexet.data.FileSelectMode
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.data.SearchMode
import dev.ander.alexet.data.searchesFiles
import dev.ander.alexet.data.usesFolderDrag
import dev.ander.alexet.foldable.hasHingeSensor
import dev.ander.alexet.foldable.rememberFoldableState
import dev.ander.alexet.ui.components.LocalFolderCoverBumps
import dev.ander.alexet.ui.components.LocalFolderThumbEpoch
import dev.ander.alexet.ui.components.LocalThumbnailPx
import dev.ander.alexet.ui.components.thumbnailPx
import dev.ander.alexet.ui.components.LocalVideoDurationFormat
import dev.ander.alexet.ui.editor.PhotoEditorPane
import dev.ander.alexet.ui.components.prefetchThumbnails
import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private const val STARTUP_LOADER_MIN_MS = 600L
/** At most this long the marquee's last count stands in for a selection that has not caught up. */
private const val SELECTION_SETTLE_MS = 500L
private const val STARTUP_SETTLE_TIMEOUT_MS = 1_500L
private const val STARTUP_COVER_TIMEOUT_MS = 1_500L

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalPermissionsApi::class,
)
@Composable
fun GalleryApp(
    viewModel: GalleryViewModel,
    onSplashDismiss: () -> Unit = {},
    /** Folders are on screen for the first time (loader gone, list not empty). */
    onFoldersFirstShown: () -> Unit = {},
) {
    val permissionState = rememberMultiplePermissionsState(mediaPermissions())
    val hasAccess = permissionState.permissions.any { it.status.isGranted }

    if (hasAccess) {
        val appContext = LocalContext.current.applicationContext
        // Asked once each: after a refusal the system dialog would otherwise come back on every
        // start. One request for all of them, since a second one would cancel the first.
        val flags = remember {
            appContext.getSharedPreferences("alexet_ui_flags", android.content.Context.MODE_PRIVATE)
        }
        val extraPermissions = remember {
            buildMap {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !flags.getBoolean("notifications_asked", false) &&
                    androidx.core.content.ContextCompat.checkSelfPermission(
                        appContext,
                        android.Manifest.permission.POST_NOTIFICATIONS,
                    ) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    put(android.Manifest.permission.POST_NOTIFICATIONS, "notifications_asked")
                }
                if (!flags.getBoolean("asked_dev.ander.pipepipe.permission.READ_DOWNLOAD_PROGRESS", false)) {
                    dev.ander.alexet.integration.DownloaderProgressClient.missingPermissions(appContext)
                        .filter { !flags.getBoolean("asked_$it", false) }
                        .forEach { put(it, "asked_$it") }
                }
            }
        }
        if (extraPermissions.isNotEmpty()) {
            val extraPermState = rememberMultiplePermissionsState(extraPermissions.keys.toList()) { result ->
                if (result.any { (permission, granted) -> granted && permission.endsWith(".READ_DOWNLOAD_PROGRESS") }) {
                    dev.ander.alexet.data.AppGraph.repository(appContext).onDownloaderPermissionGranted()
                }
            }
            LaunchedEffect(Unit) {
                flags.edit().apply { extraPermissions.values.forEach { putBoolean(it, true) } }.apply()
                extraPermState.launchMultiplePermissionRequest()
            }
        }
    }

    // Read access granted by an older version that didn't ask for write access (Android 8-10):
    // ask for the missing one (same group, so usually granted without a dialog).
    LaunchedEffect(hasAccess) {
        if (hasAccess && permissionState.permissions.any { !it.status.isGranted } &&
            Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q
        ) {
            permissionState.launchMultiplePermissionRequest()
        }
    }

    LaunchedEffect(hasAccess) {
        if (!hasAccess) permissionState.launchMultiplePermissionRequest()
    }

    if (!hasAccess) {
        val permanentlyDenied = permissionState.permissions.any {
            !it.status.isGranted && !it.status.shouldShowRationale
        }
        LaunchedEffect(Unit) { onSplashDismiss() }
        PermissionScreen(
            onGrant = { permissionState.launchMultiplePermissionRequest() },
            onOpenSettings = viewModel::openAppSettings,
            permanentlyDenied = permanentlyDenied && permissionState.revokedPermissions.isNotEmpty(),
        )
        return
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Apart from uiState and read only where shown (see GalleryViewModel.activeDownloads).
    val activeDownloadsState = viewModel.activeDownloads.collectAsStateWithLifecycle()
    val activeDownloads = remember(activeDownloadsState) { { activeDownloadsState.value } }
    val transferProgressState = viewModel.transferProgress.collectAsStateWithLifecycle()
    // Read only inside the video editor (each percent recomposed the whole screen before).
    val exportProgressState = viewModel.exportVideoProgress.collectAsStateWithLifecycle()
    // Only whether the card shows is read up here: the count, read inside the card, changes once
    // per copied file and recomposed the whole screen each time.
    val transferVisible by remember { derivedStateOf { transferProgressState.value != null } }
    val smartStatusState = viewModel.smartStatus.collectAsStateWithLifecycle()
    val smartIndexProgressProvider = remember(smartStatusState) {
        { smartStatusState.value.takeIf { it.pending > 0 }?.let { it.indexed to it.total } }
    }
    val editCopyOnly by viewModel.editCopyOnly.collectAsStateWithLifecycle()
    val pendingExternalEdit by viewModel.pendingExternalEdit.collectAsStateWithLifecycle()
    if (pendingExternalEdit != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingExternalEdit,
            shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(Icons.Rounded.EditOff, contentDescription = null) },
            title = { Text(stringResource(R.string.edit_discard_title)) },
            text = { DialogMessageCard(text = stringResource(R.string.edit_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmPendingExternalEdit,
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.edit_discard_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissPendingExternalEdit,
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
    val context = LocalContext.current
    LaunchedEffect(viewModel) {
        viewModel.leaveAfterExternalEdit.collect {
            // Back to where "Edit" was tapped (home / other app); the gallery task stays alive.
            context.findActivity()?.moveTaskToBack(true)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.startForegroundWatch()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.stopForegroundWatch()
        // Before the activity's onStop flushes the settings to disk.
        viewModel.persistFolderScrolls()
    }
    val firstResume = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // Skip the very first ON_RESUME right after cold start: GalleryRepository.init is already syncing.
        if (!firstResume.getAndSet(false)) {
            viewModel.refreshMedia()
        }
    }
    LaunchedEffect(uiState.showingHidden) {
        viewModel.setScanHidden(uiState.showingHidden)
        // Hidden folders need all-files access, whatever turned them on (the switch, an import).
        if (uiState.showingHidden) viewModel.requestAllFilesForHidden()
    }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onDeleteConsented()
        } else {
            viewModel.onDeleteDenied()
        }
    }
    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onWriteConsented()
        } else {
            viewModel.onWriteDenied()
        }
    }
    // The system consent dialogs go through this screen's launchers; a rebuilt screen takes over.
    DisposableEffect(viewModel, writeLauncher, deleteLauncher) {
        val launch: (GalleryViewModel.ConsentKind, android.content.IntentSender) -> Unit = { kind, sender ->
            val request = IntentSenderRequest.Builder(sender).build()
            when (kind) {
                GalleryViewModel.ConsentKind.WRITE -> writeLauncher.launch(request)
                GalleryViewModel.ConsentKind.DELETE -> deleteLauncher.launch(request)
            }
        }
        viewModel.attachConsentLauncher(launch)
        onDispose { viewModel.detachConsentLauncher(launch) }
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let { viewModel.exportConfig(context, it) } }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importConfig(context, it) } }
    // With the AI model installed the configuration is a zip: the model and the photo index go with it.
    val exportZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let { viewModel.exportConfig(context, it, withSmartSearch = true) } }
    val smartModelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { viewModel.importSmartModel(context, it) } }
    val debugLogLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri -> uri?.let { viewModel.saveDebugLog(context, it) } }
    // An archive's contents ("See all files"); out of the way while the viewer shows a file from it.
    val archiveBrowser by viewModel.archiveBrowser.collectAsStateWithLifecycle()
    var showDebugLogDialog by remember { mutableStateOf(false) }
    if (showDebugLogDialog) {
        AlertDialog(
            onDismissRequest = { showDebugLogDialog = false },
            shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(Icons.Rounded.BugReport, contentDescription = null) },
            title = { Text(stringResource(R.string.debug_log_create)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogMessageCard(text = stringResource(R.string.debug_log_create_body))
                    DialogCard {
                        DialogActionRow(
                            icon = Icons.Rounded.Description,
                            title = stringResource(R.string.debug_log_to_file),
                            highlighted = true,
                            onClick = {
                                showDebugLogDialog = false
                                val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
                                launchPicker(context) { debugLogLauncher.launch("alexet-log-$stamp.txt") }
                            },
                        )
                        DialogCardDivider()
                        DialogActionRow(
                            icon = Icons.Rounded.ContentCopy,
                            title = stringResource(R.string.debug_log_to_clipboard),
                            onClick = {
                                showDebugLogDialog = false
                                viewModel.copyDebugLogToClipboard(context)
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showDebugLogDialog = false },
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    val thumbPx = thumbnailPx(
        highRes = uiState.settings.highResThumbnails,
        screenWidthPx = context.resources.displayMetrics.widthPixels,
        // The larger tiles of the two grids decide the thumbnail size.
        columns = minOf(uiState.settings.gridColumns, uiState.settings.fileColumns),
    )
    // The video a quick edit is exporting: its tile shows the forge.
    val quickEditTarget by viewModel.quickEditTarget.collectAsStateWithLifecycle()
    val quickEditTile = remember(quickEditTarget) {
        quickEditTarget?.let { QuickEditTile(it, viewModel.quickEditPercent) }
    }
    // Where each trashed file was: its info shows the path it was deleted from.
    val trashOriginalPaths = remember(uiState.trashedItems) {
        uiState.trashedItems.associate { it.id to it.originalPath }
    }
    val foldable = rememberFoldableState()
    CompositionLocalProvider(
        dev.ander.alexet.foldable.LocalFoldableState provides foldable,
        LocalQuickEditTile provides quickEditTile,
        LocalTrashOriginalPaths provides trashOriginalPaths,
        LocalThumbnailPx provides thumbPx,
        LocalLightMode provides uiState.settings.lightMode,
        LocalFolderThumbEpoch provides uiState.folderThumbEpoch,
        LocalFolderCoverBumps provides uiState.folderCoverBumps,
        LocalVideoDurationFormat provides uiState.settings.videoDurationFormat,
        LocalHiddenCoverConfig provides uiState.settings.hiddenCover,
    ) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val isBook = foldable.isBook || foldable.isVerticalSeparating
    val isHorizontalFold = foldable.isTabletop ||
        foldable.foldingFeature?.orientation == androidx.window.layout.FoldingFeature.Orientation.HORIZONTAL
    val panelSplitPercent = uiState.settings.panelSplitPercent
    val autoFoldSplitEnabled = uiState.settings.autoFoldSplitEnabled
    val foldSplitAngleThreshold = uiState.settings.foldSplitAngleThreshold
    // Only recompose dual-pane when the *target ratio* flips (custom ↔ 50/50),
    // not on every hinge-sensor tick.
    val foldSplitTarget by remember(
        panelSplitPercent,
        isBook,
        isHorizontalFold,
        autoFoldSplitEnabled,
        foldSplitAngleThreshold,
        foldable.hingeAngleState,
    ) {
        derivedStateOf {
            targetPanelSplitRatio(
                panelSplitPercent = panelSplitPercent,
                isBookMode = isBook,
                autoFoldSplitEnabled = autoFoldSplitEnabled,
                hingeAngle = foldable.hingeAngleState.angle,
                foldSplitAngleThreshold = foldSplitAngleThreshold,
                isTabletop = isHorizontalFold,
            )
        }
    }
    // Half folded like a laptop keeps the same layout as unfolded.
    val wide = foldable.showListDetail || maxWidth >= 600.dp
    // A finished quick edit's notification: its folder, opened as this layout opens folders.
    val showFolderRequest by viewModel.showFolderRequest.collectAsStateWithLifecycle()
    LaunchedEffect(showFolderRequest) {
        showFolderRequest?.let {
            viewModel.showFolder(it, wide)
            viewModel.consumeShowFolderRequest()
        }
    }
    // A hinge sensor or a reported fold: a foldable, so its settings are shown from now on.
    val foldableContext = LocalContext.current
    val hasFold = foldable.foldingFeature != null
    LaunchedEffect(hasFold, uiState.settings.foldableDetected) {
        if (!uiState.settings.foldableDetected && (hasFold || foldableContext.hasHingeSensor())) {
            viewModel.markFoldableDetected()
        }
    }
    val shownFileColumns = if (wide) uiState.settings.foldableFileColumns else uiState.settings.fileColumns
    LaunchedEffect(shownFileColumns) { viewModel.setShownFileColumns(shownFileColumns) }
    var previousWide by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(wide) {
        val prev = previousWide
        if (prev != null && prev != wide) {
            if (wide) viewModel.onUnfolded() else viewModel.onFolded()
        }
        previousWide = wide
    }

    val density = LocalDensity.current
    LaunchedEffect(wide, maxWidth, maxHeight) {
        // Split screen or a pop-up window: the narrow window is not the outer screen, and the
        // sizes measured here (the whole display) would be stored as the folded one.
        if (context.findActivity()?.isInMultiWindowMode == true) return@LaunchedEffect
        val windowPx = currentWindowSize(context.findActivity(), context)
        val w = windowPx?.width ?: with(density) { maxWidth.roundToPx() }
        val h = windowPx?.height ?: with(density) { maxHeight.roundToPx() }
        viewModel.recordScreenResolution(isWide = wide, width = w, height = h)
    }

    val phoneFolderLoading = uiState.isFolderLoading(uiState.phoneFolderId)
    LaunchedEffect(uiState.phoneFolderId, uiState.phoneFolder, uiState.isLoading, phoneFolderLoading, uiState.albums.isNotEmpty()) {
        if (uiState.phoneFolderId != AlbumIds.NONE &&
            uiState.phoneFolderId != AlbumIds.TRASH &&
            uiState.phoneFolderId != AlbumIds.FAVORITES &&
            uiState.phoneFolder == null &&
            !uiState.isLoading &&
            !phoneFolderLoading &&
            uiState.albums.isNotEmpty()
        ) {
            viewModel.closePhoneFolder()
        }
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    // AI search shows only its folders while the field is open.
    LaunchedEffect(searching) { viewModel.setSearchOpen(searching) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val folderGridState = rememberLazyGridState()
    // Its own: one state shared by two grids on screen at once (stickers over the folder grid)
    // made them fight over the scroll position.
    val stickerFolderGridState = rememberLazyGridState()
    val folderGridStates = remember { mutableMapOf<Long, LazyGridState>() }
    val folderGridLruKeys = remember { mutableListOf<Long>() }
    var lastActiveFolderId by remember { mutableStateOf(uiState.phoneFolderId) }

    LaunchedEffect(uiState.phoneFolderId, uiState.openFolderIds, uiState.contentFolderId) {
        val current = uiState.phoneFolderId
        val currentContent = uiState.contentFolderId
        val currentOpen = uiState.openFolderIds.toSet()
        if (!uiState.settings.rememberFolderScrollAcrossSessions) {
            if (lastActiveFolderId != current &&
                lastActiveFolderId != currentContent &&
                lastActiveFolderId !in currentOpen
            ) {
                // The folder left starts at the top next time. The one entered keeps the state its
                // grid took in this very composition (this effect runs after it): dropping it gave
                // the grid a new state at the top on its next recomposition (the end of the first
                // quick selection jumped the folder to its top).
                folderGridStates.remove(lastActiveFolderId)
                folderGridLruKeys.remove(lastActiveFolderId)
            }
            val toRemove = folderGridStates.keys.filter {
                it != current && it != currentContent && it !in currentOpen
            }
            toRemove.forEach { id ->
                folderGridStates.remove(id)
                folderGridLruKeys.remove(id)
            }
        }
        lastActiveFolderId = current
    }

    fun getOrCreateFolderGridState(folderId: Long, initial: dev.ander.alexet.data.FolderScrollPos? = null): LazyGridState {
        folderGridLruKeys.remove(folderId)
        folderGridLruKeys.add(folderId)
        while (folderGridLruKeys.size > 10) {
            val oldest = folderGridLruKeys.removeAt(0)
            folderGridStates.remove(oldest)
        }
        return folderGridStates.getOrPut(folderId) {
            val init = if (uiState.settings.rememberFolderScrollAcrossSessions) initial else null
            LazyGridState(
                firstVisibleItemIndex = init?.index ?: 0,
                firstVisibleItemScrollOffset = init?.offset ?: 0,
            )
        }
    }

    var pointerWindow by remember { mutableStateOf(Offset.Unspecified) }
    // Split screen: two fingers drag the selection out into the other app.
    val rootView = androidx.compose.ui.platform.LocalView.current
    val inMultiWindow = remember(androidx.compose.ui.platform.LocalConfiguration.current) {
        context.findActivity()?.isInMultiWindowMode == true
    }
    val inMultiWindowRef = rememberUpdatedState(inMultiWindow)
    var externalDragStarted by remember { mutableStateOf(false) }
    val dragAccent = MaterialTheme.colorScheme.primary.toArgb()
    val dragOnAccent = MaterialTheme.colorScheme.onPrimary.toArgb()
    val dragAccentRef = rememberUpdatedState(dragAccent)
    val dragOnAccentRef = rememberUpdatedState(dragOnAccent)
    var rootInWindow by remember { mutableStateOf(Offset.Zero) }
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dragKindRef = rememberUpdatedState(uiState.dragKind)
    // Folder-drag modes (wide): long-press only arms the folder. Release without
    // moving selects it (folder actions, e.g. set private); moving starts the drag.
    var armedFolderId by remember { mutableLongStateOf(AlbumIds.NONE) }
    var armOrigin by remember { mutableStateOf(Offset.Unspecified) }
    var folderDragLive by remember { mutableStateOf(false) }
    var rightPaneBounds by remember { mutableStateOf(Rect.Zero) }
    // Folder tiles' coordinates (null: no drop target); their bounds are read only while dragging.
    val albumBounds = remember { mutableMapOf<Long, androidx.compose.ui.layout.LayoutCoordinates?>() }
    var transientSelectionCount by remember { mutableStateOf<Int?>(null) }
    // The count the marquee ended with, shown until the selection itself has it: without it the
    // count dropped to 0 for a frame or two and the selection bar started to leave and came back.
    var settlingSelectionCount by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(settlingSelectionCount) {
        val settling = settlingSelectionCount ?: return@LaunchedEffect
        withTimeoutOrNull(SELECTION_SETTLE_MS) {
            viewModel.uiState.first { it.selectionCount == settling }
        }
        settlingSelectionCount = null
    }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var showRename by rememberSaveable { mutableStateOf(false) }
    var showRenameFolder by rememberSaveable { mutableStateOf(false) }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var showFolderInfo by rememberSaveable { mutableStateOf(false) }
    var setAsMediaId by rememberSaveable { mutableStateOf<Long?>(null) }
    val setAsMedia = setAsMediaId?.let { id ->
        uiState.viewerMedia?.takeIf { it.id == id }
            ?: uiState.selectedFiles.find { it.id == id }
            ?: uiState.media.find { it.id == id }
    }
    var wallpaperCropPending by remember { mutableStateOf<WallpaperCropRequest?>(null) }
    // "photo id:screens" of an open crop screen: after a process restart it opens again on the
    // same photo once that is in the lists (the photo object itself can't be saved).
    var wallpaperCropKey by rememberSaveable { mutableStateOf<String?>(null) }
    fun showWallpaperCrop(request: WallpaperCropRequest?) {
        wallpaperCropPending = request
        wallpaperCropKey = request?.let { "${it.media.id}:${it.whichFlags}" }
    }
    LaunchedEffect(wallpaperCropKey, uiState.media) {
        val key = wallpaperCropKey ?: return@LaunchedEffect
        if (wallpaperCropPending != null) return@LaunchedEffect
        val id = key.substringBefore(':').toLongOrNull() ?: return@LaunchedEffect
        val flags = key.substringAfter(':').toIntOrNull() ?: return@LaunchedEffect
        val media = uiState.viewerMedia?.takeIf { it.id == id } ?: uiState.media.firstOrNull { it.id == id }
        if (media != null) wallpaperCropPending = WallpaperCropRequest(media = media, whichFlags = flags)
    }
    var applyingWallpaper by remember { mutableStateOf(false) }
    var albumPick by rememberSaveable(
        stateSaver = Saver<AlbumPickMode?, String>(
            save = { it?.name ?: "" },
            restore = { name ->
                name.takeIf { it.isNotEmpty() }?.let { runCatching { AlbumPickMode.valueOf(it) }.getOrNull() }
            },
        ),
    ) { mutableStateOf(null) }
    var editorTab by remember { mutableStateOf(PhotoEditorTab.ASPECT) }
    // Any way out of the editor (save included) resets the tab; the next image starts fresh.
    LaunchedEffect(uiState.editingMedia == null) {
        if (uiState.editingMedia == null) editorTab = PhotoEditorTab.ASPECT
    }
    var pendingStickerUri by remember { mutableStateOf<Uri?>(null) }
    var showSetPrivateDialog by rememberSaveable { mutableStateOf(false) }
    var albumToDecrypt by remember { mutableStateOf<Album?>(null) }
    val unlockedVaultPaths by SecureFolderManager.unlockedFolderPaths.collectAsStateWithLifecycle()
    val protectRecents = unlockedVaultPaths.isNotEmpty() ||
        uiState.viewerMedia?.isEncrypted == true ||
        uiState.editingMedia?.isEncrypted == true ||
        uiState.editingVideoList?.any { it.isEncrypted } == true
    DisposableEffect(context, protectRecents) {
        val activity = context.findActivity()
        if (activity != null && protectRecents) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.setRecentsScreenshotEnabled(false)
            } else {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose {
            if (activity != null && protectRecents) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    activity.setRecentsScreenshotEnabled(true)
                } else {
                    activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        // Private folders lock a minute after the app leaves the screen, not at once: turning the
        // screen off and on again keeps the opened folder readable.
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> SecureFolderManager.onAppHidden()
                androidx.lifecycle.Lifecycle.Event.ON_START -> SecureFolderManager.onAppShown()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val albumPickState = rememberUpdatedState(albumPick)
    val treeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        val mode = albumPickState.value
        if (uri == null || mode == null) return@rememberLauncherForActivityResult
        when (mode) {
            AlbumPickMode.COPY -> viewModel.copySelectionToTree(uri)
            AlbumPickMode.MOVE -> viewModel.moveSelectionToTree(
                treeUri = uri,
                launchWrite = { sender ->
                    viewModel.requestWriteConsent(sender)
                },
                launchDelete = { sender ->
                    viewModel.requestDeleteConsent(sender)
                },
            )
            AlbumPickMode.RESTORE -> viewModel.restoreSelectedTrashToTree(uri)
            AlbumPickMode.EXTRACT -> viewModel.extractArchiveToTree(uri)
        }
        viewModel.releaseHiddenPicker()
        albumPick = null
    }

    fun onPointerMove(window: Offset) {
        if (externalDragStarted) return
        if (inMultiWindowRef.value) {
            // Into the other app: at once on one pane, or once the fingers leave Alexet's window
            // while the panes can still take the files themselves.
            val files = viewModel.externalDragFiles
            val inApp = viewModel.uiState.value.dragKind == DragKind.FILES
            val outside = window.x < 0f || window.y < 0f || window.x > rootView.width || window.y > rootView.height
            if (files != null && (!inApp || outside) &&
                startExternalFileDrag(rootView, files, dragAccentRef.value, dragOnAccentRef.value)
            ) {
                externalDragStarted = true
                pointerWindow = Offset.Unspecified
                // The drag in Alexet ends without a target: nothing moves here.
                if (inApp) {
                    viewModel.hoverAt()
                    viewModel.endDrag()
                }
                return
            }
        }
        pointerWindow = window
        val state = viewModel.uiState.value
        when (state.dragKind) {
            DragKind.FOLDER -> viewModel.hoverAt(
                    slot = dropSlotFor(window, rightPaneBounds, state.openFolderIds.size),
            )
            DragKind.FILES -> {
                val inRight = rightPaneBounds.contains(window)
                when {
                    inRight && state.settings.contentViewMode.usesFolderDrag() ->
                        viewModel.hoverAt(albumId = fileDropAlbumId(window, rightPaneBounds, state))
                    inRight && state.contentFolderId != AlbumIds.NONE ->
                        viewModel.hoverAt(albumId = state.contentFolderId)
                    else -> {
                        val albumId = albumBounds.entries.firstOrNull { (_, layout) ->
                            layout != null && layout.isAttached && layout.boundsInWindow().contains(window)
                        }?.key
                            ?: AlbumIds.NONE
                        viewModel.hoverAt(albumId = albumId)
                    }
                }
            }
            DragKind.NONE -> Unit
        }
    }

    fun onPointerEnd() {
        viewModel.clearExternalDrag()
        if (externalDragStarted) {
            externalDragStarted = false
            return
        }
        viewModel.endDrag { sender ->
            viewModel.requestWriteConsent(sender)
        }
        pointerWindow = Offset.Unspecified
    }
    val onPointerMoveRef = rememberUpdatedState(::onPointerMove)
    val onPointerEndRef = rememberUpdatedState(::onPointerEnd)

    var viewerDeleteTarget by remember { mutableStateOf<GalleryMedia?>(null) }
    // Survives recreation (unlike the target): a dialog opened for one viewed photo must not come
    // back as "delete the selection".
    var deleteFromViewer by rememberSaveable { mutableStateOf(false) }
    val viewer = uiState.viewerMedia
    val selecting = uiState.selectionCount > 0
    val reordering = uiState.reorderingFolders
    val expand = wide && uiState.settings.contentViewMode == ContentViewMode.EXPAND_FOLDERS
    val leftBrowse = wide &&
        !expand &&
        uiState.settings.contentViewMode == ContentViewMode.MULTI_FOLDER &&
        uiState.phoneFolderId != AlbumIds.NONE

    LaunchedEffect(viewer != null, uiState.editingMedia != null, uiState.editingVideoList != null) {
        if (viewer != null || uiState.editingMedia != null || uiState.editingVideoList != null) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
    }

    var contentOrderFromSettings by remember { mutableStateOf(false) }
    var reopenFolderSettings by remember { mutableStateOf(false) }
    val cancelContentOrder = {
        viewModel.cancelContentOrderMode()
        if (contentOrderFromSettings) {
            contentOrderFromSettings = false
            reopenFolderSettings = true
        }
    }

    BackHandler {
        when {
            uiState.showSettings -> viewModel.closeSettings()
            uiState.editingVideoList != null -> viewModel.closeVideoEditor()
            uiState.editingMedia != null -> viewModel.closeEditor()
            viewer != null -> viewModel.closeViewer()
            reordering -> viewModel.cancelFolderReorder()
            uiState.contentOrderMode -> cancelContentOrder()
            selecting -> viewModel.clearSelection()
            uiState.pendingHitboxAlbumId != AlbumIds.NONE -> viewModel.cancelHitboxes()
            // Searching inside a folder: back ends the search first and stays in the folder.
            searching -> {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
                searching = false
                viewModel.setQuery("")
            }
            uiState.phoneFolderId != AlbumIds.NONE -> viewModel.closePhoneFolder()
            else -> {
                val act = context.findActivity()
                viewModel.handleBackPress(onExit = { act?.finish() })
            }
        }
    }

    val coldStarting = uiState.isLoading && uiState.albums.isEmpty() && uiState.media.isEmpty()
    var startupRevealed by remember { mutableStateOf(viewModel.startupRevealed) }
    LaunchedEffect(Unit) {
        // First Compose frame exists: hand over from the static system splash to the animated loader.
        onSplashDismiss()
        if (startupRevealed) return@LaunchedEffect
        val shownAt = SystemClock.elapsedRealtime()
        val ready = withTimeoutOrNull(STARTUP_SETTLE_TIMEOUT_MS) {
            snapshotFlow { uiState }.first { !it.isLoading }
        } ?: snapshotFlow { uiState }.first { it.albums.isNotEmpty() || !it.isLoading }
        val columns = ready.settings.gridColumns.coerceAtLeast(1)
        val covers = ready.albums
            .asSequence()
            .filter { !it.isSecure }
            .mapNotNull { album ->
                val cover = album.cover ?: return@mapNotNull null
                val bump = ready.folderCoverBumps[album.id] ?: 0
                cover to if (bump > 0) bump else ready.folderThumbEpoch
            }
            .take((columns * 6).coerceIn(6, 36))
            .toList()
        withTimeoutOrNull(STARTUP_COVER_TIMEOUT_MS) {
            // Same size as the tiles use (thumbPx above), so the warmed covers are found.
            val tileColumns = minOf(ready.settings.gridColumns, ready.settings.fileColumns)
            prefetchThumbnails(context, covers, thumbnailPx(ready.settings.highResThumbnails, context.resources.displayMetrics.widthPixels, tileColumns))
        }
        // Light mode: the folders as soon as they are ready, not after a whole turn of the loader.
        val minLoaderMs = if (ready.settings.lightMode) 0L else STARTUP_LOADER_MIN_MS
        val remaining = minLoaderMs - (SystemClock.elapsedRealtime() - shownAt)
        if (remaining > 0) delay(remaining)
        viewModel.markStartupRevealed()
        startupRevealed = true
    }
    val offerLightMode by viewModel.offerLightMode.collectAsStateWithLifecycle()
    if (offerLightMode) {
        AlertDialog(
            onDismissRequest = { viewModel.answerLightModeOffer(false) },
            shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(Icons.Rounded.Speed, contentDescription = null) },
            title = { Text(stringResource(R.string.light_mode_offer_title)) },
            text = { DialogMessageCard(text = stringResource(R.string.light_mode_offer_body)) },
            confirmButton = {
                Button(
                    onClick = { viewModel.answerLightModeOffer(true) },
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.light_mode_offer_enable))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.answerLightModeOffer(false) },
                    shape = CircleShape,
                ) {
                    Text(stringResource(R.string.light_mode_offer_later))
                }
            },
        )
    }
    LaunchedEffect(Unit) {
        if (!viewModel.needsFirstOpenCheck()) return@LaunchedEffect
        snapshotFlow { startupRevealed && uiState.albums.isNotEmpty() }.first { it }
        onFoldersFirstShown()
    }
    val viewerTransition = remember { androidx.compose.animation.core.MutableTransitionState(false) }
    val photoEditTransition = remember { androidx.compose.animation.core.MutableTransitionState(false) }
    val videoEditTransition = remember { androidx.compose.animation.core.MutableTransitionState(false) }
    val settingsTransition = remember { androidx.compose.animation.core.MutableTransitionState(false) }
    val viewerVisible = viewer != null && uiState.editingMedia == null && uiState.editingVideoList == null
    viewerTransition.targetState = viewerVisible
    photoEditTransition.targetState = uiState.editingMedia != null
    videoEditTransition.targetState = uiState.editingVideoList != null
    settingsTransition.targetState = uiState.showSettings
    val wallpaperCropState = rememberUpdatedState(wallpaperCropPending != null)
    // Skip drawing the gallery Scaffold once a full-screen opaque overlay has finished entering;
    // drops immediately to false as soon as any exit begins so exit animations reveal the gallery cleanly.
    val galleryCovered by remember {
        derivedStateOf {
            (viewerTransition.currentState && viewerTransition.targetState) ||
                (photoEditTransition.currentState && photoEditTransition.targetState) ||
                (videoEditTransition.currentState && videoEditTransition.targetState) ||
                (settingsTransition.currentState && settingsTransition.targetState) ||
                wallpaperCropState.value
        }
    }
    val activeBarActions = remember(
        uiState.settings.barActionSlots,
        uiState.settings.menuActionOrder,
        uiState.settings.hiddenSelectionActions,
        wide,
    ) { uiState.settings.activeBarActions(wide) }
    val menuCards = remember(
        uiState.settings.barActionSlots,
        uiState.settings.menuActionOrder,
        uiState.settings.hiddenSelectionActions,
        uiState.settings.extraMenuCards,
        wide,
    ) { uiState.settings.menuCards(wide) }
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .drawWithContent {
                if (!galleryCovered) drawContent()
            },
        topBar = {
            AlexetTopBar(
                title = if (uiState.inTrash) stringResource(R.string.trash) else uiState.phoneFolder?.name,
                showUp = uiState.pendingHitboxAlbumId != AlbumIds.NONE ||
                    (uiState.phoneFolderId != AlbumIds.NONE && (!wide || leftBrowse)) ||
                    (uiState.inTrash && wide),
                onUp = {
                    when {
                        uiState.pendingHitboxAlbumId != AlbumIds.NONE -> viewModel.cancelHitboxes()
                        reordering -> viewModel.cancelFolderReorder()
                        uiState.contentOrderMode -> cancelContentOrder()
                        selecting -> viewModel.clearSelection()
                        else -> viewModel.closePhoneFolder()
                    }
                },
                searching = searching,
                query = uiState.query,
                // In an opened folder the search is for its files (see visibleFilesIn); the wide
                // layout keeps its mode switch, so it shows the mode itself.
                searchMode = if (uiState.phoneFolderId != AlbumIds.NONE && !wide && uiState.searchMode != SearchMode.SMART) SearchMode.FILES else uiState.searchMode,
                smartIndexProgress = smartIndexProgressProvider,
                aiEffects = uiState.settings.aiEffects,
                onToggleSmartSearch = if (uiState.smartSearchAvailable) viewModel::toggleSmartSearchMode else null,
                smartBaseMode = uiState.modeBeforeSmart,
                smartFolderAllowed = uiState.smartSearchCoversOpenFolder,
                onSmartUnavailable = {
                    android.widget.Toast.makeText(context, R.string.smart_folder_not_covered, android.widget.Toast.LENGTH_LONG).show()
                },
                aiTrigger = uiState.smartResultsVersion,
                onQueryChange = viewModel::setQuery,
                onSearchSubmit = { query -> viewModel.tryUnlockSecureFolderWithPassword(query, context as? FragmentActivity) },
                onSearchToggle = {
                    searching = !searching
                    if (!searching) {
                        focusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        viewModel.setQuery("")
                    }
                },
                onToggleSearchMode = viewModel::toggleSearchMode,
                onOpenSettings = viewModel::openSettings,
                onCreateDebugLog = if (uiState.settings.debugLogging) ({ showDebugLogDialog = true }) else null,
                onOpenTrash = { viewModel.openTrash(wide) },
                inTrash = uiState.inTrash,
                onRestore = viewModel::restoreSelectedTrash,
                onRestoreTo = { albumPick = AlbumPickMode.RESTORE },
                selectionCount = transientSelectionCount ?: settlingSelectionCount ?: uiState.selectionCount,
                isMarqueeActive = transientSelectionCount != null,
                totalCount = when {
                    uiState.selectedAlbumIds.isNotEmpty() && uiState.selectedFileIds.isEmpty() -> uiState.visibleAlbums.size
                    uiState.inTrash -> uiState.trashedItems.size
                    uiState.phoneFolderId != AlbumIds.NONE -> uiState.visibleFilesIn(uiState.phoneFolderId).size
                    !wide -> uiState.visibleAlbums.size
                    // Split panes: the folder the selected files are in, not the whole library.
                    else -> uiState.selectionSummary.singleBucketId
                        ?.let { uiState.visibleFilesIn(it).size }
                        ?: uiState.media.size
                },
                wide = wide,
                activeBarActions = activeBarActions,
                menuCards = menuCards,
                inFolder = uiState.phoneFolderId != AlbumIds.NONE || (wide && !expand),
                sortSpec = uiState.settings.sortFor(uiState.sortTargetAlbumId),
                folderSortOnly = uiState.settings.hasFolderSort(uiState.sortTargetAlbumId),
                hasContentOrder = uiState.settings.folderContentOrders.let { orders ->
                    val id = uiState.sortTargetAlbumId
                    !orders[id].isNullOrEmpty() ||
                        uiState.albums.firstOrNull { it.id == id }?.legacyBucketIds
                            ?.any { !orders[it].isNullOrEmpty() } == true
                },
                onApplySort = viewModel::applySortDraft,
                allFilesInFolder = uiState.sortTargetAlbumId.takeIf {
                    it != AlbumIds.NONE && it != AlbumIds.TRASH && it != AlbumIds.FAVORITES &&
                        uiState.allAlbums.firstOrNull { album -> album.id == it }?.isSecure != true
                }?.let { it in uiState.settings.allFilesFolderIds },
                allFilesGlobal = uiState.settings.showAllFiles,
                onToggleAllFilesInFolder = { viewModel.toggleAllFilesFolder(uiState.sortTargetAlbumId) },
                numberedFolder = uiState.sortTargetAlbumId in uiState.settings.numberedFolderIds,
                reopenFolderSettings = reopenFolderSettings,
                onFolderSettingsReopened = { reopenFolderSettings = false },
                // A real folder on disk only: not the trash, favourites or a private folder.
                onToggleNumbering = uiState.sortTargetAlbumId.takeIf {
                    it != AlbumIds.NONE && it != AlbumIds.TRASH && it != AlbumIds.FAVORITES &&
                        uiState.allAlbums.firstOrNull { album -> album.id == it }?.isSecure != true
                }?.let { id ->
                    {
                        viewModel.toggleFolderNumbering(id) { sender ->
                            viewModel.requestWriteConsent(sender)
                        }
                    }
                },
                onStripPriority = {
                    viewModel.stripTildePriority { sender ->
                        viewModel.requestWriteConsent(sender)
                    }
                },
                onDelete = {
                    viewerDeleteTarget = null
                    deleteFromViewer = false
                    val selectionIsTrash = uiState.selectedFiles.isNotEmpty() &&
                        uiState.selectedFiles.all(uiState::isTrashedMedia)
                    if (selectionIsTrash) {
                        showDelete = true
                    } else if (viewModel.sessionSkipDeleteConfirm) {
                        viewModel.deleteSelectionWithOption(skipTrash = viewModel.sessionSkipTrash) { sender ->
                            viewModel.requestDeleteConsent(sender)
                        }
                    } else {
                        showDelete = true
                    }
                },
                onShare = { viewModel.shareSelection(context) },
                onInfo = { showInfo = true },
                onFolderInfo = { showFolderInfo = true },
                onStripExif = viewModel::stripExifSelection,
                onRename = {
                    if (uiState.selectedAlbumIds.isNotEmpty()) {
                        showRenameFolder = true
                    } else {
                        showRename = true
                    }
                },
                onHide = viewModel::hideSelection,
                onUnhide = viewModel::unhideSelection,
                isAnonymousFolder = uiState.sortTargetAlbumId in uiState.settings.anonymousFolderIds,
                onToggleAnonymousFolder = if (uiState.sortTargetAlbumId != AlbumIds.NONE) {
                    { viewModel.toggleAnonymousFolder(uiState.sortTargetAlbumId) }
                } else null,
                onMixNames = {
                    viewModel.mixFileNamesInFolder(uiState.sortTargetAlbumId) { sender ->
                        viewModel.requestWriteConsent(sender)
                    }
                },
                canUnhide = uiState.selectionSummary.anyHidden || uiState.selectedAlbums.any {
                    it.isHidden || it.id in uiState.settings.hiddenAlbumIds
                },
                isAllFavorites = uiState.selectionSummary.allFavorites,
                onToggleFavorite = viewModel::toggleFavoriteSelection,
                onCopy = { albumPick = AlbumPickMode.COPY },
                onMove = { albumPick = AlbumPickMode.MOVE },
                // Not for a folder that already is private: a new key would lock its files out.
                onSetPrivate = if (uiState.selectedAlbums.none { it.isSecure }) {
                    { showSetPrivateDialog = true }
                } else null,
                onSelectAll = viewModel::selectAllVisible,
                onSetAs = uiState.selectedFiles
                    .singleOrNull { !it.isVideo && !it.isOtherFile }
                    ?.takeIf { uiState.selectedAlbumIds.isEmpty() && uiState.selectedFiles.size == 1 }
                    ?.let { selectedPhoto -> { setAsMediaId = selectedPhoto.id } },
                onEdit = run {
                    val summary = uiState.selectionSummary
                    // Other files (apk, pdf...) have no editor.
                    val canEdit = !summary.hasOtherFile && uiState.selectedAlbumIds.isEmpty() && (
                        (summary.videos > 0 && summary.nonVideos == 0) || (summary.nonVideos > 0 && summary.videos == 0)
                        )
                    if (canEdit) {
                        {
                            // The lists themselves only when tapped.
                            val selectedVideos = uiState.selectedFiles.filter { it.isVideo }
                            val selectedPhotos = uiState.selectedFiles.filter { !it.isVideo }
                            if (selectedVideos.isNotEmpty()) {
                                viewModel.openVideoEditor(selectedVideos)
                                viewModel.clearSelection()
                            } else if (selectedPhotos.size == 1) {
                                viewModel.openEditor(selectedPhotos.first())
                                viewModel.clearSelection()
                            } else {
                                // Several photos: laid out into a mosaic.
                                viewModel.openMosaic(selectedPhotos)
                                viewModel.clearSelection()
                            }
                        }
                    } else null
                },
                onQuickEdit = run {
                    val single = uiState.selectedFiles.singleOrNull()
                    if (single != null && uiState.selectedAlbumIds.isEmpty() && dev.ander.alexet.data.QuickEdit.supports(single)) {
                        {
                            viewModel.openQuickEdit(single)
                            viewModel.clearSelection()
                        }
                    } else null
                },
                editLabelRes = run {
                    val summary = uiState.selectionSummary
                    when {
                        summary.videos > 1 -> R.string.merge_and_edit_videos
                        summary.videos == 1 -> R.string.edit_video
                        summary.nonVideos == 1 -> R.string.edit_photo
                        else -> null
                    }
                },
                reorderingFolders = reordering,
                contentOrderMode = uiState.contentOrderMode,
                hasSelectedFolders = uiState.selectedAlbumIds.isNotEmpty(),
                onFolderOrder = viewModel::startFolderReorder,
                onCancelReorder = viewModel::cancelFolderReorder,
                onContentOrder = {
                    contentOrderFromSettings = !selecting
                    viewModel.startContentOrderMode(uiState.sortTargetAlbumId)
                },
                onCancelContentOrder = cancelContentOrder,
                onRefresh = viewModel::refreshCurrentContext,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .threeFingerSwipeDown { viewModel.refreshCurrentContext() }
                .onGloballyPositioned { layout ->
                    rootInWindow = layout.positionInWindow()
                    rootCoords = layout
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val armed = armedFolderId
                            if (armed != AlbumIds.NONE) {
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    armedFolderId = AlbumIds.NONE
                                    viewModel.toggleAlbumSelected(armed)
                                    continue
                                }
                                val position = pressed.last().position
                                val origin = armOrigin
                                if (origin == Offset.Unspecified) {
                                    armOrigin = position
                                    continue
                                }
                                if ((position - origin).getDistance() <= viewConfiguration.touchSlop) continue
                                armedFolderId = AlbumIds.NONE
                                viewModel.startFolderDrag(armed)
                                // uiState (and dragKindRef) lag behind; keep tracking so a quick
                                // release still reaches endDrag.
                                folderDragLive = true
                            }
                            if (dragKindRef.value == DragKind.NONE && !folderDragLive) continue
                            val pressedPointers = event.changes.filter { it.pressed }
                            val change = if (dragKindRef.value == DragKind.FILES && pressedPointers.size >= 2) {
                                pressedPointers.maxByOrNull { it.position.y }
                            } else {
                                pressedPointers.lastOrNull() ?: event.changes.lastOrNull()
                            } ?: continue
                            val coords = rootCoords
                            if (coords != null && coords.isAttached) {
                                onPointerMoveRef.value(coords.localToWindow(change.position))
                            }
                            if (event.changes.none { pointer -> pointer.pressed }) {
                                folderDragLive = false
                                onPointerEndRef.value()
                            }
                        }
                    }
                },
        ) {
            RefreshProgressPill(
                isRefreshing = uiState.isRefreshing,
                fullScanFlow = viewModel.fullScan,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .zIndex(100f),
            )

            when {
                uiState.albums.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GalleryEmptyState(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = stringResource(R.string.empty_gallery),
                            subtitle = stringResource(R.string.empty_folders_subtitle),
                        )
                    }
                }
                reordering -> {
                    Box(Modifier.fillMaxSize()) {
                        if (uiState.settings.background.folders.isSet) {
                            PaneBackdrop(uiState.settings.background.folders, Modifier.matchParentSize())
                        }
                        FolderReorderList(
                            albums = uiState.reorderAlbums,
                            columns = if (expand) uiState.settings.expandColumns else uiState.settings.gridColumns,
                            visibleRows = when {
                                expand -> uiState.settings.expandRows
                                wide -> 4
                                else -> 5
                            },
                            hiddenAlbumIds = remember(uiState.settings.hiddenAlbumIds, uiState.albums) {
                                uiState.settings.hiddenAlbumIds + uiState.albums.filter { it.isHidden }.map { it.id }
                            },
                            anonymousAlbumIds = uiState.settings.anonymousFolderIds,
                            onMove = viewModel::moveFolderReorder,
                            containerColor = if (uiState.settings.background.folders.isSet) {
                                Color.Transparent
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                else -> {
                    // AI search open with nothing typed: its folders shine.
                    CompositionLocalProvider(
                        LocalActiveDownloads provides activeDownloads,
                        LocalExternalFileDrag provides inMultiWindow,
                        dev.ander.alexet.ui.components.aiglow.LocalAiGlint provides dev.ander.alexet.ui.components.aiglow.rememberAiGlint(
                            uiState.settings.aiEffects,
                            active = uiState.showingSmartFolders,
                        ),
                    ) {
                        GalleryBody(
                            uiState = uiState,
                            wide = wide,
                            isBook = isBook,
                            foldSplitTarget = foldSplitTarget,
                            folderGridState = folderGridState,
                            onAlbumBounds = { id, layout -> albumBounds[id] = layout },
                            onRightPaneBounds = { rightPaneBounds = it },
                            onFolderClick = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                viewModel.onFolderClick(it, wide)
                            },
                            onStamp = viewModel::toggleStamp,
                            onFolderDragStart = { id ->
                                armOrigin = Offset.Unspecified
                                armedFolderId = id
                            },
                            onFolderDrag = ::onPointerMove,
                            onFolderDragEnd = ::onPointerEnd,
                            onOpenMedia = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                // A video gets here only by the double tap: "Player like an external app" opens it as the player.
                                viewModel.openMedia(it, asPlayer = uiState.settings.playerLikeExternal)
                            },
                            onPlayVideo = {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                // "Videos only in Alexet": its own player, never another app.
                                // "Player like an external app": Alexet's player opens in player mode.
                                val asPlayer = uiState.settings.playerLikeExternal
                                if (uiState.settings.videosOnlyInAlexet) viewModel.openMedia(it, asPlayer = asPlayer)
                                else viewModel.playExternally(context, it, asPlayer = asPlayer)
                            },
                            onToggleSelect = viewModel::toggleFileSelected,
                            onMarqueeFiles = viewModel::setFileSelection,
                            onToggleAlbum = viewModel::toggleAlbumSelected,
                            onMarqueeAlbums = viewModel::setAlbumSelection,
                            onClosePane = viewModel::closeOpenFolder,
                            onHitboxSelect = viewModel::selectHitbox,
                            onTwoFingerStart = { albumId, offset ->
                                externalDragStarted = false
                                // Split screen: the selection gets ready to be dropped into the other app.
                                if (inMultiWindow) viewModel.prepareExternalDrag(context)
                                // Moving between folders needs the panes; on one pane only the other app takes the files.
                                if (wide) viewModel.startFilesDrag(albumId)
                                onPointerMove(offset)
                            },
                            onTwoFingerDrag = ::onPointerMove,
                            onTwoFingerEnd = ::onPointerEnd,
                            onSplitDragEnd = viewModel::onSplitDragEnd,
                            onSwapStackedPanes = viewModel::swapStackedPanes,
                            onGetFolderScroll = viewModel::getFolderScroll,
                            onSaveFolderScroll = viewModel::saveFolderScroll,
                            onGetFolderGridState = { id -> getOrCreateFolderGridState(id, viewModel.getFolderScroll(id)) },
                            onContentOrderMove = viewModel::moveContentOrder,
                            onDecryptFolder = { albumToDecrypt = it },
                            onTransientCountChange = { count ->
                                if (count == null) settlingSelectionCount = transientSelectionCount
                                transientSelectionCount = count
                            },
                            // The curtain set behind the photos: the grid covers it (seen in the gaps).
                            behindLayer = {
                                if (uiState.settings.aiEffects.style(dev.ander.alexet.data.AiEffect.SEARCH_BACKGROUND).behind) {
                                    dev.ander.alexet.ui.components.aiglow.AiCurtainGlow(
                                        config = uiState.settings.aiEffects,
                                        active = searching && uiState.searchMode == SearchMode.SMART,
                                        trigger = uiState.smartResultsVersion,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            DragFloatingPreview(
                dragKind = uiState.dragKind,
                draggingFolderId = uiState.draggingFolderId,
                albums = uiState.albums,
                selectedCount = uiState.selectedFileIds.size,
                pointerWindowProvider = { pointerWindow },
                rootInWindowProvider = { rootInWindow },
            )

            AnimatedVisibility(
                visible = reordering,
                enter = slideInVertically(initialOffsetY = { it * 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it * 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(20.dp)
                    .zIndex(90f),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 8.dp,
                ) {
                    Button(
                        onClick = viewModel::confirmFolderReorder,
                        modifier = Modifier
                            .padding(6.dp)
                            .widthIn(min = 180.dp)
                            .height(48.dp),
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.reorder_done),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.contentOrderMode,
                enter = slideInVertically(initialOffsetY = { it * 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it * 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
                    .zIndex(90f),
            ) {
                // A numbered folder always takes the new order into its names.
                val numberedHere = uiState.contentOrderFolderId in uiState.settings.numberedFolderIds
                ContentOrderBottomBar(
                    renameNumeric = uiState.contentOrderRenameNumeric || numberedHere,
                    isAnonymous = uiState.contentOrderFolderId in uiState.settings.anonymousFolderIds,
                    onRenameNumericChange = { if (!numberedHere) viewModel.setContentOrderRenameNumeric(it) },
                    onSave = {
                        contentOrderFromSettings = false
                        viewModel.confirmContentOrder { sender ->
                            viewModel.requestWriteConsent(sender)
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = uiState.stampedAlbumIds.isNotEmpty() && !reordering && !uiState.contentOrderMode,
                enter = slideInVertically(initialOffsetY = { it * 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
                exit = slideOutVertically(targetOffsetY = { it * 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(200)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(20.dp)
                    .zIndex(90f),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shadowElevation = 8.dp,
                ) {
                    Button(
                        onClick = {
                            viewModel.confirmMove { sender ->
                                viewModel.requestWriteConsent(sender)
                            }
                        },
                        modifier = Modifier
                            .padding(6.dp)
                            .widthIn(min = 180.dp)
                            .height(48.dp),
                        shape = CircleShape,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.DriveFileMove,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.move),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = transferVisible,
                enter = slideInVertically(
                    initialOffsetY = { fullHeight -> fullHeight * 2 },
                    animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                ) + fadeIn(animationSpec = tween(250)),
                exit = slideOutVertically(
                    targetOffsetY = { fullHeight -> fullHeight * 2 },
                    animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
                ) + fadeOut(animationSpec = tween(250)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
                    .zIndex(100f),
            ) {
                transferProgressState.value?.let { progress ->
                    val progressFraction = if (progress.isDone) 1f else progress.fraction
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .widthIn(min = 280.dp, max = 380.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = when {
                                        progress.isDone -> stringResource(
                                            when {
                                                progress.isRename || progress.isSavingOrder -> R.string.transfer_completed
                                                progress.isMove -> R.string.transfer_move_completed
                                                else -> R.string.transfer_copy_completed
                                            },
                                        )
                                        progress.isSavingOrder -> stringResource(R.string.content_order_saving)
                                        progress.isRename -> stringResource(
                                            R.string.content_order_renaming,
                                            progress.current,
                                            progress.total,
                                        )
                                        progress.isMove -> stringResource(
                                            R.string.moving_progress,
                                            progress.current,
                                            progress.total,
                                        )
                                        else -> stringResource(
                                            R.string.copying_progress,
                                            progress.current,
                                            progress.total,
                                        )
                                    },
                                    style = MaterialTheme.typography.titleSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = if (progress.isDone) stringResource(R.string.transfer_completed) else "${progress.percent}%",
                                    style = MaterialTheme.typography.labelLarge.tabular(),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            if (LocalLightMode.current) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    strokeCap = StrokeCap.Round,
                                )
                            } else {
                                LinearWavyProgressIndicator(
                                    progress = { progressFraction },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            // AI search: the curtain, over the photos (unless set behind them). Draws only, no touches.
            if (!uiState.settings.aiEffects.style(dev.ander.alexet.data.AiEffect.SEARCH_BACKGROUND).behind) {
                dev.ander.alexet.ui.components.aiglow.AiCurtainGlow(
                    config = uiState.settings.aiEffects,
                    active = searching && uiState.searchMode == SearchMode.SMART,
                    trigger = uiState.smartResultsVersion,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
    }
    // A newer version from GitHub (checked once a day, or with "Check now" in the settings).
    val updateCardShown by viewModel.updateCardShown.collectAsStateWithLifecycle()
    if (updateCardShown) {
        val updateState by viewModel.updateState.collectAsStateWithLifecycle()
        UpdateCard(state = updateState, onInstall = viewModel::installUpdate, onClose = viewModel::closeUpdateCard)
    }
    // Quick edit of one photo or video (viewer menu, or one file selected).
    val quickEditSource by viewModel.quickEdit.collectAsStateWithLifecycle()
    quickEditSource?.let { source ->
        QuickEditDialog(
            source = source,
            photoBytes = { settings -> viewModel.quickEditPhotoBytes(source, settings) },
            fitPhoto = { settings, target -> viewModel.quickEditFitPhoto(source, settings, target) },
            onSave = { settings, overwrite ->
                viewModel.saveQuickEdit(source, settings, overwrite) { sender -> viewModel.requestDeleteConsent(sender) }
            },
            onDismiss = viewModel::closeQuickEdit,
        )
    }
    var lastViewer by remember { mutableStateOf<GalleryMedia?>(null) }
    var lastViewerList by remember { mutableStateOf<List<GalleryMedia>>(emptyList()) }
    // Kept while the viewer fades out, like its list.
    var lastViewerAsPlayer by remember { mutableStateOf(false) }
    LaunchedEffect(unlockedVaultPaths) {
        fun isLockedEncrypted(item: GalleryMedia): Boolean {
            if (!item.isEncrypted) return false
            val path = item.absolutePath ?: return true
            return unlockedVaultPaths.none { dir -> path.startsWith(dir.trimEnd('/') + "/", ignoreCase = true) }
        }
        if (lastViewer?.let(::isLockedEncrypted) == true) {
            lastViewer = null
        }
        if (lastViewerList.any(::isLockedEncrypted)) {
            lastViewerList = emptyList()
        }
    }
    if (viewer != null) {
        lastViewer = viewer
        lastViewerAsPlayer = uiState.viewerAsPlayer
        val currentList = uiState.currentViewerList()
        if (currentList.isNotEmpty()) {
            lastViewerList = currentList
        }
    }
    AnimatedVisibility(
        visibleState = viewerTransition,
        enter = fadeIn(animationSpec = tween(190, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.90f, animationSpec = tween(210, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(170, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.90f, animationSpec = tween(170, easing = FastOutSlowInEasing)),
        modifier = Modifier.fillMaxSize().zIndex(150f),
    ) {
        val currentViewer = viewer ?: lastViewer
        if (currentViewer != null) {
            val pagerMedia = if (viewer != null) uiState.currentViewerList() else lastViewerList
            val singleViewerList = remember(currentViewer) { listOf(currentViewer) }
            val effectivePagerMedia = if (pagerMedia.isNotEmpty()) pagerMedia else singleViewerList
            ViewerPane(
                media = effectivePagerMedia,
                selected = currentViewer,
                externalPlayerAvailable = uiState.externalPlayerAvailable,
                onSelect = { viewModel.selectMedia(it.id) },
                onClose = viewModel::closeViewer,
                onEdit = { media ->
                    if (media.isVideo) {
                        viewModel.openVideoEditor(listOf(media))
                    } else {
                        viewModel.openEditor(media)
                    }
                },
                onQuickEdit = viewModel::openQuickEdit,
                onDelete = { media ->
                    viewerDeleteTarget = media
                    deleteFromViewer = true
                    if (uiState.isTrashedMedia(media)) {
                        showDelete = true
                    } else if (viewModel.sessionSkipDeleteConfirm) {
                        viewModel.deleteMediaItem(media, skipTrash = viewModel.sessionSkipTrash) { sender ->
                            viewModel.requestDeleteConsent(sender)
                        }
                    } else {
                        showDelete = true
                    }
                },
                onPlayVideo = { viewModel.playExternally(context, it) },
                onShare = viewModel::share,
                onSetAs = { media -> setAsMediaId = media.id },
                autoplayGifs = uiState.settings.autoplayGifs,
                showNavArrows = uiState.settings.showNavArrows,
                allAlbums = uiState.allAlbums,
                allMedia = uiState.allCandidateMedia,
                onStripExif = { media -> viewModel.stripExif(listOf(media)) },
                playerConfig = uiState.settings.playerConfig,
                playerMode = if (viewer != null) uiState.viewerAsPlayer else lastViewerAsPlayer,
                rememberPlayerState = uiState.settings.playerLikeExternal,
                onUpdatePlayerConfig = viewModel::updatePlayerConfig,
                modifier = Modifier.fillMaxSize().blockTouchesBelow(),
            )
        }
    }
    var lastMediaToEdit by remember { mutableStateOf<GalleryMedia?>(null) }
    if (uiState.editingMedia != null) {
        lastMediaToEdit = uiState.editingMedia
    }
    AnimatedVisibility(
        visibleState = photoEditTransition,
        enter = fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.92f, animationSpec = tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.92f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
        modifier = Modifier.fillMaxSize().zIndex(200f),
    ) {
        val mediaToEdit = uiState.editingMedia ?: lastMediaToEdit
        if (mediaToEdit != null) {
            val isStickersSplit = wide && editorTab == PhotoEditorTab.STICKERS
            var draggingMedia by remember { mutableStateOf<GalleryMedia?>(null) }
            var stickerPickerFolderId by remember { mutableStateOf(AlbumIds.NONE) }
            var dragPosition by remember { mutableStateOf(Offset.Zero) }
            var rootContainerWidth by remember { mutableFloatStateOf(0f) }

            val editorWidthFraction by animateFloatAsState(
                targetValue = if (isStickersSplit) 0.5f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "editorWidthFraction",
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { rootContainerWidth = it.size.width.toFloat() }
                    .blockTouchesBelow(),
            ) {
            // Editor pane (right half when split, full width when not split)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(editorWidthFraction)
                    .align(Alignment.CenterEnd)
                    .clipToBounds()
                    .zIndex(1f),
            ) {
                // Fresh editor state per image (an incoming "Edit" must not inherit the previous one).
                key(mediaToEdit.id) {
                    PhotoEditorPane(
                        media = mediaToEdit,
                        albums = uiState.albums,
                        allAlbums = uiState.allAlbums,
                        hiddenAlbumIds = uiState.settings.hiddenAlbumIds,
                        favoriteMediaIds = remember(uiState.settings.favoriteMediaIds) { uiState.settings.favoriteMediaIds.toSet() },
                        availableMedia = uiState.media,
                        onRevealHidden = { reveal ->
                            if (reveal) viewModel.prepareHiddenPicker() else viewModel.releaseHiddenPicker()
                        },
                        wide = wide,
                        isSaving = uiState.isSavingEdit,
                        saveProgress = viewModel.editSaveProgress.collectAsStateWithLifecycle().value,
                        pendingStickerUri = pendingStickerUri,
                        onStickerConsumed = { pendingStickerUri = null },
                        currentTab = editorTab,
                        onTabChanged = { editorTab = it },
                        allowOverwrite = !editCopyOnly,
                        onDirtyChange = viewModel::setEditorDirty,
                        onSave = { editState, overwrite ->
                            viewModel.saveEditedImage(
                                editState,
                                overwrite,
                                launchDelete = { sender -> viewModel.requestDeleteConsent(sender) },
                            )
                        },
                        onClose = {
                            editorTab = PhotoEditorTab.ASPECT
                            viewModel.closeEditor()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // Left pane: Gallery for stickers on wide screen (animates cleanly from left)
            if (wide) {
                dev.ander.alexet.ui.components.AnimatedVisibility(
                    visible = isStickersSplit,
                    enter = slideInHorizontally(
                        initialOffsetX = { -it },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    ),
                    exit = slideOutHorizontally(
                        targetOffsetX = { -it },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    ),
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.5f)
                        .align(Alignment.CenterStart)
                        .zIndex(10f),
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            GalleryLeftPaneForEditor(
                                uiState = uiState,
                                // Its own folder: browsing stickers must not move the gallery's
                                // navigation (the viewer would later list this folder's files).
                                folderId = stickerPickerFolderId,
                                onAlbumClick = { id ->
                                    stickerPickerFolderId = id
                                    viewModel.loadFolderMediaFast(id)
                                },
                                onStartDragSticker = { media, startOffset ->
                                    draggingMedia = media
                                    dragPosition = startOffset
                                },
                                onDragSticker = { delta ->
                                    dragPosition += delta
                                },
                                onEndDragSticker = {
                                    if (dragPosition.x > rootContainerWidth * 0.5f) {
                                        pendingStickerUri = draggingMedia?.uri
                                    }
                                    draggingMedia = null
                                },
                                onCancelDragSticker = {
                                    draggingMedia = null
                                },
                                onBack = { stickerPickerFolderId = AlbumIds.NONE },
                                folderGridState = stickerFolderGridState,
                            )
                        }
                        VerticalDivider(
                            thickness = 2.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }

            // Floating drag preview
            val currentDragMedia = draggingMedia
            if (currentDragMedia != null) {
                Box(
                    modifier = Modifier
                        .offset {
                            val halfSize = 40.dp.roundToPx()
                            IntOffset(
                                (dragPosition.x - halfSize).roundToInt(),
                                (dragPosition.y - halfSize).roundToInt(),
                            )
                        }
                        .size(80.dp)
                        .shadow(12.dp, RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .zIndex(1000f),
                ) {
                    SquareThumbnail(
                        media = currentDragMedia,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
    }
    var lastVideoListToEdit by remember { mutableStateOf<List<GalleryMedia>?>(null) }
    if (uiState.editingVideoList != null) {
        lastVideoListToEdit = uiState.editingVideoList
    }
    AnimatedVisibility(
        visibleState = videoEditTransition,
        enter = fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing)) +
            slideInVertically(initialOffsetY = { it / 4 }, animationSpec = tween(220, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
            slideOutVertically(targetOffsetY = { it / 4 }, animationSpec = tween(180, easing = FastOutSlowInEasing)),
        modifier = Modifier.fillMaxSize().zIndex(200f),
    ) {
        val videoListToEdit = uiState.editingVideoList ?: lastVideoListToEdit
        if (videoListToEdit != null) {
            dev.ander.alexet.ui.videoeditor.VideoEditorPane(
                initialMedia = videoListToEdit,
                availableMedia = uiState.media,
                isExporting = uiState.isExportingVideo,
                exportProgress = exportProgressState.value,
                onExport = { project, config ->
                    viewModel.exportVideo(project, config)
                },
                onClose = viewModel::closeVideoEditor,
                modifier = Modifier.fillMaxSize().blockTouchesBelow(),
                onCancelExport = viewModel::cancelVideoExport,
                albums = uiState.albums,
                allAlbums = uiState.allAlbums,
                hiddenAlbumIds = uiState.settings.hiddenAlbumIds,
                favoriteMediaIds = remember(uiState.settings.favoriteMediaIds) { uiState.settings.favoriteMediaIds.toSet() },
                onRevealHidden = { reveal ->
                    if (reveal) viewModel.prepareHiddenPicker() else viewModel.releaseHiddenPicker()
                },
            )
        }
    }
    // After a process restart the dialogs come back but the selection does not: a dialog left
    // with nothing to act on closes instead of offering to delete or rename zero files.
    val nothingSelected = uiState.selectionCount == 0 && uiState.selectedAlbums.isEmpty()
    LaunchedEffect(nothingSelected, uiState.selectedAlbums.isEmpty(), showDelete, showRename, showInfo, showSetPrivateDialog, viewerDeleteTarget) {
        if (uiState.selectedAlbums.isEmpty() && showSetPrivateDialog) showSetPrivateDialog = false
        if (!nothingSelected) return@LaunchedEffect
        if (showDelete && viewerDeleteTarget == null && !deleteFromViewer) showDelete = false
        if (showRename) showRename = false
        if (showInfo) showInfo = false
    }
    if (showDelete && deleteFromViewer && viewerDeleteTarget == null) {
        LaunchedEffect(Unit) {
            showDelete = false
            deleteFromViewer = false
        }
    } else if (showDelete) {
        val target = viewerDeleteTarget
        val isTrash = if (target != null) {
            uiState.isTrashedMedia(target)
        } else {
            uiState.selectedFiles.isNotEmpty() && uiState.selectedFiles.all(uiState::isTrashedMedia)
        }

        DeleteConfirmDialog(
            itemName = target?.displayName,
            itemSize = target?.sizeBytes,
            count = if (target != null) 1 else uiState.selectionCount,
            inTrash = isTrash,
            onConfirm = { dontAskAgain, skipTrash ->
                showDelete = false
                if (dontAskAgain && !isTrash) {
                    viewModel.sessionSkipDeleteConfirm = true
                    viewModel.sessionSkipTrash = skipTrash
                }
                if (target != null) {
                    viewModel.deleteMediaItem(target, skipTrash = skipTrash || isTrash) { sender ->
                        viewModel.requestDeleteConsent(sender)
                    }
                } else {
                    viewModel.deleteSelectionWithOption(skipTrash = skipTrash || isTrash) { sender ->
                        viewModel.requestDeleteConsent(sender)
                    }
                }
                viewerDeleteTarget = null
                deleteFromViewer = false
            },
            onDismiss = {
                showDelete = false
                viewerDeleteTarget = null
                deleteFromViewer = false
            },
        )
    }
    if (showRename) {
        RenameDialog(
            selectionCount = uiState.selectedFileIds.size,
            initialName = uiState.selectedFiles.singleOrNull()?.displayName,
            onConfirm = { request ->
                showRename = false
                viewModel.renameSelection(request) { sender ->
                    viewModel.requestWriteConsent(sender)
                }
            },
            onDismiss = { showRename = false },
        )
    }
    if (showRenameFolder) {
        val albumToRename = uiState.selectedAlbums.firstOrNull()
            ?: uiState.phoneFolder
        if (albumToRename != null) {
            RenameFolderDialog(
                currentName = albumToRename.name,
                onConfirm = { newName ->
                    showRenameFolder = false
                    viewModel.renameAlbum(albumToRename, newName)
                },
                onDismiss = { showRenameFolder = false },
            )
        } else {
            LaunchedEffect(Unit) { showRenameFolder = false }
        }
    }
    if (showInfo) {
        MediaInfoSheet(
            media = uiState.selectedFiles,
            albums = uiState.selectedAlbums,
            albumsSizeBytes = viewModel::albumsSizeBytes,
            folderDetails = viewModel::folderDetails,
            onDismiss = { showInfo = false },
        )
    }
    if (showFolderInfo) {
        val folder = uiState.allAlbums.firstOrNull { it.id == uiState.sortTargetAlbumId }
        if (folder != null) {
            MediaInfoSheet(
                media = emptyList(),
                albums = listOf(folder),
                albumsSizeBytes = viewModel::albumsSizeBytes,
                folderDetails = viewModel::folderDetails,
                onDismiss = { showFolderInfo = false },
            )
        } else {
            LaunchedEffect(Unit) { showFolderInfo = false }
        }
    }
    setAsMedia?.let { media ->
        SetAsDialog(
            media = media,
            onSetWallpaperHome = {
                showWallpaperCrop(WallpaperCropRequest(
                    media = media,
                    whichFlags = android.app.WallpaperManager.FLAG_SYSTEM,
                ))
            },
            onSetWallpaperLock = {
                showWallpaperCrop(WallpaperCropRequest(
                    media = media,
                    whichFlags = android.app.WallpaperManager.FLAG_LOCK,
                ))
            },
            onSetWallpaperBoth = {
                showWallpaperCrop(WallpaperCropRequest(
                    media = media,
                    whichFlags = android.app.WallpaperManager.FLAG_SYSTEM or
                        android.app.WallpaperManager.FLAG_LOCK,
                ))
            },
            onSetContact = {
                viewModel.openSetAsChooser(context, media)
            },
            onSetSystem = {
                viewModel.openSetAsChooser(context, media)
            },
            onDismiss = { setAsMediaId = null },
        )
    }
    wallpaperCropPending?.let { pending ->
        WallpaperCropScreen(
            modifier = Modifier.fillMaxSize().zIndex(400f),
            media = pending.media,
            whichFlags = pending.whichFlags,
            applying = applyingWallpaper,
            settings = uiState.settings,
            onSaveResolutions = viewModel::setCustomWallpaperResolutions,
            onConfirm = { cropResult ->
                applyingWallpaper = true
                viewModel.setAsWallpaperCropped(
                    context = context,
                    media = pending.media,
                    which = pending.whichFlags,
                    result = cropResult,
                    onDone = {
                        applyingWallpaper = false
                        showWallpaperCrop(null)
                    },
                )
            },
            onCancel = {
                if (!applyingWallpaper) {
                    showWallpaperCrop(null)
                }
            },
        )
    }
    val mosaicSources by viewModel.mosaic.collectAsStateWithLifecycle()
    val mosaicSaving by viewModel.mosaicSaving.collectAsStateWithLifecycle()
    mosaicSources?.let { sources ->
        MosaicEditorPane(
            sources = sources,
            saving = mosaicSaving,
            onCancel = viewModel::closeMosaic,
            onDone = viewModel::saveMosaic,
        )
    }
    archiveBrowser?.let { archive ->
        if (uiState.viewerMediaId == null) {
            ArchiveBrowserDialog(
                state = archive,
                onNavigate = viewModel::archiveNavigate,
                onOpenEntry = viewModel::openArchiveEntry,
                onOpenOutside = viewModel::openArchiveOutside,
                onUnpack = { albumPick = AlbumPickMode.EXTRACT },
                onCancelExtract = viewModel::cancelArchiveExtract,
                onBack = viewModel::archiveBack,
                onClose = viewModel::closeArchive,
            )
        }
    }
    // The name of a new folder the archive is unpacked into.
    var unpackFolderName by remember { mutableStateOf<String?>(null) }
    unpackFolderName?.let { initial ->
        RenameFolderDialog(
            currentName = initial,
            title = stringResource(R.string.new_folder),
            confirmLabel = stringResource(R.string.archive_unpack),
            note = stringResource(R.string.archive_new_folder_note),
            onConfirm = { name ->
                unpackFolderName = null
                viewModel.extractArchiveToNewFolder(name)
            },
            onDismiss = { unpackFolderName = null },
        )
    }
    albumPick?.let { mode ->
        AlbumPickerDialog(
            albums = uiState.albums,
            allAlbums = uiState.allAlbums,
            hiddenAlbumIds = uiState.settings.hiddenAlbumIds,
            showingHidden = uiState.showingHidden,
            showHiddenToggle = !uiState.settings.showHidden,
            onPick = { id ->
                val targetAlbum = uiState.allAlbums.firstOrNull { it.id == id }
                if (targetAlbum?.isSecure == true) {
                    android.widget.Toast.makeText(context, R.string.cannot_move_to_secure_folder, android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    when (mode) {
                        AlbumPickMode.COPY -> viewModel.copySelectionToAlbum(id)
                        AlbumPickMode.MOVE -> viewModel.moveSelectionToAlbum(id) { sender ->
                            viewModel.requestWriteConsent(sender)
                        }
                        AlbumPickMode.RESTORE -> viewModel.restoreSelectedTrashTo(id)
                        AlbumPickMode.EXTRACT -> viewModel.extractArchiveToAlbum(id)
                    }
                }
                viewModel.releaseHiddenPicker()
                albumPick = null
            },
            onOtherFolder = {
                launchPicker(context) {
                    treeLauncher.launch(
                        DocumentsContract.buildDocumentUri(
                            "com.android.externalstorage.documents",
                            "primary:Pictures",
                        ),
                    )
                }
            },
            onRevealHidden = { reveal ->
                if (reveal) viewModel.prepareHiddenPicker() else viewModel.releaseHiddenPicker()
            },
            onDismiss = {
                viewModel.releaseHiddenPicker()
                albumPick = null
            },
            onNewFolder = if (mode == AlbumPickMode.EXTRACT) {
                {
                    viewModel.releaseHiddenPicker()
                    albumPick = null
                    unpackFolderName = viewModel.archiveFolderName()
                }
            } else {
                null
            },
        )
    }
    if (showSetPrivateDialog) {
        val selectedAlbum = uiState.selectedAlbums.firstOrNull()
        if (selectedAlbum != null) {
            SetPrivateFolderDialog(
                folderName = selectedAlbum.name,
                onConfirm = { password, hint, backupPassword ->
                    showSetPrivateDialog = false
                    viewModel.setFolderAsPrivate(selectedAlbum, password, hint, backupPassword)
                },
                onDismiss = { showSetPrivateDialog = false },
            )
        } else {
            LaunchedEffect(Unit) { showSetPrivateDialog = false }
        }
    }
    albumToDecrypt?.let { album ->
        DecryptFolderDialog(
            folderName = album.name,
            onConfirm = {
                albumToDecrypt = null
                viewModel.decryptFolderPermanently(album, context as? FragmentActivity)
            },
            onDismiss = { albumToDecrypt = null },
        )
    }
    AnimatedVisibility(
        visibleState = settingsTransition,
        enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        ) + fadeIn(tween(220, easing = FastOutSlowInEasing)),
        exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy),
        ) + fadeOut(tween(180, easing = FastOutSlowInEasing)),
        modifier = Modifier.fillMaxSize().zIndex(300f),
    ) {
        val smartReadyRef = rememberUpdatedState(uiState.smartSearch.ready)
        val exportConfigAction = remember(context, exportZipLauncher, exportLauncher) {
            {
                launchPicker(context) {
                    if (smartReadyRef.value) exportZipLauncher.launch("alexet-config.zip")
                    else exportLauncher.launch("alexet-config.json")
                }
            }
        }
        val importConfigAction = remember(context, importLauncher) {
            { launchPicker(context) { importLauncher.launch(arrayOf("application/json", "application/zip", "text/*", "*/*")) } }
        }
        val onImportModel = remember(context, smartModelLauncher) {
            { launchPicker(context) { smartModelLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) } }
        }
        val smartStatus = smartStatusState.value
        val smartSearchUi = remember(smartStatus, viewModel, onImportModel, uiState.albums, uiState.allAlbums) {
            SmartSearchSettingsUi(
                status = smartStatus,
                onEnable = viewModel::setSmartSearchEnabled,
                onImportModel = onImportModel,
                onRemoveModel = viewModel::removeSmartModel,
                onClearIndex = viewModel::clearSmartIndex,
                loadLicenses = viewModel::smartLicenseText,
                onAiEffects = viewModel::setAiEffects,
                albums = uiState.albums,
                allAlbums = uiState.allAlbums,
                onIndexScope = viewModel::setSmartIndexScope,
                onIndexFolders = viewModel::changeSmartIndexFolders,
                onIndexPaused = viewModel::setSmartIndexPaused,
            )
        }
        val appTools = remember(viewModel) {
            AppTools(
                duplicates = viewModel.duplicateScan,
                onFindDuplicates = viewModel::findDuplicates,
                onCancelDuplicates = viewModel::cancelDuplicates,
                onTrashDuplicates = viewModel::trashDuplicates,
                updates = viewModel.updateState,
                onCheckUpdates = viewModel::setCheckUpdates,
                onCheckUpdatesNow = viewModel::checkUpdatesNow,
            )
        }
        val backgroundUi = remember(viewModel, context) {
            BackgroundSettingsUi(
                onUpdate = viewModel::updateBackground,
                onPickImage = { target, uri -> viewModel.setBackgroundImage(context, target, uri) },
                onRemoveImage = { target -> viewModel.removeBackgroundImage(context, target) },
            )
        }
        CompositionLocalProvider(LocalAppTools provides appTools, LocalBackgroundSettings provides backgroundUi) {
            SettingsScreen(
                settings = uiState.settings,
                albums = uiState.albums,
                allAlbums = uiState.allAlbums,
                wide = wide,
                onChangeAnonymousFolders = viewModel::changeAnonymousFolders,
                onToggleAnonymousFolder = viewModel::toggleAnonymousFolder,
                onRandomizeFileNamesInPrivateFolders = viewModel::setRandomizeFileNamesInPrivateFolders,
                onStripExifInPrivateFolders = viewModel::setStripExifInPrivateFolders,
                onBack = viewModel::closeSettings,
                onContentViewMode = viewModel::setContentViewMode,
                onMultiFolderMemory = viewModel::setMultiFolderMemory,
                onPanelSplitPercent = viewModel::setPanelSplitPercent,
                onAutoFoldSplitEnabled = viewModel::setAutoFoldSplitEnabled,
                onFoldShowsFolders = viewModel::setFoldShowsFolders,
                onDynamicSplit = viewModel::setDynamicSplit,
                onFoldSplitAngleThreshold = viewModel::setFoldSplitAngleThreshold,
                onShowFoldableSettings = viewModel::setShowFoldableSettings,
                smartSearch = smartSearchUi,
                onExpandGrid = viewModel::setExpandGrid,
                onShowFileNames = viewModel::setShowFileNames,
                onOperationsFollowSelectionOrder = viewModel::setOperationsFollowSelectionOrder,
                onVideoDurationFormat = viewModel::setVideoDurationFormat,
                onGridColumns = viewModel::setGridColumns,
                onFileColumns = viewModel::setFileColumns,
                onShowAllFiles = viewModel::setShowAllFiles,
                onShowOtherFileFolders = viewModel::setShowOtherFileFolders,
                onHideRawFiles = viewModel::setHideRawFiles,
                onFoldableFileColumns = viewModel::setFoldableFileColumns,
                onFileSelectMode = viewModel::setFileSelectMode,
                onShowHidden = viewModel::setShowHidden,
                onHideFavoritesFolder = viewModel::setHideFavoritesFolder,
                onSaveSelectionActionsConfig = viewModel::setSelectionActionsConfig,
                onToggleSelectionActionVisibility = viewModel::toggleSelectionActionVisibility,
                onSearchFilesFullScreen = viewModel::setSearchFilesFullScreen,
                onVideoDoubleClickToGallery = viewModel::setVideoDoubleClickToGallery,
                onVideosOnlyInAlexet = viewModel::setVideosOnlyInAlexet,
                onPlayerLikeExternal = viewModel::setPlayerLikeExternal,
                onRememberFolderScrollAcrossSessions = viewModel::setRememberFolderScrollAcrossSessions,
                onNewContentScrollsToTop = viewModel::setNewContentScrollsToTop,
                onAutoplayGifs = viewModel::setAutoplayGifs,
                onNewpipeFolder = viewModel::setNewpipeFolder,
                onShowNavArrows = viewModel::setShowNavArrows,
                onStripExifOnShare = viewModel::setStripExifOnShare,
                onSaveWallpaperResolutions = viewModel::setCustomWallpaperResolutions,
                onExportConfig = exportConfigAction,
                onDebugLoggingChange = viewModel::setDebugLogging,
                onClearDebugLog = viewModel::clearDebugLog,
                onImportConfig = importConfigAction,
                onResetThumbnails = viewModel::rescanLibrary,
                onScrollerOnRight = viewModel::setScrollerOnRight,
                onScrollerEnabled = viewModel::setScrollerEnabled,
                onScrollerSmooth = viewModel::setScrollerSmooth,
                onHighResThumbnails = viewModel::setHighResThumbnails,
                onLightMode = viewModel::setLightMode,
                onUpdatePlayerConfig = viewModel::updatePlayerConfig,
                onUpdateHiddenCover = viewModel::updateHiddenCover,
                onPickHiddenCoverImage = { viewModel.setHiddenCoverImage(context, it) },
            )
        }
    }
    AnimatedVisibility(
        visible = !startupRevealed || coldStarting,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(280, easing = FastOutSlowInEasing)),
        modifier = Modifier.fillMaxSize().zIndex(1000f),
    ) {
        AlexetColdStartLoader()
    }
    }
    }
}

private sealed interface FolderLayerState {
    data object Search : FolderLayerState
    data class FolderContent(val folderId: Long) : FolderLayerState
    data object Grid : FolderLayerState
}

@Composable
private fun GalleryBody(
    uiState: GalleryUiState,
    wide: Boolean,
    isBook: Boolean = false,
    foldSplitTarget: Float = 0.5f,
    folderGridState: LazyGridState,
    onAlbumBounds: (Long, androidx.compose.ui.layout.LayoutCoordinates?) -> Unit,
    onRightPaneBounds: (Rect) -> Unit,
    onFolderClick: (Long) -> Unit,
    onStamp: (Long) -> Unit,
    onFolderDragStart: (Long) -> Unit,
    onFolderDrag: (Offset) -> Unit,
    onFolderDragEnd: () -> Unit,
    onOpenMedia: (GalleryMedia) -> Unit,
    onPlayVideo: (GalleryMedia) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onMarqueeFiles: (List<Long>) -> Unit,
    onToggleAlbum: (Long) -> Unit,
    onMarqueeAlbums: (List<Long>) -> Unit,
    onClosePane: (Long) -> Unit,
    onHitboxSelect: (Int) -> Unit,
    onTwoFingerStart: (Long, Offset) -> Unit,
    onTwoFingerDrag: (Offset) -> Unit,
    onTwoFingerEnd: () -> Unit,
    onSplitDragEnd: (Float, Float, Float) -> Unit,
    onSwapStackedPanes: () -> Unit,
    onGetFolderScroll: (Long) -> FolderScrollPos? = { null },
    onSaveFolderScroll: (Long, Int, Int) -> Unit = { _, _, _ -> },
    onGetFolderGridState: (Long) -> LazyGridState? = { null },
    onContentOrderMove: (Int, Int) -> Unit = { _, _ -> },
    onDecryptFolder: (Album) -> Unit = {},
    onTransientCountChange: (Int?) -> Unit = {},
    /** Drawn over the background picture, under the grid (one full layer only). */
    behindLayer: @Composable BoxScope.() -> Unit = {},
) {
    // Folder deletes' progress, read by each folder tile itself (not part of the screen state).
    val deletingFoldersState = dev.ander.alexet.data.FolderDeleteQueue.jobs.collectAsStateWithLifecycle()
    val searchingFiles = uiState.searchMode.searchesFiles && uiState.query.isNotBlank() && uiState.phoneFolderId == AlbumIds.NONE
    val expand = wide && uiState.settings.contentViewMode == ContentViewMode.EXPAND_FOLDERS
    val phoneOverlay = uiState.phoneFolderId != AlbumIds.NONE && (!wide || expand)
    val leftBrowse = wide &&
        !expand &&
        uiState.settings.contentViewMode == ContentViewMode.MULTI_FOLDER &&
        uiState.phoneFolderId != AlbumIds.NONE
    val searchingFull = searchingFiles && uiState.settings.searchFilesFullScreen
    val twoFingerMove = wide && uiState.settings.contentViewMode.usesFolderDrag()
    val columns = when {
        expand -> uiState.settings.expandColumns
        else -> uiState.settings.gridColumns
    }
    val visibleRows = when {
        expand -> uiState.settings.expandRows
        wide -> 4
        else -> 5
    }
    val folderDrag = twoFingerMove && !uiState.reorderingFolders
    val albumsById = remember(uiState.allAlbums, uiState.trashAlbum, uiState.favoritesAlbum) {
        (uiState.allAlbums + listOf(uiState.trashAlbum, uiState.favoritesAlbum))
            .distinctBy { it.id }
            .associateBy { it.id }
    }

    val currentLayerState: FolderLayerState = when {
        searchingFiles -> FolderLayerState.Search
        phoneOverlay || leftBrowse -> FolderLayerState.FolderContent(uiState.phoneFolderId)
        else -> FolderLayerState.Grid
    }

    val folderLayer: @Composable (Modifier) -> Unit = { modifier ->
        AnimatedContent(
            targetState = currentLayerState,
            transitionSpec = {
                if (initialState is FolderLayerState.Grid && targetState is FolderLayerState.FolderContent) {
                    (slideInHorizontally(initialOffsetX = { it / 4 }, animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                        fadeIn(animationSpec = tween(200)))
                        .togetherWith(
                            slideOutHorizontally(targetOffsetX = { -it / 6 }, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                            fadeOut(animationSpec = tween(160)) +
                            scaleOut(targetScale = 0.95f, animationSpec = tween(220, easing = FastOutSlowInEasing))
                        )
                } else if (initialState is FolderLayerState.FolderContent && targetState is FolderLayerState.Grid) {
                    (slideInHorizontally(initialOffsetX = { -it / 6 }, animationSpec = tween(240, easing = FastOutSlowInEasing)) +
                        fadeIn(animationSpec = tween(200)) +
                        scaleIn(initialScale = 0.95f, animationSpec = tween(240, easing = FastOutSlowInEasing)))
                        .togetherWith(
                            slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                            fadeOut(animationSpec = tween(160))
                        )
                } else {
                    (fadeIn(animationSpec = tween(200)) + scaleIn(initialScale = 0.98f, animationSpec = tween(200)))
                        .togetherWith(fadeOut(animationSpec = tween(160)))
                }
            },
            label = "folderLayerTransition",
            modifier = modifier,
        ) { layerState ->
            when (layerState) {
                is FolderLayerState.Search -> Box(Modifier.fillMaxSize()) {
                val smartResults = uiState.searchMode == SearchMode.SMART
                MediaTiles(
                    media = uiState.searchFiles,
                    columns = if (wide) (uiState.settings.gridColumns + 1).coerceAtMost(30) else uiState.settings.fileColumns,
                    selectedIds = uiState.selectedFileIdsOrdered,
                    dimmed = uiState.dragKind == DragKind.FILES &&
                        uiState.filesDragSourceAlbumId == AlbumIds.NONE,
                    showFileNames = uiState.settings.showFileNames,
                    hiddenIds = uiState.settings.hiddenMediaIds,
                    onOpen = onOpenMedia,
                    onPlayVideo = onPlayVideo,
                    onToggleSelect = onToggleSelect,
                    onMarqueeSelect = onMarqueeFiles,
                    onTransientCountChange = onTransientCountChange,
                    // Split screen: two fingers drag the selection into the other app.
                    twoFingerDragEnabled = LocalExternalFileDrag.current,
                    onTwoFingerStart = { onTwoFingerStart(AlbumIds.NONE, it) },
                    onTwoFingerDrag = onTwoFingerDrag,
                    onTwoFingerEnd = onTwoFingerEnd,
                    linearMarquee = uiState.settings.fileSelectMode == FileSelectMode.LINEAR,
                    videoDoubleClickToGallery = uiState.settings.videoDoubleClickToGallery && !uiState.settings.videosOnlyInAlexet,
                    isLoading = uiState.isLoading,
                    scrollerOnRight = uiState.settings.scrollerOnRight,
                    scrollerEnabled = uiState.settings.scrollerEnabled,
                    scrollerSmooth = uiState.settings.scrollerSmooth,
                    // While AI is still searching there is nothing to say yet: its own animation shows.
                    emptyMessage = if (smartResults && uiState.smartSearching) "" else stringResource(R.string.no_media),
                    gridUnderlay = if (smartResults) ({ state -> AiResultsLayer(uiState, state, behind = true) }) else null,
                    gridOverlay = if (smartResults) ({ state -> AiResultsLayer(uiState, state, behind = false) }) else null,
                    modifier = Modifier.fillMaxSize(),
                )
                if (smartResults) {
                    AiSearchResultsEffects(uiState)
                }
                }
                is FolderLayerState.FolderContent -> {
                    val folderId = layerState.folderId
                    val currentAlbum = albumsById[folderId]
                    val isSecure = currentAlbum?.isSecure == true
                    key(folderId) {
                        // AI search inside this folder: the same effects as on the whole gallery's results.
                        val smartHere = uiState.searchMode == SearchMode.SMART && uiState.query.isNotBlank() && folderId == uiState.phoneFolderId
                        Box(Modifier.fillMaxSize()) {
                        MediaTiles(
                            media = if (uiState.contentOrderMode && uiState.contentOrderFolderId == folderId) {
                                uiState.contentOrderFiles
                            } else {
                                uiState.visibleFilesIn(folderId)
                            },
                            columns = if (wide) uiState.settings.foldableFileColumns else uiState.settings.fileColumns,
                            scrollLabelField = uiState.scrollLabelField(folderId),
                            selectedIds = uiState.selectedFileIdsOrdered,
                            dimmed = uiState.dragKind == DragKind.FILES &&
                                uiState.filesDragSourceAlbumId == folderId,
                            showFileNames = uiState.settings.showFileNames,
                            hiddenIds = uiState.settings.hiddenMediaIds,
                            onOpen = onOpenMedia,
                            onPlayVideo = onPlayVideo,
                            onToggleSelect = onToggleSelect,
                            onMarqueeSelect = onMarqueeFiles,
                            onTransientCountChange = onTransientCountChange,
                            // Split screen: two fingers drag the selection into the other app.
                            twoFingerDragEnabled = LocalExternalFileDrag.current &&
                                !(uiState.contentOrderMode && uiState.contentOrderFolderId == folderId),
                            onTwoFingerStart = { onTwoFingerStart(folderId, it) },
                            onTwoFingerDrag = onTwoFingerDrag,
                            onTwoFingerEnd = onTwoFingerEnd,
                            linearMarquee = uiState.settings.fileSelectMode == FileSelectMode.LINEAR,
                            videoDoubleClickToGallery = uiState.settings.videoDoubleClickToGallery && !uiState.settings.videosOnlyInAlexet,
                            albumId = folderId,
                            gridState = onGetFolderGridState(folderId),
                            initialScrollPos = onGetFolderScroll(folderId),
                            onScrollPosChanged = { idx, off -> onSaveFolderScroll(folderId, idx, off) },
                            emptyMessage = when {
                                // AI is still searching: its own animation shows, not "no files".
                                smartHere && uiState.smartSearching -> ""
                                folderId == AlbumIds.FAVORITES -> stringResource(R.string.favorites_empty)
                                folderId == AlbumIds.TRASH -> stringResource(R.string.trash_empty)
                                else -> stringResource(R.string.no_media)
                            },
                            gridUnderlay = if (smartHere) ({ state -> AiResultsLayer(uiState, state, behind = true) }) else null,
                            gridOverlay = if (smartHere) ({ state -> AiResultsLayer(uiState, state, behind = false) }) else null,
                            isLoading = uiState.isFolderLoading(folderId),
                            contentOrderMode = uiState.contentOrderMode && uiState.contentOrderFolderId == folderId,
                            onContentOrderMove = onContentOrderMove,
                            bottomContentPadding = if (uiState.contentOrderMode && uiState.contentOrderFolderId == folderId) 88.dp else 0.dp,
                            scrollerOnRight = uiState.settings.scrollerOnRight,
                            scrollerEnabled = uiState.settings.scrollerEnabled,
                            scrollerSmooth = uiState.settings.scrollerSmooth,
                            isSecureFolder = isSecure,
                            onDecryptFolderPermanently = if (currentAlbum?.isSecure == true) { { onDecryptFolder(currentAlbum) } } else null,
                            forceScrollToTopOnNewContent = uiState.settings.newContentScrollsToTop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (smartHere) AiSearchResultsEffects(uiState)
                        }
                    }
                }
                is FolderLayerState.Grid -> FolderGrid(
                    albums = uiState.visibleAlbums,
                    columns = columns,
                    visibleRows = visibleRows,
                    hoveredAlbumId = uiState.hoveredAlbumId,
                    stampedAlbumIds = uiState.stampedAlbumIds,
                    // Only whether files are selected: each tap changed the count and every folder tile recomposed.
                    hasFileSelection = uiState.selectedFileIds.isNotEmpty(),
                    selectedAlbumIds = uiState.selectedAlbumIds,
                    folderDragEnabled = folderDrag,
                    dimmed = uiState.dragKind == DragKind.FOLDER,
                    hiddenAlbumIds = remember(uiState.settings.hiddenAlbumIds, uiState.albums) {
                        uiState.settings.hiddenAlbumIds + uiState.albums.filter { it.isHidden }.map { it.id }
                    },
                    anonymousAlbumIds = uiState.settings.anonymousFolderIds,
                    highlightedAlbumId = uiState.highlightedFolderId,
                    onAlbumClick = onFolderClick,
                    onStamp = onStamp,
                    onToggleAlbum = onToggleAlbum,
                    onMarqueeSelect = onMarqueeAlbums,
                    onTransientCountChange = onTransientCountChange,
                    onFolderDragStart = onFolderDragStart,
                    onFolderDrag = onFolderDrag,
                    onFolderDragEnd = onFolderDragEnd,
                    onAlbumBounds = onAlbumBounds,
                    gridState = folderGridState,
                    isLoading = uiState.isLoading,
                    downloadingAlbumIds = uiState.downloadingAlbumIds,
                    deletingFolders = { deletingFoldersState.value },
                    onCancelFolderDelete = dev.ander.alexet.data.FolderDeleteQueue::cancel,
                    containerColor = if (uiState.settings.background.folders.isSet) Color.Transparent else MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
    // The folders' picture behind the folders, the files' one behind a folder's files and the file search.
    val layerBackground = if (currentLayerState is FolderLayerState.Grid) {
        dev.ander.alexet.data.BackgroundTarget.FOLDERS
    } else {
        dev.ander.alexet.data.BackgroundTarget.CONTENT
    }

    if (!wide || expand || phoneOverlay || searchingFull) {
        Box(Modifier.fillMaxSize()) {
            GalleryBackdrop(layerBackground, uiState.settings.background, Modifier.matchParentSize())
            behindLayer()
            folderLayer(Modifier.fillMaxSize())
        }
        return
    }

    // "Dynamic edge": nothing open on the right yet → 50/50; a folder there → the user's split.
    val contentPaneEmpty = when (uiState.settings.contentViewMode) {
        ContentViewMode.LAST_FOLDER, ContentViewMode.CURRENT_SESSION -> albumsById[uiState.contentFolderId] == null
        ContentViewMode.MULTI_FOLDER, ContentViewMode.CLICK_DRAG -> uiState.openFolderIds.isEmpty()
        ContentViewMode.EXPAND_FOLDERS -> false
    }
    val dynamicSplit = uiState.settings.dynamicSplit && !uiState.settings.lightMode
    val splitTarget = if (dynamicSplit && contentPaneEmpty) 0.5f else foldSplitTarget
    // Read only while measuring: a moving edge re-measures the panes, it never recomposes them.
    val lightMode = LocalLightMode.current
    val leftFraction = remember { Animatable(splitTarget) }
    LaunchedEffect(splitTarget, lightMode) {
        if (lightMode) {
            leftFraction.snapTo(splitTarget)
        } else {
            leftFraction.animateTo(
                targetValue = splitTarget,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    // Between Medium and MediumLow: calm, but over in about a third of a second.
                    stiffness = 700f,
                    visibilityThreshold = 0.001f,
                ),
            )
        }
    }

    // Read by the tiles only: they recompose when the edge starts and stops moving, not per frame.
    val paneResizing = remember { derivedStateOf { leftFraction.isRunning } }
    val leftBgColor = if (uiState.settings.background[layerBackground].isSet) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val rightBgColor = if (uiState.settings.background.content.isSet) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surface
    }
    CompositionLocalProvider(LocalPaneResizing provides paneResizing) {
    TwoPaneLayout(leftFraction = { leftFraction.value }, dividerWidth = 1.dp) {
        Surface(
            modifier = Modifier.fillMaxHeight(),
            color = leftBgColor,
        ) {
            Box(Modifier.fillMaxSize()) {
                GalleryBackdrop(layerBackground, uiState.settings.background, Modifier.matchParentSize())
                behindLayer()
                folderLayer(Modifier.fillMaxSize())
            }
        }
        VerticalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        )
        Surface(
            modifier = Modifier.fillMaxHeight(),
            color = rightBgColor,
        ) {
            PaneBackdrop(uiState.settings.background.content, Modifier.fillMaxSize())
            ContentHost(
                uiState = uiState,
                albumsById = albumsById,
                onOpenMedia = onOpenMedia,
                onPlayVideo = onPlayVideo,
                onToggleSelect = onToggleSelect,
                onDecryptFolder = onDecryptFolder,
                onMarqueeFiles = onMarqueeFiles,
                onClosePane = onClosePane,
                onHitboxSelect = onHitboxSelect,
                onTwoFingerStart = onTwoFingerStart,
                onTwoFingerDrag = onTwoFingerDrag,
                onTwoFingerEnd = onTwoFingerEnd,
                onPaneBounds = onRightPaneBounds,
                onSplitDragEnd = onSplitDragEnd,
                onSwapStackedPanes = onSwapStackedPanes,
                onGetFolderScroll = onGetFolderScroll,
                onSaveFolderScroll = onSaveFolderScroll,
                onGetFolderGridState = onGetFolderGridState,
                onContentOrderMove = onContentOrderMove,
                onTransientCountChange = onTransientCountChange,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    }
}

fun Modifier.threeFingerSwipeDown(onRefresh: () -> Unit): Modifier = pointerInput(onRefresh) {
    val thresholdPx = 70.dp.toPx()
    awaitEachGesture {
        var tracking = false
        var startY = 0f
        var triggered = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val changes = event.changes
            var pressedCount = 0
            var sumY = 0f
            for (i in changes.indices) {
                val c = changes[i]
                if (c.pressed) {
                    pressedCount++
                    sumY += c.position.y
                }
            }
            if (pressedCount >= 3) {
                val currentY = sumY / pressedCount
                if (!tracking) {
                    tracking = true
                    startY = currentY
                    triggered = false
                } else if (!triggered && (currentY - startY) > thresholdPx) {
                    triggered = true
                    onRefresh()
                    for (i in changes.indices) {
                        val c = changes[i]
                        if (c.pressed) c.consume()
                    }
                }
            } else if (pressedCount == 0) {
                tracking = false
                triggered = false
                break
            }
        }
    }
}

@Composable
private fun DragFloatingPreview(
    dragKind: DragKind,
    draggingFolderId: Long,
    albums: List<Album>,
    selectedCount: Int,
    pointerWindowProvider: () -> Offset,
    rootInWindowProvider: () -> Offset,
) {
    if (dragKind == DragKind.NONE) return
    val folderDrag = dragKind == DragKind.FOLDER
    val draggingAlbum = albums.firstOrNull { it.id == draggingFolderId }
    val folderSize = 112.dp
    val previewShape = if (folderDrag) {
        RoundedCornerShape(AlexetDesignTokens.FolderCardCorner)
    } else {
        CircleShape
    }
    val density = LocalDensity.current
    val fallbackHalfW = with(density) { (if (folderDrag) folderSize else 136.dp).toPx() / 2f }
    val fallbackHalfH = with(density) { (if (folderDrag) folderSize else 48.dp).toPx() / 2f }
    var measuredSize by remember(dragKind) { mutableStateOf(IntSize.Zero) }

    Surface(
        modifier = Modifier
            .offset {
                val pointer = pointerWindowProvider()
                if (!pointer.isSpecified) return@offset IntOffset.Zero
                val rootInWindow = rootInWindowProvider()
                val local = pointer - rootInWindow
                val halfW = if (measuredSize.width > 0) measuredSize.width / 2f else fallbackHalfW
                val halfH = if (measuredSize.height > 0) measuredSize.height / 2f else fallbackHalfH
                IntOffset(
                    (local.x - halfW).roundToInt(),
                    (local.y - halfH).roundToInt(),
                )
            }
            .onSizeChanged { measuredSize = it }
            .then(if (folderDrag) Modifier.size(folderSize) else Modifier),
        shape = previewShape,
        shadowElevation = if (folderDrag) 12.dp else 10.dp,
        color = if (folderDrag) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        contentColor = if (folderDrag) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
    ) {
        if (folderDrag && draggingAlbum != null) {
            FolderCover(
                album = draggingAlbum,
                shape = previewShape,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(
                        R.string.selected_count,
                        selectedCount,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                )
            }
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is android.content.ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
private fun GalleryLeftPaneForEditor(
    uiState: GalleryUiState,
    folderId: Long,
    onAlbumClick: (Long) -> Unit,
    onStartDragSticker: (GalleryMedia, Offset) -> Unit,
    onDragSticker: (Offset) -> Unit,
    onEndDragSticker: () -> Unit,
    onCancelDragSticker: () -> Unit,
    onBack: () -> Unit,
    folderGridState: LazyGridState,
    modifier: Modifier = Modifier,
) {
    // Folder deletes' progress, read by each folder tile itself (not part of the screen state).
    val deletingFoldersState = dev.ander.alexet.data.FolderDeleteQueue.jobs.collectAsStateWithLifecycle()
    val currentAlbum = remember(folderId, uiState.allAlbums) {
        uiState.allAlbums.find { it.id == folderId }
    }
    val inFolder = folderId != AlbumIds.NONE

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (inFolder) {
                FilledTonalIconButton(
                    onClick = onBack,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.navigate_up),
                    )
                }
            } else {
                Spacer(Modifier.width(4.dp))
            }
            // Explicit colours: inside the editor the inherited content colour is a dark one.
            Text(
                text = if (inFolder) (currentAlbum?.name ?: "") else stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        )

        // Body
        Box(Modifier.fillMaxSize()) {
            if (inFolder) {
                val visibleFiles = uiState.visibleFilesIn(folderId)
                val files = remember(visibleFiles) {
                    visibleFiles.filter { !it.isVideo && !it.isOtherFile && !it.isEncrypted }.distinctBy { it.id }
                }
                if (files.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        GalleryEmptyState(
                            icon = Icons.Rounded.PhotoLibrary,
                            title = stringResource(R.string.no_media),
                        )
                    }
                } else {
                    val stickerTileShape = remember { RoundedCornerShape(8.dp) }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(files, key = { it.id }) { media ->
                            var itemBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(stickerTileShape)
                                    .onGloballyPositioned { coords ->
                                        itemBoundsInRoot = coords.boundsInRoot()
                                    }
                                    .pointerInput(media.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { localOffset ->
                                                onStartDragSticker(media, itemBoundsInRoot.topLeft + localOffset)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                onDragSticker(dragAmount)
                                            },
                                            onDragEnd = {
                                                onEndDragSticker()
                                            },
                                            onDragCancel = {
                                                onCancelDragSticker()
                                            },
                                        )
                                    },
                            ) {
                                SquareThumbnail(
                                    media = media,
                                    shape = stickerTileShape,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                }
            } else {
                FolderGrid(
                    albums = uiState.visibleAlbums,
                    columns = 3,
                    visibleRows = 4,
                    hoveredAlbumId = AlbumIds.NONE,
                    stampedAlbumIds = emptySet(),
                    hasFileSelection = false,
                    selectedAlbumIds = emptySet(),
                    selectionEnabled = false,
                    folderDragEnabled = false,
                    dimmed = false,
                    hiddenAlbumIds = remember(uiState.settings.hiddenAlbumIds, uiState.albums) {
                        uiState.settings.hiddenAlbumIds + uiState.albums.filter { it.isHidden }.map { it.id }
                    },
                    anonymousAlbumIds = uiState.settings.anonymousFolderIds,
                    highlightedAlbumId = AlbumIds.NONE,
                    onAlbumClick = onAlbumClick,
                    onStamp = {},
                    onToggleAlbum = {},
                    onMarqueeSelect = {},
                    onFolderDragStart = {},
                    onFolderDrag = {},
                    onFolderDragEnd = {},
                    onAlbumBounds = { _, _ -> },
                    gridState = folderGridState,
                    isLoading = uiState.isLoading,
                    downloadingAlbumIds = uiState.downloadingAlbumIds,
                    deletingFolders = { deletingFoldersState.value },
                    onCancelFolderDelete = dev.ander.alexet.data.FolderDeleteQueue::cancel,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}


@Composable
private fun ContentOrderBottomBar(
    renameNumeric: Boolean,
    isAnonymous: Boolean,
    onRenameNumericChange: (Boolean) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 8.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = onSave,
                modifier = Modifier.height(44.dp),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp),
                shape = CircleShape,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.save),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Box {
                FilledTonalIconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = stringResource(R.string.more_options),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = RoundedCornerShape(20.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.content_order_rename_numeric)) },
                        onClick = {
                            menuOpen = false
                            if (!isAnonymous) onRenameNumericChange(true)
                        },
                        enabled = !isAnonymous,
                        leadingIcon = {
                            if (renameNumeric && !isAnonymous) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                            }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.content_order_keep_names)) },
                        onClick = {
                            menuOpen = false
                            onRenameNumericChange(false)
                        },
                        leadingIcon = {
                            if (!renameNumeric || isAnonymous) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                            }
                        },
                    )
                    if (isAnonymous) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.content_order_anonymous_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            onClick = { menuOpen = false },
                            enabled = false,
                        )
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AlexetColdStartLoader() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // Same black as the system splash so the hand-over has no grey flash.
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.16f),
            modifier = Modifier.size(104.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (LocalLightMode.current) {
                    // Light mode: a plain spinner instead of the morphing shapes.
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp),
                    )
                } else {
                    LoadingIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp),
                    )
                }
            }
        }
    }
}

/**
 * Opens a system file/folder picker. Some devices (TVs, stripped builds) have none, and the
 * launch then throws instead of doing nothing.
 */
private fun launchPicker(context: android.content.Context, launch: () -> Unit) {
    try {
        launch()
    } catch (e: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(context, R.string.no_file_picker, android.widget.Toast.LENGTH_SHORT).show()
    }
}

/**
 * Takes every touch that no control inside took: a full-screen layer (editor, viewer) passed the
 * touches on its empty spots to the folder below, and a tap beside a button opened a file there.
 */
private fun Modifier.blockTouchesBelow(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent()
    }
}

/**
 * AI effects on the results grid, under it ([behind]) or over it: the edge glow when results
 * arrive (on its chosen layer) and the Nexus lights in the gaps between the tiles.
 */
@Composable
private fun BoxScope.AiResultsLayer(uiState: GalleryUiState, state: androidx.compose.foundation.lazy.grid.LazyGridState, behind: Boolean) {
    val config = uiState.settings.aiEffects
    if (config.style(dev.ander.alexet.data.AiEffect.RESULTS_EDGE).behind == behind) {
        dev.ander.alexet.ui.components.aiglow.AiEdgeGlow(config, uiState.smartResultsVersion, Modifier.matchParentSize())
    }
    if (!behind) {
        // Synced with MediaTiles: AlexetDesignTokens.MediaGridGap between tiles, MediaGridOuterPadding around them.
        val density = LocalDensity.current
        val gap = with(density) { AlexetDesignTokens.MediaGridGap.toPx() }
        val startPadding = with(density) { MediaGridOuterPadding.toPx() }
        dev.ander.alexet.ui.components.aiglow.AiNexus(
            config = config,
            active = !uiState.smartSearching && uiState.smartResultIds.isNotEmpty(),
            grid = { nexusGridOf(state, gap, startPadding = startPadding) },
            trigger = uiState.smartResultsVersion,
            modifier = Modifier.matchParentSize(),
        )
    }
}

/**
 * The visible tiles of [state] for the Nexus lights, in the grid container's coordinates: item
 * offsets leave out the content padding ([startPadding] across, viewportStartOffset down).
 */
private fun nexusGridOf(
    state: androidx.compose.foundation.lazy.grid.LazyGridState,
    gap: Float,
    startPadding: Float,
): dev.ander.alexet.ui.components.aiglow.NexusGrid? {
    val info = state.layoutInfo
    val items = info.visibleItemsInfo
    if (items.isEmpty()) return null
    val dx = startPadding
    val dy = -info.viewportStartOffset.toFloat()
    val first = items.first()
    val pitch = first.size.height + gap
    return dev.ander.alexet.ui.components.aiglow.NexusGrid.of(
        cells = items.map {
            dev.ander.alexet.ui.components.aiglow.NexusCell(
                rect = androidx.compose.ui.geometry.Rect(
                    it.offset.x + dx,
                    it.offset.y + dy,
                    it.offset.x + it.size.width + dx,
                    it.offset.y + it.size.height + dy,
                ),
                row = it.row,
                column = it.column,
            )
        },
        gap = gap,
        scrollY = first.row * pitch - (first.offset.y + dy),
        endsHere = items.last().index == info.totalItemsCount - 1,
    )
}

/** The loading animation in the middle of the AI search results when a search takes a moment. */
@Composable
private fun BoxScope.AiSearchResultsEffects(uiState: GalleryUiState) {
    val config = uiState.settings.aiEffects
    var showLoader by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.smartSearching) {
        if (uiState.smartSearching) {
            kotlinx.coroutines.delay(AI_LOADER_DELAY_MS)
            showLoader = true
        } else {
            showLoader = false
        }
    }
    AnimatedVisibility(
        visible = showLoader,
        enter = fadeIn(tween(250)) + scaleIn(initialScale = 0.85f),
        exit = fadeOut(tween(200)),
        modifier = Modifier.align(Alignment.Center),
    ) {
        dev.ander.alexet.ui.components.aiglow.AiLoader(config)
    }
}

/** A search answered quicker than this shows no loading animation. */
private const val AI_LOADER_DELAY_MS = 250L

/**
 * Isolated refresh / full-rescan progress pill so per-file scan ticks only recompose this pill
 * instead of the entire [GalleryApp] tree.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RefreshProgressPill(
    isRefreshing: Boolean,
    fullScanFlow: kotlinx.coroutines.flow.StateFlow<dev.ander.alexet.data.FullScanProgress?>,
    modifier: Modifier = Modifier,
) {
    val fullScan by fullScanFlow.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = isRefreshing || fullScan != null,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (LocalLightMode.current) {
                    // Light mode: a plain spinner instead of the morphing shapes.
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    LoadingIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                val scan = fullScan
                Text(
                    text = when {
                        scan == null -> stringResource(R.string.refreshing)
                        scan.phase == dev.ander.alexet.data.FullScanProgress.Phase.LIBRARY ->
                            stringResource(R.string.rescan_progress_library)
                        scan.phase == dev.ander.alexet.data.FullScanProgress.Phase.FOLDERS ->
                            stringResource(R.string.rescan_progress_folders, scan.done)
                        else -> stringResource(R.string.rescan_progress_files, scan.done, scan.total)
                    },
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
