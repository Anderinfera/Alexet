package dev.ander.alexet.ui.wallpaper

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.ander.alexet.R
import dev.ander.alexet.data.AppSettings
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.data.ImageEditEngine
import dev.ander.alexet.foldable.rememberFoldableState
import dev.ander.alexet.ui.components.animateFloatAsState
import dev.ander.alexet.ui.theme.AlexetTheme
import dev.ander.alexet.ui.theme.tabular
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@androidx.compose.runtime.Immutable
data class WallpaperCropRequest(
    val media: GalleryMedia,
    val whichFlags: Int,
)

@androidx.compose.runtime.Immutable
data class WallpaperCropResult(
    val crop: CropRectPx,
    val outputWidth: Int,
    val outputHeight: Int,
    val previewScreen: WallpaperPreviewScreen,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperCropScreen(
    media: GalleryMedia,
    @Suppress("UNUSED_PARAMETER") whichFlags: Int,
    applying: Boolean,
    settings: AppSettings? = null,
    onSaveResolutions: ((Int, Int, Int, Int) -> Unit)? = null,
    onConfirm: (WallpaperCropResult) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val foldableState = rememberFoldableState()
    var showResolutionsDialog by rememberSaveable { mutableStateOf(false) }
    val targets = remember(
        context,
        foldableState.windowSizeClass,
        foldableState.foldingFeature,
        settings?.customWallpaperFoldedWidth,
        settings?.customWallpaperFoldedHeight,
        settings?.customWallpaperUnfoldedWidth,
        settings?.customWallpaperUnfoldedHeight,
        settings?.lastDetectedFoldedWidth,
        settings?.lastDetectedFoldedHeight,
        settings?.lastDetectedUnfoldedWidth,
        settings?.lastDetectedUnfoldedHeight,
    ) {
        resolveWallpaperScreenTargets(context, foldableState, settings)
    }

    // Saved (with the zoom and position below): a process restart brings back the same crop.
    var previewScreen by rememberSaveable {
        mutableStateOf(
            if (foldableState.isMediumWidth || foldableState.isExpandedWidth) {
                WallpaperPreviewScreen.UNFOLDED
            } else {
                WallpaperPreviewScreen.FOLDED
            },
        )
    }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember { mutableStateOf(false) }

    var userScale by rememberSaveable { mutableFloatStateOf(1f) }
    var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
    var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
    // A restored crop is not reset by the first decode and the first screen pick.
    val restoredCrop = remember { userScale != 1f || offsetX != 0f || offsetY != 0f }
    var keepCropOnDecode by remember { mutableStateOf(restoredCrop) }
    var keepCropOnScreen by remember { mutableStateOf(restoredCrop) }
    var frameW by remember { mutableFloatStateOf(1f) }
    var frameH by remember { mutableFloatStateOf(1f) }

    BackHandler {
        if (!applying) onCancel()
    }

    LaunchedEffect(media.id, media.uri, media.absolutePath) {
        loadFailed = false
        bitmap = null
        val decoded = withContext(Dispatchers.IO) {
            try {
                val file = media.absolutePath?.let { File(it) }?.takeIf { it.exists() }
                if (media.isEncrypted && file != null) {
                    val key = dev.ander.alexet.data.SecureFolderManager.getActiveKeyForFile(file)
                    val bytes = key?.let { dev.ander.alexet.data.SecureRamCache.getOrDecrypt(file, it, cache = true) }
                    if (bytes == null || bytes.isEmpty()) {
                        null
                    } else {
                        try {
                            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                                null
                            } else {
                                var sample = 1
                                val largest = maxOf(bounds.outWidth, bounds.outHeight)
                                while (largest / sample > 4096) sample *= 2
                                val opts = android.graphics.BitmapFactory.Options().apply {
                                    inSampleSize = sample
                                    inPreferredConfig = Bitmap.Config.ARGB_8888
                                }
                                val raw = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                                if (raw != null) {
                                    val orient = runCatching {
                                        androidx.exifinterface.media.ExifInterface(java.io.ByteArrayInputStream(bytes))
                                            .getAttributeInt(
                                                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                                                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL,
                                            )
                                    }.getOrDefault(androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL)
                                    try {
                                        val oriented = ImageEditEngine.applyExifOrientation(raw, orient)
                                        if (oriented !== raw) raw.recycle()
                                        oriented
                                    } catch (t: Throwable) {
                                        if (!raw.isRecycled) raw.recycle()
                                        throw t
                                    }
                                } else {
                                    null
                                }
                            }
                        } finally {
                            java.util.Arrays.fill(bytes, 0.toByte())
                        }
                    }
                } else {
                    ImageEditEngine.decodeSourceBitmap(
                        context = context,
                        sourceFile = file,
                        sourceUri = media.uri,
                        maxDim = 4096,
                    )
                }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
                null
            } catch (_: OutOfMemoryError) {
                null
            }
        }
        if (decoded == null) {
            loadFailed = true
        } else {
            bitmap = decoded
            if (keepCropOnDecode) {
                keepCropOnDecode = false
            } else {
                userScale = 1f
                offsetX = 0f
                offsetY = 0f
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Drop reference instead of manual recycle(): Compose/RenderThread may still draw the
            // last frame of the exit transition before NativeAllocationRegistry reclaims the bitmap.
            bitmap = null
        }
    }

    LaunchedEffect(previewScreen) {
        if (keepCropOnScreen) {
            keepCropOnScreen = false
            return@LaunchedEffect
        }
        userScale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    val frameAspect = targets.aspectFor(previewScreen)
    val desiredForOutput = targets.sizeFor(previewScreen)

    AlexetTheme(darkTheme = true) {
        val colors = MaterialTheme.colorScheme
        val tonalIconColors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
        )

        Surface(
            modifier = modifier
                .fillMaxSize()
                .zIndex(400f),
            color = Color.Black,
            contentColor = colors.onSurface,
        ) {
            Column(Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = onCancel,
                        enabled = !applying,
                        colors = tonalIconColors,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cancel),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.wallpaper_crop_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (onSaveResolutions != null && settings != null) {
                        FilledTonalIconButton(
                            onClick = { showResolutionsDialog = true },
                            enabled = !applying,
                            colors = tonalIconColors,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.wallpaper_resolutions_title),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val bmp = bitmap ?: return@Button
                            val crop = cropRectInImagePixels(
                                imageWidth = bmp.width,
                                imageHeight = bmp.height,
                                frameWidth = frameW,
                                frameHeight = frameH,
                                userScale = userScale,
                                offsetX = offsetX,
                                offsetY = offsetY,
                            )
                            val out = outputSizeForAspect(
                                frameAspect = frameAspect,
                                desiredWidth = desiredForOutput.width,
                                desiredHeight = desiredForOutput.height,
                            )
                            onConfirm(
                                WallpaperCropResult(
                                    crop = crop,
                                    outputWidth = out.width,
                                    outputHeight = out.height,
                                    previewScreen = previewScreen,
                                ),
                            )
                        },
                        enabled = !applying && bitmap != null && !loadFailed,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceContainerHigh,
                            disabledContentColor = colors.onSurface.copy(alpha = 0.38f),
                        ),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.done),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // Horizontally scrollable ScreenChip row (never truncates on narrow cover screens)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScreenChip(
                        selected = previewScreen == WallpaperPreviewScreen.FOLDED,
                        label = stringResource(R.string.wallpaper_screen_folded),
                        shortLabel = "${targets.foldedWidth}×${targets.foldedHeight}",
                        enabled = !applying,
                        onClick = { previewScreen = WallpaperPreviewScreen.FOLDED },
                    )
                    ScreenChip(
                        selected = previewScreen == WallpaperPreviewScreen.UNFOLDED,
                        label = stringResource(R.string.wallpaper_screen_unfolded),
                        shortLabel = "${targets.unfoldedWidth}×${targets.unfoldedHeight}",
                        enabled = !applying,
                        onClick = { previewScreen = WallpaperPreviewScreen.UNFOLDED },
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .clipToBounds(),
                ) {
                    val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val (fw, fh) = fitFrameSize(containerW, containerH, frameAspect)
                    SideEffect {
                        frameW = fw
                        frameH = fh
                    }

                    val bmp = bitmap
                    LaunchedEffect(fw, fh, bmp) {
                        val b = bmp ?: return@LaunchedEffect
                        val clampedScale = userScale.coerceIn(1f, 8f)
                        val base = coverScale(b.width.toFloat(), b.height.toFloat(), fw, fh)
                        val (cx, cy) = clampPan(
                            offsetX,
                            offsetY,
                            b.width * base * clampedScale,
                            b.height * base * clampedScale,
                            fw,
                            fh,
                        )
                        if (clampedScale != userScale) userScale = clampedScale
                        if (cx != offsetX) offsetX = cx
                        if (cy != offsetY) offsetY = cy
                    }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            loadFailed -> {
                                Text(
                                    text = stringResource(R.string.wallpaper_set_failed),
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            bmp == null -> {
                                CircularProgressIndicator(color = colors.primary)
                            }
                            else -> {
                                WallpaperCropViewport(
                                    bitmap = bmp,
                                    frameWidth = fw,
                                    frameHeight = fh,
                                    userScale = userScale,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    gestureEnabled = !applying,
                                    onTransform = { zoomChange, pan ->
                                        val newScale = (userScale * zoomChange).coerceIn(1f, 8f)
                                        val base = coverScale(
                                            bmp.width.toFloat(),
                                            bmp.height.toFloat(),
                                            fw,
                                            fh,
                                        )
                                        val drawnW = bmp.width * base * newScale
                                        val drawnH = bmp.height * base * newScale
                                        val (cx, cy) = clampPan(
                                            offsetX + pan.x,
                                            offsetY + pan.y,
                                            drawnW,
                                            drawnH,
                                            fw,
                                            fh,
                                        )
                                        userScale = newScale
                                        offsetX = cx
                                        offsetY = cy
                                    },
                                )
                            }
                        }

                        if (applying) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(28.dp),
                                    color = colors.surfaceContainerHigh,
                                    tonalElevation = 6.dp,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        CircularProgressIndicator(color = colors.primary)
                                        Text(
                                            text = stringResource(R.string.setting_wallpaper),
                                            color = colors.onSurface,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom tonal hint pill
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.wallpaper_crop_hint),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (showResolutionsDialog && settings != null && onSaveResolutions != null) {
            WallpaperScreenResolutionsDialog(
                settings = settings,
                onSave = onSaveResolutions,
                onDismiss = { showResolutionsDialog = false },
            )
        }
    }
}

@Composable
private fun ScreenChip(
    selected: Boolean,
    label: String,
    shortLabel: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = colors.outlineVariant.copy(alpha = 0.35f),
            selectedBorderColor = Color.Transparent,
        ),
        label = {
            Text(
                text = "$shortLabel · $label",
                style = MaterialTheme.typography.labelMedium.tabular(),
                maxLines = 1,
                softWrap = false,
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.primaryContainer,
            selectedLabelColor = colors.onPrimaryContainer,
            containerColor = colors.surfaceContainerHigh,
            labelColor = colors.onSurface,
        ),
    )
}

@Composable
private fun WallpaperCropViewport(
    bitmap: Bitmap,
    frameWidth: Float,
    frameHeight: Float,
    userScale: Float,
    offsetX: Float,
    offsetY: Float,
    gestureEnabled: Boolean,
    onTransform: (zoomChange: Float, pan: Offset) -> Unit,
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val density = LocalDensity.current
    val base = coverScale(
        bitmap.width.toFloat(),
        bitmap.height.toFloat(),
        frameWidth,
        frameHeight,
    )
    val clampedScale = userScale.coerceIn(1f, 8f)
    val total = base * clampedScale
    val (clampedOffsetX, clampedOffsetY) = clampPan(
        offsetX,
        offsetY,
        bitmap.width * total,
        bitmap.height * total,
        frameWidth,
        frameHeight,
    )
    val onTransformState = rememberUpdatedState(onTransform)
    var isDragging by remember { mutableStateOf(false) }
    val gridAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        label = "WallpaperGridAlpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(gestureEnabled) {
                if (!gestureEnabled) {
                    isDragging = false
                    return@pointerInput
                }
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        isDragging = event.changes.any { it.pressed }
                    }
                }
            }
            .pointerInput(gestureEnabled, frameWidth, frameHeight, bitmap.width, bitmap.height) {
                if (!gestureEnabled) return@pointerInput
                detectTransformGestures { _, pan, zoom, _ ->
                    onTransformState.value(zoom, pan)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = imageBitmap,
            contentDescription = null,
            // Exactly the bitmap's pixel size, unconstrained by the screen, drawn edge to edge: the
            // crop math takes the drawn size as bitmap x total. (width/height were shrunk to the
            // parent and then fitted again, so the preview looked smaller than the saved crop.)
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .requiredSize(
                    width = with(density) { bitmap.width.toDp() },
                    height = with(density) { bitmap.height.toDp() },
                )
                .graphicsLayer {
                    scaleX = total
                    scaleY = total
                    translationX = clampedOffsetX
                    translationY = clampedOffsetY
                },
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameLeft = (size.width - frameWidth) / 2f
            val frameTop = (size.height - frameHeight) / 2f
            val frameRight = frameLeft + frameWidth
            val frameBottom = frameTop + frameHeight
            val scrim = Color.Black.copy(alpha = 0.58f)

            drawRect(scrim, Offset.Zero, Size(size.width, frameTop.coerceAtLeast(0f)))
            drawRect(
                scrim,
                Offset(0f, frameBottom),
                Size(size.width, (size.height - frameBottom).coerceAtLeast(0f)),
            )
            drawRect(scrim, Offset(0f, frameTop), Size(frameLeft.coerceAtLeast(0f), frameHeight))
            drawRect(
                scrim,
                Offset(frameRight, frameTop),
                Size((size.width - frameRight).coerceAtLeast(0f), frameHeight),
            )

            // Subtle rule-of-thirds grid while dragging
            if (gridAlpha > 0.01f) {
                val thirdW = frameWidth / 3f
                val thirdH = frameHeight / 3f
                val gridColor = Color.White.copy(alpha = 0.36f * gridAlpha)
                val gridStroke = 1.dp.toPx()
                drawLine(gridColor, Offset(frameLeft + thirdW, frameTop), Offset(frameLeft + thirdW, frameBottom), strokeWidth = gridStroke)
                drawLine(gridColor, Offset(frameLeft + 2 * thirdW, frameTop), Offset(frameLeft + 2 * thirdW, frameBottom), strokeWidth = gridStroke)
                drawLine(gridColor, Offset(frameLeft, frameTop + thirdH), Offset(frameRight, frameTop + thirdH), strokeWidth = gridStroke)
                drawLine(gridColor, Offset(frameLeft, frameTop + 2 * thirdH), Offset(frameRight, frameTop + 2 * thirdH), strokeWidth = gridStroke)
            }

            // Crisp white crop frame border
            drawRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(frameLeft, frameTop),
                size = Size(frameWidth, frameHeight),
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // Google-style corner accent brackets
            val cornerLen = minOf(22.dp.toPx(), frameWidth / 4f, frameHeight / 4f)
            val cornerStroke = 3.5.dp.toPx()
            val bracketColor = Color.White
            // Top-Left
            drawLine(bracketColor, Offset(frameLeft, frameTop), Offset(frameLeft + cornerLen, frameTop), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(frameLeft, frameTop), Offset(frameLeft, frameTop + cornerLen), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            // Top-Right
            drawLine(bracketColor, Offset(frameRight, frameTop), Offset(frameRight - cornerLen, frameTop), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(frameRight, frameTop), Offset(frameRight, frameTop + cornerLen), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            // Bottom-Left
            drawLine(bracketColor, Offset(frameLeft, frameBottom), Offset(frameLeft + cornerLen, frameBottom), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(frameLeft, frameBottom), Offset(frameLeft, frameBottom - cornerLen), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            // Bottom-Right
            drawLine(bracketColor, Offset(frameRight, frameBottom), Offset(frameRight - cornerLen, frameBottom), strokeWidth = cornerStroke, cap = StrokeCap.Round)
            drawLine(bracketColor, Offset(frameRight, frameBottom), Offset(frameRight, frameBottom - cornerLen), strokeWidth = cornerStroke, cap = StrokeCap.Round)
        }
    }
}
