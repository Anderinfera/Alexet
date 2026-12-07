package dev.ander.alexet.ui.gallery

import android.content.Context
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Iso
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.ShutterSpeed
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.ander.alexet.R
import dev.ander.alexet.data.Album
import dev.ander.alexet.data.AlbumIds
import dev.ander.alexet.data.FolderDetails
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.ui.components.ExpressiveDialogDivider
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.components.LocalVideoDurationFormat
import dev.ander.alexet.ui.components.formatBytes
import dev.ander.alexet.ui.components.formatDuration
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Optional override for info card surface tint (e.g. elevated dark cards in TopDetailsPanel). */
internal val LocalInfoCardColor = compositionLocalOf { Color.Unspecified }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaInfoSheet(
    media: List<GalleryMedia>,
    albums: List<Album> = emptyList(),
    /** Total size of the given folders' files; runs off the main thread. */
    albumsSizeBytes: (List<Album>) -> Long = { 0L },
    /** One folder's full info (path, files, dates); runs off the main thread. */
    folderDetails: (Album) -> FolderDetails? = { null },
    onDismiss: () -> Unit,
) {
    // Summed over the whole library (~10k rows): computed once per opened sheet, in the background.
    val foldersSize by produceState<Long?>(initialValue = null, albums) {
        value = if (albums.isEmpty()) 0L else withContext(Dispatchers.Default) { albumsSizeBytes(albums) }
    }
    val singleFolder = albums.singleOrNull()?.takeIf { media.isEmpty() }
    val details by produceState<FolderDetails?>(initialValue = null, singleFolder) {
        value = singleFolder?.let { album -> withContext(Dispatchers.IO) { runCatching { folderDetails(album) }.getOrNull() } }
    }
    val singleFile = media.size == 1 && albums.isEmpty()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // One file: the sheet opens half way with the usual info; pulled up, it shows the rest
        // (camera, exposure, place, codecs...) below it.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = !singleFile),
        shape = RoundedCornerShape(
            topStart = AlexetDesignTokens.SheetCorner,
            topEnd = AlexetDesignTokens.SheetCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // No stretch at the ends: with the sheet's own drag it shook the sheet when the
                // list (two files compared) was pulled up slowly.
                .verticalScroll(rememberScrollState(), overscrollEffect = null)
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .padding(bottom = 32.dp),
        ) {
            when {
                singleFile -> {
                    SingleFileDetailsBody(media.first())
                }
                albums.size == 1 && media.isEmpty() -> SingleAlbumInfo(albums.first(), details, foldersSize)
                else -> {
                    SelectionSummary(media, albums, foldersSize)
                    // Two files: compared detail by detail under the totals.
                    if (media.size == 2 && albums.isEmpty()) FileComparison(media[0], media[1])
                }
            }
        }
    }
}

@Composable
private fun resolveInfoCardColor(): Color {
    val override = LocalInfoCardColor.current
    return if (override != Color.Unspecified) override else MaterialTheme.colorScheme.surfaceContainerLow
}

@Composable
private fun InfoSheetHeader(
    title: String,
    copyableTitle: Boolean,
    onCopyTitle: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .then(
                    if (copyableTitle && onCopyTitle != null) {
                        Modifier.clickable(onClick = onCopyTitle)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (copyableTitle && onCopyTitle != null) {
                Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCopyTitle)
            } else {
                Modifier
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.info_copy_hint),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun InfoSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 6.dp, top = 12.dp, bottom = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = resolveInfoCardColor(),
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun QuickSpecPill(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.tabular(),
                maxLines = 1,
            )
        }
    }
}

private data class SingleFileProbeResult(
    val resolution: Pair<Int, Int>?,
    val durationMs: Long,
    val moreRows: List<MoreInfoRow>?,
)

/**
 * Renders [SingleFileInfo] followed by [MoreFileInfo] using a single background I/O pass
 * (one [MediaMetadataRetriever] for videos, one [ExifInterface] for photos) instead of opening
 * the file twice concurrently.
 */
@Composable
internal fun SingleFileDetailsBody(
    item: GalleryMedia,
    moreMinHeight: Dp = 220.dp,
) {
    val context = LocalContext.current
    val initialRes = if (item.width > 0 && item.height > 0) item.width to item.height else null
    val initialDur = if (item.durationMs > 0L) item.durationMs else 0L
    val probed by produceState(
        initialValue = SingleFileProbeResult(initialRes, initialDur, null),
        item.id,
        item.absolutePath,
        item.dateModifiedMs,
        item.sizeBytes,
        item.width,
        item.height,
        item.durationMs,
        item.isEncrypted,
        item.isOtherFile,
    ) {
        value = withContext(Dispatchers.IO) {
            runCatching { readSingleFileDetails(context, item, initialRes, initialDur) }
                .getOrElse { SingleFileProbeResult(initialRes, initialDur, emptyList()) }
        }
    }
    SingleFileInfoContent(
        item = item,
        resolution = probed.resolution,
        durationMs = probed.durationMs,
    )
    MoreFileInfoContent(
        rows = probed.moreRows,
        minHeight = moreMinHeight,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SingleFileInfo(item: GalleryMedia) {
    val context = LocalContext.current
    val initialRes = if (item.width > 0 && item.height > 0) item.width to item.height else null
    val initialDur = if (item.durationMs > 0L) item.durationMs else 0L
    // Single MediaMetadataRetriever pass when a video lacks both resolution and duration.
    val resolved by produceState(
        initialValue = initialRes to initialDur,
        item.id,
        item.absolutePath,
        item.dateModifiedMs,
        item.sizeBytes,
        item.width,
        item.height,
        item.durationMs,
        item.isEncrypted,
        item.isOtherFile,
    ) {
        if (item.isEncrypted || item.isOtherFile) {
            value = initialRes to initialDur
            return@produceState
        }
        val needRes = item.width <= 0 || item.height <= 0
        val needDur = item.isVideo && item.durationMs <= 0L
        if (!needRes && !needDur) {
            value = initialRes to initialDur
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            if (item.isVideo) {
                resolveVideoDimensionsAndDuration(context, item, initialRes, initialDur)
            } else {
                resolveMediaDimensions(context, item) to initialDur
            }
        }
    }
    SingleFileInfoContent(
        item = item,
        resolution = resolved.first,
        durationMs = resolved.second,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleFileInfoContent(
    item: GalleryMedia,
    resolution: Pair<Int, Int>?,
    durationMs: Long,
) {
    val context = LocalContext.current
    val durationFormat = LocalVideoDurationFormat.current
    val sizeFormatted = formatBytes(item.sizeBytes)
    val resText = resolutionText(resolution)
    val compactRes = resolution?.takeIf { it.first > 0 && it.second > 0 }?.let { "${it.first} × ${it.second}" }
    val durationFormatted = if (item.isVideo && durationMs > 0L) formatDuration(durationMs, durationFormat) else null

    // A tap copies the name (with its extension) to the clipboard.
    InfoSheetHeader(
        title = item.displayName,
        copyableTitle = true,
        onCopyTitle = { copyFileName(context, item.displayName) },
    )

    // Quick visual summary pills for key specs.
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (compactRes != null) {
            QuickSpecPill(
                icon = Icons.Rounded.PhotoSizeSelectLarge,
                text = compactRes,
                onClick = { copyInfo(context, resText ?: compactRes) },
            )
        }
        if (item.sizeBytes > 0L) {
            QuickSpecPill(
                icon = Icons.Rounded.Storage,
                text = sizeFormatted,
                onClick = { copyInfo(context, sizeFormatted) },
            )
        }
        if (durationFormatted != null) {
            QuickSpecPill(
                icon = Icons.Rounded.Schedule,
                text = durationFormatted,
                onClick = { copyInfo(context, durationFormatted) },
            )
        }
    }

    val overviewRows = buildList {
        add(InfoRowItem(stringResource(R.string.info_modified), formatModifiedWithTaken(item), Icons.Rounded.CalendarToday, tabular = true))
        add(InfoRowItem(stringResource(R.string.size), sizeFormatted, Icons.Rounded.Storage, tabular = true))
        resText?.let { add(InfoRowItem(stringResource(R.string.info_resolution), it, Icons.Rounded.PhotoSizeSelectLarge, tabular = true)) }
        durationFormatted?.let { add(InfoRowItem(stringResource(R.string.duration), it, Icons.Rounded.Schedule, tabular = true)) }
    }
    InfoSectionCard(title = stringResource(R.string.info_section_overview)) {
        InfoRowList(overviewRows)
    }

    val originalPath = originalPathOf(item)
    val fileDetailRows = buildList {
        add(InfoRowItem(stringResource(R.string.info_path), pathText(item), Icons.Rounded.FolderOpen))
        originalPath?.let { add(InfoRowItem(stringResource(R.string.info_original_path), it, Icons.Rounded.RestoreFromTrash)) }
        add(InfoRowItem(stringResource(R.string.info_folder), item.bucketName.ifBlank { NONE }, Icons.Rounded.Folder))
        add(InfoRowItem(stringResource(R.string.info_type), item.mimeType.ifBlank { NONE }, Icons.Rounded.Description))
        if (item.dateAddedMs > 0L) {
            add(InfoRowItem(stringResource(R.string.info_added), formatDate(item.dateAddedMs), Icons.Rounded.EventAvailable, tabular = true))
        }
    }
    InfoSectionCard(title = stringResource(R.string.info_section_file_details)) {
        InfoRowList(fileDetailRows)
    }
}

private data class InfoRowItem(
    val label: String,
    val value: String?,
    val icon: ImageVector? = null,
    val tabular: Boolean = false,
)

@Composable
private fun InfoRowList(items: List<InfoRowItem>) {
    items.forEachIndexed { index, row ->
        InfoRow(
            label = row.label,
            value = row.value,
            icon = row.icon,
            tabular = row.tabular,
        )
        if (index < items.lastIndex) {
            ExpressiveDialogDivider()
        }
    }
}

/** Width × height and (for video) duration in one background pass when missing from the list. */
@Composable
private fun rememberMediaSpecs(item: GalleryMedia): Pair<Pair<Int, Int>?, Long> {
    val context = LocalContext.current
    val initialRes = if (item.width > 0 && item.height > 0) item.width to item.height else null
    val initialDur = if (item.durationMs > 0L) item.durationMs else 0L
    val specs by produceState(
        initialValue = initialRes to initialDur,
        item.id,
        item.absolutePath,
        item.dateModifiedMs,
        item.sizeBytes,
        item.width,
        item.height,
        item.durationMs,
        item.isEncrypted,
        item.isOtherFile,
    ) {
        if (item.isEncrypted || item.isOtherFile) {
            value = initialRes to initialDur
            return@produceState
        }
        val needRes = item.width <= 0 || item.height <= 0
        val needDur = item.isVideo && item.durationMs <= 0L
        if (!needRes && !needDur) {
            value = initialRes to initialDur
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            if (item.isVideo) {
                resolveVideoDimensionsAndDuration(context, item, initialRes, initialDur)
            } else {
                resolveMediaDimensions(context, item) to initialDur
            }
        }
    }
    return specs
}

private enum class MoreInfoSection {
    CAMERA,
    VIDEO_AUDIO,
    EXTRA,
}

private data class MoreInfoRow(
    val section: MoreInfoSection,
    val item: InfoRowItem,
)

/**
 * What a pulled-up info sheet adds for one file: the camera and its settings, the place and the
 * app that saved it for a photo; codecs, bit rate, frame rate, sound and HDR for a video. Read
 * in the background; a private (encrypted) file shows only what needs no reading of its content.
 */
@Composable
internal fun MoreFileInfo(item: GalleryMedia, minHeight: Dp = 220.dp) {
    val context = LocalContext.current
    val rows by produceState<List<MoreInfoRow>?>(
        initialValue = null,
        item.id,
        item.absolutePath,
        item.dateModifiedMs,
        item.sizeBytes,
        item.isEncrypted,
        item.isOtherFile,
    ) {
        value = withContext(Dispatchers.IO) { runCatching { readMoreInfo(context, item) }.getOrDefault(emptyList()) }
    }
    MoreFileInfoContent(rows = rows, minHeight = minHeight)
}

@Composable
private fun MoreFileInfoContent(rows: List<MoreInfoRow>?, minHeight: Dp) {
    // Some room from the start: the sheet can then open half way and be pulled up to here.
    Column(Modifier.fillMaxWidth().heightIn(min = minHeight)) {
        val list = rows
        when {
            list == null -> {
                InfoSectionCard(title = stringResource(R.string.info_more)) {
                    InfoLoadingRow(labelWidth = 84.dp, valueWidth = 140.dp)
                    ExpressiveDialogDivider()
                    InfoLoadingRow(labelWidth = 96.dp, valueWidth = 116.dp)
                    ExpressiveDialogDivider()
                    InfoLoadingRow(labelWidth = 72.dp, valueWidth = 128.dp)
                }
            }
            list.isEmpty() -> {
                InfoSectionCard(title = stringResource(R.string.info_more)) {
                    Text(
                        text = stringResource(R.string.info_more_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            else -> {
                val cameraRows = list.filter { it.section == MoreInfoSection.CAMERA }.map { it.item }
                val videoAudioRows = list.filter { it.section == MoreInfoSection.VIDEO_AUDIO }.map { it.item }
                val extraRows = list.filter { it.section == MoreInfoSection.EXTRA }.map { it.item }
                if (cameraRows.isNotEmpty()) {
                    InfoSectionCard(title = stringResource(R.string.info_section_camera)) {
                        InfoRowList(cameraRows)
                    }
                }
                if (videoAudioRows.isNotEmpty()) {
                    InfoSectionCard(title = stringResource(R.string.info_section_video_audio)) {
                        InfoRowList(videoAudioRows)
                    }
                }
                if (extraRows.isNotEmpty()) {
                    InfoSectionCard(title = stringResource(R.string.info_more)) {
                        InfoRowList(extraRows)
                    }
                }
            }
        }
    }
}

private fun readSingleFileDetails(
    context: Context,
    item: GalleryMedia,
    knownRes: Pair<Int, Int>?,
    knownDur: Long,
): SingleFileProbeResult {
    val out = ArrayList<MoreInfoRow>()
    fun add(
        section: MoreInfoSection,
        labelRes: Int,
        value: String?,
        icon: ImageVector,
        tabular: Boolean = false,
    ) {
        if (!value.isNullOrBlank()) {
            out += MoreInfoRow(section, InfoRowItem(context.getString(labelRes), value, icon, tabular))
        }
    }
    if (item.sizeBytes > 0L) {
        add(
            MoreInfoSection.EXTRA,
            R.string.info_exact_size,
            String.format(Locale.getDefault(), "%,d B", item.sizeBytes),
            Icons.Rounded.DataUsage,
            tabular = true,
        )
    }
    var resolution = knownRes
    var durationMs = knownDur
    val readable = !item.isEncrypted && !item.isOtherFile
    if (readable && item.isVideo) {
        val (res, dur) = readVideoInfo(context, item, knownRes, knownDur, ::add)
        resolution = res
        durationMs = dur
    } else if (readable) {
        val exif = openExif(context, item)
        if (resolution == null) {
            resolution = resolvePhotoDimensions(context, item, exif)
        }
        if (exif != null) {
            readPhotoInfoFromExif(context, exif, ::add)
        }
    }
    add(MoreInfoSection.EXTRA, R.string.info_saved_by, ownerAppOf(context, item), Icons.Rounded.Apps)
    return SingleFileProbeResult(resolution, durationMs, out)
}

private fun readMoreInfo(context: Context, item: GalleryMedia): List<MoreInfoRow> {
    val out = ArrayList<MoreInfoRow>()
    fun add(
        section: MoreInfoSection,
        labelRes: Int,
        value: String?,
        icon: ImageVector,
        tabular: Boolean = false,
    ) {
        if (!value.isNullOrBlank()) {
            out += MoreInfoRow(section, InfoRowItem(context.getString(labelRes), value, icon, tabular))
        }
    }
    if (item.sizeBytes > 0L) {
        add(
            MoreInfoSection.EXTRA,
            R.string.info_exact_size,
            String.format(Locale.getDefault(), "%,d B", item.sizeBytes),
            Icons.Rounded.DataUsage,
            tabular = true,
        )
    }
    val readable = !item.isEncrypted && !item.isOtherFile
    if (readable && item.isVideo) {
        readVideoInfo(context, item, knownRes = if (item.width > 0 && item.height > 0) item.width to item.height else null, knownDur = item.durationMs, add = ::add)
    } else if (readable) {
        openExif(context, item)?.let { readPhotoInfoFromExif(context, it, ::add) }
    }
    add(MoreInfoSection.EXTRA, R.string.info_saved_by, ownerAppOf(context, item), Icons.Rounded.Apps)
    return out
}

private fun openExif(context: Context, item: GalleryMedia): ExifInterface? = runCatching {
    val path = item.absolutePath
    if (path != null && File(path).exists()) {
        ExifInterface(path)
    } else {
        context.contentResolver.openInputStream(item.uri)?.use { ExifInterface(it) }
    }
}.getOrNull()

private fun readPhotoInfoFromExif(
    context: Context,
    exif: ExifInterface,
    add: (MoreInfoSection, Int, String?, ImageVector, Boolean) -> Unit,
) {
    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
    add(
        MoreInfoSection.CAMERA,
        R.string.info_camera,
        when {
            model.isEmpty() -> make
            make.isEmpty() || model.startsWith(make, ignoreCase = true) -> model
            else -> "$make $model"
        },
        Icons.Rounded.CameraAlt,
        false,
    )
    add(MoreInfoSection.CAMERA, R.string.info_lens, exif.getAttribute("LensModel")?.trim(), Icons.Rounded.CenterFocusStrong, false)
    exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0).takeIf { it > 0.0 }?.let {
        add(
            MoreInfoSection.CAMERA,
            R.string.info_aperture,
            "f/" + String.format(Locale.US, "%.1f", it).removeSuffix(".0"),
            Icons.Rounded.Camera,
            true,
        )
    }
    exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0).takeIf { it > 0.0 }?.let { sec ->
        add(
            MoreInfoSection.CAMERA,
            R.string.info_exposure,
            if (sec < 1.0) "1/${Math.round(1.0 / sec)} s" else String.format(Locale.getDefault(), "%.1f s", sec),
            Icons.Rounded.ShutterSpeed,
            true,
        )
    }
    (exif.getAttribute("PhotographicSensitivity")
        ?: @Suppress("DEPRECATION") exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS))
        ?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
        ?.let { add(MoreInfoSection.CAMERA, R.string.info_iso, "ISO $it", Icons.Rounded.Iso, true) }
    exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0).takeIf { it > 0.0 }?.let { mm ->
        val shown = String.format(Locale.getDefault(), "%.1f mm", mm)
        val equiv = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, 0)
        add(
            MoreInfoSection.CAMERA,
            R.string.info_focal,
            if (equiv > 0) context.getString(R.string.info_focal_35, shown, equiv) else shown,
            Icons.Rounded.Straighten,
            true,
        )
    }
    if (exif.getAttribute(ExifInterface.TAG_FLASH) != null) {
        val fired = exif.getAttributeInt(ExifInterface.TAG_FLASH, 0) and 1 == 1
        add(
            MoreInfoSection.CAMERA,
            R.string.info_flash,
            context.getString(if (fired) R.string.info_flash_fired else R.string.info_flash_off),
            Icons.Rounded.FlashOn,
            false,
        )
    }
    val latLong = FloatArray(2)
    @Suppress("DEPRECATION")
    if (exif.getLatLong(latLong)) {
        add(
            MoreInfoSection.EXTRA,
            R.string.info_location,
            formatCoordinates(latLong[0].toDouble(), latLong[1].toDouble()),
            Icons.Rounded.LocationOn,
            true,
        )
        exif.getAltitude(Double.NaN).takeIf { !it.isNaN() }?.let {
            add(
                MoreInfoSection.EXTRA,
                R.string.info_altitude,
                String.format(Locale.getDefault(), "%.0f m", it),
                Icons.Rounded.Landscape,
                true,
            )
        }
    }
    when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> add(MoreInfoSection.EXTRA, R.string.info_orientation, "90°", Icons.Rounded.ScreenRotation, true)
        ExifInterface.ORIENTATION_ROTATE_180 -> add(MoreInfoSection.EXTRA, R.string.info_orientation, "180°", Icons.Rounded.ScreenRotation, true)
        ExifInterface.ORIENTATION_ROTATE_270 -> add(MoreInfoSection.EXTRA, R.string.info_orientation, "270°", Icons.Rounded.ScreenRotation, true)
    }
    add(MoreInfoSection.EXTRA, R.string.info_software, exif.getAttribute(ExifInterface.TAG_SOFTWARE)?.trim(), Icons.Rounded.Exposure, false)
}

private fun readVideoInfo(
    context: Context,
    item: GalleryMedia,
    knownRes: Pair<Int, Int>?,
    knownDur: Long,
    add: (MoreInfoSection, Int, String?, ImageVector, Boolean) -> Unit,
): Pair<Pair<Int, Int>?, Long> {
    var resolution = knownRes
    var durationMs = knownDur
    var videoMime: String? = null
    var frameRate = 0f
    var audio: String? = null
    var hasAudio = false
    var extractorOk = false
    val extractor = android.media.MediaExtractor()
    try {
        val path = item.absolutePath
        if (path != null && File(path).exists()) extractor.setDataSource(path) else extractor.setDataSource(context, item.uri, null)
        extractorOk = true
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/") && videoMime == null) {
                videoMime = mime
                if (format.containsKey(android.media.MediaFormat.KEY_FRAME_RATE)) {
                    frameRate = runCatching { format.getInteger(android.media.MediaFormat.KEY_FRAME_RATE).toFloat() }
                        .getOrElse { runCatching { format.getFloat(android.media.MediaFormat.KEY_FRAME_RATE) }.getOrDefault(0f) }
                }
            } else if (mime.startsWith("audio/") && !hasAudio) {
                hasAudio = true
                val parts = ArrayList<String>()
                parts += codecName(mime)
                if (format.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) {
                    val hz = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
                    parts += String.format(Locale.getDefault(), "%.1f kHz", hz / 1000.0).replace(",0 ", " ").replace(".0 ", " ")
                }
                if (format.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) {
                    parts += when (val ch = format.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)) {
                        1 -> "mono"
                        2 -> "stereo"
                        else -> "$ch ch"
                    }
                }
                audio = parts.joinToString(", ")
            }
        }
    } catch (_: Throwable) {
    } finally {
        runCatching { extractor.release() }
    }
    add(MoreInfoSection.VIDEO_AUDIO, R.string.info_video_codec, videoMime?.let(::codecName), Icons.Rounded.VideoSettings, false)

    val retriever = MediaMetadataRetriever()
    try {
        dev.ander.alexet.data.Mp4MetaRepair.setDataSource(retriever, context, item.absolutePath, item.uri)
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        if (resolution == null) {
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            if (w > 0 && h > 0) {
                resolution = if (rotation == 90 || rotation == 270) h to w else w to h
            }
        }
        val retrieverDurMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        if (durationMs <= 0L && retrieverDurMs > 0L) {
            durationMs = retrieverDurMs
        }
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.takeIf { it > 0 }?.let { bps ->
            add(
                MoreInfoSection.VIDEO_AUDIO,
                R.string.info_bitrate,
                if (bps >= 1_000_000) String.format(Locale.getDefault(), "%.1f Mb/s", bps / 1_000_000.0)
                else "${bps / 1000} kb/s",
                Icons.Rounded.Speed,
                true,
            )
        }
        if (frameRate <= 0f && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val frames = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toLongOrNull() ?: 0L
            if (frames > 0 && retrieverDurMs > 0) frameRate = frames * 1000f / retrieverDurMs
        }
        if (frameRate > 0f) {
            add(
                MoreInfoSection.VIDEO_AUDIO,
                R.string.info_frame_rate,
                String.format(Locale.getDefault(), "%.2f", frameRate).trimEnd('0').trimEnd(',', '.') + " fps",
                Icons.Rounded.HighQuality,
                true,
            )
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            when (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()) {
                android.media.MediaFormat.COLOR_TRANSFER_ST2084 ->
                    add(MoreInfoSection.VIDEO_AUDIO, R.string.info_hdr, "HDR10 (PQ)", Icons.Rounded.HdrOn, false)
                android.media.MediaFormat.COLOR_TRANSFER_HLG ->
                    add(MoreInfoSection.VIDEO_AUDIO, R.string.info_hdr, "HLG", Icons.Rounded.HdrOn, false)
            }
        }
        val retrieverHasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
        val audioValue = when {
            hasAudio -> audio
            extractorOk -> context.getString(R.string.info_audio_none)
            retrieverHasAudio -> {
                // MediaExtractor failed (e.g. Mp4MetaRepair-recovered video), but retriever reports audio.
                val parts = ArrayList<String>()
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.takeIf { it > 0 }?.let { hz ->
                        parts += String.format(Locale.getDefault(), "%.1f kHz", hz / 1000.0).replace(",0 ", " ").replace(".0 ", " ")
                    }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()?.takeIf { it > 0 }?.let { bits ->
                        parts += "$bits bit"
                    }
                }
                parts.joinToString(", ").ifEmpty { null }
            }
            else -> context.getString(R.string.info_audio_none)
        }
        add(
            MoreInfoSection.VIDEO_AUDIO,
            R.string.info_audio,
            audioValue,
            Icons.Rounded.Audiotrack,
            false,
        )
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_LOCATION)?.let(::parseIso6709)?.let { (lat, lon) ->
            add(MoreInfoSection.EXTRA, R.string.info_location, formatCoordinates(lat, lon), Icons.Rounded.LocationOn, true)
        }
        if (rotation != 0) {
            add(MoreInfoSection.EXTRA, R.string.info_orientation, "$rotation°", Icons.Rounded.ScreenRotation, true)
        }
    } catch (_: Throwable) {
    } finally {
        runCatching { retriever.release() }
    }
    return resolution to durationMs
}

/** "H.265 (HEVC)" for "video/hevc"; the type itself when unknown. */
private fun codecName(mime: String): String = when (mime.lowercase(Locale.US)) {
    "video/avc" -> "H.264 (AVC)"
    "video/hevc" -> "H.265 (HEVC)"
    "video/av01" -> "AV1"
    "video/x-vnd.on2.vp8" -> "VP8"
    "video/x-vnd.on2.vp9" -> "VP9"
    "video/mp4v-es" -> "MPEG-4"
    "video/3gpp" -> "H.263"
    "video/dolby-vision" -> "Dolby Vision"
    "audio/mp4a-latm" -> "AAC"
    "audio/opus" -> "Opus"
    "audio/vorbis" -> "Vorbis"
    "audio/mpeg" -> "MP3"
    "audio/flac" -> "FLAC"
    "audio/ac3" -> "AC-3"
    "audio/eac3" -> "E-AC-3"
    "audio/3gpp" -> "AMR-NB"
    "audio/amr-wb" -> "AMR-WB"
    "audio/raw" -> "PCM"
    else -> mime.substringAfter('/')
}

/** "+52.2297+021.0122/" or "+52.2297+021.0122+100.5/" (a video's place) to latitude, longitude. */
private fun parseIso6709(text: String): Pair<Double, Double>? {
    val m = Regex("""([+-]\d+(?:\.\d+)?)([+-]\d+(?:\.\d+)?)""").find(text) ?: return null
    val lat = m.groupValues[1].toDoubleOrNull() ?: return null
    val lon = m.groupValues[2].toDoubleOrNull() ?: return null
    return if (lat == 0.0 && lon == 0.0) null else lat to lon
}

private fun formatCoordinates(lat: Double, lon: Double): String =
    String.format(Locale.US, "%.6f, %.6f", lat, lon)

/** The app that saved the file (Android 11+), by its name when it can be read. */
private fun ownerAppOf(context: Context, item: GalleryMedia): String? {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) return null
    if (item.uri.scheme != "content" || item.uri.authority != android.provider.MediaStore.AUTHORITY) return null
    val pkg = runCatching {
        context.contentResolver.query(item.uri, arrayOf(android.provider.MediaStore.MediaColumns.OWNER_PACKAGE_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
    val label = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrNull()
    return if (label.isNullOrBlank() || label == pkg) pkg else "$label ($pkg)"
}

/** Where each trashed file was before it was deleted, by its id; empty when not provided. */
val LocalTrashOriginalPaths = compositionLocalOf<Map<Long, String>> { emptyMap() }

/** The path a file in the trash was deleted from; null for any other file. */
@Composable
private fun originalPathOf(item: GalleryMedia): String? =
    if (item.bucketId == AlbumIds.TRASH) LocalTrashOriginalPaths.current[item.id]?.takeIf { it.isNotBlank() } else null

/** A file from another app whose place is unknown: the address it came by, not a bare name. */
private fun pathText(item: GalleryMedia): String =
    item.storagePath.takeIf { '/' in it || item.uri.scheme != "content" } ?: item.uri.toString()

/** "4000 × 3000 (12.0 MP)"; null when the size is unknown. */
private fun resolutionText(resolution: Pair<Int, Int>?): String? {
    val (w, h) = resolution?.takeIf { it.first > 0 && it.second > 0 } ?: return null
    val mp = (w.toLong() * h.toLong()) / 1_000_000.0
    return if (mp >= 0.1) "$w × $h (${String.format(Locale.US, "%.1f", mp)} MP)" else "$w × $h"
}

/**
 * Two files under a "T": a line across, and from its middle a line down with file A on the left
 * and B on the right. Their names on top, then each detail: its label over the line, A's value
 * left of it and B's right of it ("—" where a file has none, such as a photo's length).
 */
@Composable
private fun FileComparison(a: GalleryMedia, b: GalleryMedia) {
    val context = LocalContext.current
    val durationFormat = LocalVideoDurationFormat.current
    val (resolutionA, durationA) = rememberMediaSpecs(a)
    val (resolutionB, durationB) = rememberMediaSpecs(b)
    fun duration(item: GalleryMedia, ms: Long) = if (item.isVideo && ms > 0L) formatDuration(ms, durationFormat) else NONE
    fun added(item: GalleryMedia) = if (item.dateAddedMs > 0L) formatDate(item.dateAddedMs) else NONE
    val originalA = originalPathOf(a)
    val originalB = originalPathOf(b)
    val originalLabel = stringResource(R.string.info_original_path)
    val rows = listOfNotNull(
        Triple(stringResource(R.string.info_path), pathText(a), pathText(b)),
        // Either file in the trash: where it was deleted from.
        if (originalA != null || originalB != null) Triple(originalLabel, originalA ?: NONE, originalB ?: NONE) else null,
        Triple(stringResource(R.string.size), formatBytes(a.sizeBytes), formatBytes(b.sizeBytes)),
        Triple(
            stringResource(R.string.info_resolution),
            resolutionText(resolutionA) ?: NONE,
            resolutionText(resolutionB) ?: NONE,
        ),
        Triple(stringResource(R.string.info_modified), formatModifiedWithTaken(a), formatModifiedWithTaken(b)),
        Triple(stringResource(R.string.duration), duration(a, durationA), duration(b, durationB)),
        Triple(stringResource(R.string.info_type), a.mimeType.ifBlank { NONE }, b.mimeType.ifBlank { NONE }),
        Triple(stringResource(R.string.info_folder), a.bucketName.ifBlank { NONE }, b.bucketName.ifBlank { NONE }),
        Triple(stringResource(R.string.info_added), added(a), added(b)),
    )
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val cardColor = resolveInfoCardColor()
    Spacer(Modifier.height(14.dp))
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            HorizontalDivider(color = line)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val x = size.width / 2f
                        drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
                    }
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ComparisonPair(a.displayName, b.displayName, isName = true) { copyFileName(context, it) }
                rows.forEach { (label, valueA, valueB) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .background(cardColor)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    ComparisonPair(valueA, valueB) { copyInfo(context, it) }
                }
            }
        }
    }
}

private const val NONE = "—"

/** A's value right-aligned against the line, B's left-aligned; a tap copies one. */
@Composable
private fun ComparisonPair(left: String, right: String, isName: Boolean = false, onCopy: (String) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    val style = if (isName) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium.tabular()
    val color = if (isName) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        listOf(left, right).forEachIndexed { i, value ->
            val copyable = value != NONE
            Text(
                text = value,
                style = style,
                fontWeight = if (isName) FontWeight.SemiBold else null,
                color = color,
                textAlign = if (i == 0) TextAlign.End else TextAlign.Start,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (i == 0) 0.dp else 10.dp, end = if (i == 0) 10.dp else 0.dp)
                    .clip(shape)
                    .clickable(enabled = copyable) { onCopy(value) }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

private fun resolveMediaDimensions(context: Context, item: GalleryMedia): Pair<Int, Int>? {
    if (item.isEncrypted || item.isOtherFile) return null
    return if (item.isVideo) {
        val retriever = MediaMetadataRetriever()
        try {
            dev.ander.alexet.data.Mp4MetaRepair.setDataSource(retriever, context, item.absolutePath, item.uri)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w > 0 && h > 0) {
                if (rotation == 90 || rotation == 270) h to w else w to h
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    } else {
        resolvePhotoDimensions(context, item, openExif(context, item))
    }
}

private fun resolvePhotoDimensions(context: Context, item: GalleryMedia, exif: ExifInterface?): Pair<Int, Int>? {
    if (item.isEncrypted || item.isOtherFile) return null
    return try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (item.absolutePath != null && File(item.absolutePath).exists()) {
            BitmapFactory.decodeFile(item.absolutePath, options)
        } else {
            context.contentResolver.openInputStream(item.uri)?.use { inp ->
                BitmapFactory.decodeStream(inp, null, options)
            }
        }
        var w = options.outWidth
        var h = options.outHeight
        if (w > 0 && h > 0) {
            val orientation = exif?.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            ) ?: ExifInterface.ORIENTATION_NORMAL
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90 || orientation == ExifInterface.ORIENTATION_ROTATE_270) {
                val temp = w
                w = h
                h = temp
            }
            w to h
        } else null
    } catch (_: Throwable) {
        null
    }
}

private fun resolveVideoDimensionsAndDuration(
    context: Context,
    item: GalleryMedia,
    knownRes: Pair<Int, Int>?,
    knownDur: Long,
): Pair<Pair<Int, Int>?, Long> {
    if (item.isEncrypted || item.isOtherFile) return knownRes to knownDur
    val retriever = MediaMetadataRetriever()
    return try {
        dev.ander.alexet.data.Mp4MetaRepair.setDataSource(retriever, context, item.absolutePath, item.uri)
        val res = knownRes ?: run {
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (w > 0 && h > 0) {
                if (rotation == 90 || rotation == 270) h to w else w to h
            } else null
        }
        val dur = if (knownDur > 0L) knownDur else {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }
        res to dur
    } catch (_: Throwable) {
        knownRes to knownDur
    } finally {
        runCatching { retriever.release() }
    }
}

/** One folder: its whole path, files, size, the oldest file's date and when it was last opened here. */
@Composable
private fun SingleAlbumInfo(album: Album, details: FolderDetails?, sizeBytes: Long?) {
    val context = LocalContext.current
    // A tap copies the name to the clipboard, like a file's.
    InfoSheetHeader(
        title = album.name,
        copyableTitle = true,
        onCopyTitle = { copyFileName(context, album.name) },
    )
    InfoSectionCard(title = stringResource(R.string.info_section_overview)) {
        InfoRowList(
            listOf(
                InfoRowItem(
                    stringResource(R.string.info_file_count),
                    details?.fileCount?.toString() ?: album.itemCount.toString(),
                    Icons.AutoMirrored.Rounded.InsertDriveFile,
                    tabular = true,
                ),
                InfoRowItem(
                    stringResource(R.string.size),
                    (details?.sizeBytes ?: sizeBytes)?.let { formatBytes(it) },
                    Icons.Rounded.Storage,
                    tabular = true,
                ),
                InfoRowItem(
                    stringResource(R.string.info_last_used),
                    details?.let { formatDate(it.lastUsedMs) },
                    Icons.Rounded.Schedule,
                    tabular = true,
                ),
                InfoRowItem(
                    stringResource(R.string.info_created),
                    details?.let { formatDate(it.createdMs) },
                    Icons.Rounded.CalendarToday,
                    tabular = true,
                ),
            ),
        )
    }
    InfoSectionCard(title = stringResource(R.string.info_section_file_details)) {
        InfoRow(
            label = stringResource(R.string.info_path),
            value = details?.let { it.path ?: NONE },
            icon = Icons.Rounded.FolderOpen,
        )
    }
}

internal fun buildSelectionSummaryTitle(
    albumNames: List<String>,
    mediaNames: List<String>,
    formatSelectedCount: (Int) -> String,
): String = buildString {
    if (albumNames.isNotEmpty()) append(albumNames.joinToString())
    if (albumNames.isNotEmpty() && mediaNames.isNotEmpty()) append(" · ")
    if (mediaNames.size == 1) append(mediaNames.first())
    else if (mediaNames.size > 1) append(formatSelectedCount(mediaNames.size))
}

@Composable
private fun SelectionSummary(media: List<GalleryMedia>, albums: List<Album>, foldersSizeBytes: Long?) {
    val selectedMediaLabel = if (media.size > 1) stringResource(R.string.selected_count, media.size) else ""
    val title = buildSelectionSummaryTitle(
        albumNames = albums.map { it.name },
        mediaNames = media.map { it.displayName },
        formatSelectedCount = { selectedMediaLabel },
    )
    InfoSheetHeader(
        title = title.ifBlank { stringResource(R.string.selected_count, media.size + albums.size) },
        copyableTitle = false,
    )
    val rows = buildList {
        if (media.size > 1) {
            add(InfoRowItem(stringResource(R.string.info_files), media.size.toString(), Icons.AutoMirrored.Rounded.InsertDriveFile, tabular = true))
        }
        if (media.size > 1 || albums.isNotEmpty()) {
            // Selected files plus everything inside the selected folders.
            val folderIds = albums.mapTo(HashSet()) { it.id }
            val total = foldersSizeBytes?.let { folders ->
                folders + media.filter { it.bucketId !in folderIds }.sumOf { it.sizeBytes } // no double count
            }
            add(InfoRowItem(stringResource(R.string.size), total?.let { formatBytes(it) }, Icons.Rounded.Storage, tabular = true))
        }
        val videosDurationMs = media
            .filter { it.isVideo }
            .sumOf { it.durationMs.coerceAtLeast(0L) }
        if (videosDurationMs > 0L) {
            val durationFormat = LocalVideoDurationFormat.current
            add(
                InfoRowItem(
                    stringResource(R.string.info_videos_duration),
                    formatDuration(videosDurationMs, durationFormat),
                    Icons.Rounded.Movie,
                    tabular = true,
                ),
            )
        }
        if (albums.isNotEmpty()) {
            add(InfoRowItem(stringResource(R.string.info_folders), albums.size.toString(), Icons.Rounded.Folder, tabular = true))
            add(InfoRowItem(stringResource(R.string.item_count_label), albums.sumOf { it.itemCount }.toString(), Icons.Rounded.AspectRatio, tabular = true))
        }
    }
    if (rows.isNotEmpty()) {
        InfoSectionCard(title = stringResource(R.string.info_section_overview)) {
            InfoRowList(rows)
        }
    }
}

/** Subtle rounded tonal placeholder bar for values still loading (respects [LocalLightMode]). */
@Composable
private fun InfoLoadingPill(
    width: Dp,
    height: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val alpha = if (LocalLightMode.current) {
        0.55f
    } else {
        val transition = rememberInfiniteTransition(label = "infoPlaceholder")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.72f,
            animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
            label = "infoPlaceholderAlpha",
        ).value
    }
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha)),
    )
}

@Composable
private fun InfoLoadingRow(labelWidth: Dp, valueWidth: Dp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)),
        )
        Box(modifier = Modifier.weight(0.40f)) {
            InfoLoadingPill(width = labelWidth, height = 12.dp)
        }
        Box(modifier = Modifier.weight(0.60f)) {
            InfoLoadingPill(width = valueWidth, height = 14.dp)
        }
    }
}

/**
 * One line of info. A tap on the value copies the value ("177,6 KB"); a tap on the label copies
 * the whole line ("Rozmiar: 177,6 KB"). Nothing is copied while it is still being worked out.
 */
@Composable
private fun InfoRow(
    label: String,
    value: String?,
    icon: ImageVector? = null,
    tabular: Boolean = false,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(start = 2.dp)
                    .size(18.dp),
            )
        }
        val readyValue = value?.takeIf { it != "…" }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(0.40f)
                .clip(shape)
                .clickable(enabled = readyValue != null) {
                    readyValue?.let { copyInfo(context, infoLine(label, it)) }
                }
                .padding(horizontal = 6.dp, vertical = 6.dp),
        )
        if (readyValue == null) {
            Box(
                modifier = Modifier
                    .weight(0.60f)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                InfoLoadingPill(width = 112.dp, height = 14.dp)
            }
        } else {
            Text(
                text = readyValue,
                style = if (tabular) MaterialTheme.typography.bodyMedium.tabular() else MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(0.60f)
                    .clip(shape)
                    .clickable { copyInfo(context, readyValue) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

/** "Rozmiar: 177,6 KB" (a label written with its own colon keeps one). */
internal fun infoLine(label: String, value: String): String = "${label.trimEnd(':', ' ')}: $value"

private data class DateFormatEntry(
    val locale: Locale,
    val timeZoneId: String,
    val format: DateFormat,
)

private val cachedDateFormat = ThreadLocal<DateFormatEntry>()

internal fun formatDate(ms: Long): String {
    if (ms <= 0L) return NONE
    val loc = Locale.getDefault()
    val tz = TimeZone.getDefault()
    val tzId = tz.id
    var entry = cachedDateFormat.get()
    if (entry == null || entry.locale != loc || entry.timeZoneId != tzId) {
        val fmt = DateFormat.getDateTimeInstance(DateFormat.DEFAULT, DateFormat.DEFAULT, loc).apply {
            timeZone = tz
        }
        entry = DateFormatEntry(loc, tzId, fmt)
        cachedDateFormat.set(entry)
    }
    return entry.format.format(Date(ms))
}

private fun formatModifiedWithTaken(item: GalleryMedia): String {
    val modified = formatDate(item.dateModifiedMs)
    return if (item.dateTakenMs > 0L) {
        "$modified (${formatDate(item.dateTakenMs)})"
    } else {
        modified
    }
}

private fun copyInfo(context: Context, text: String) {
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(text, text))
    // Android 13+ shows its own "Copied" confirmation.
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        android.widget.Toast.makeText(context, R.string.info_copied, android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun copyFileName(context: Context, name: String) {
    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(android.content.ClipData.newPlainText(name, name))
    // Android 13+ shows its own "Copied" confirmation.
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
        android.widget.Toast.makeText(context, R.string.file_name_copied, android.widget.Toast.LENGTH_SHORT).show()
    }
}
