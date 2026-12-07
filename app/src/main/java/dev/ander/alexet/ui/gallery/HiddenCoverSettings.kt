package dev.ander.alexet.ui.gallery

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.ander.alexet.R
import dev.ander.alexet.data.Album
import dev.ander.alexet.data.HiddenCoverColorLimit
import dev.ander.alexet.data.HiddenCoverConfig
import dev.ander.alexet.data.HiddenCoverRandom
import dev.ander.alexet.data.HiddenCoverStyle
import dev.ander.alexet.ui.editor.AdvancedColorPickerView
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular
import kotlin.math.roundToInt

internal fun hiddenCoverStyleName(style: HiddenCoverStyle): Int = when (style) {
    HiddenCoverStyle.OFF -> R.string.hidden_cover_off
    HiddenCoverStyle.PIXELATE -> R.string.hidden_cover_pixelate
    HiddenCoverStyle.BLUR -> R.string.hidden_cover_blur
    HiddenCoverStyle.IMAGE -> R.string.hidden_cover_image
    HiddenCoverStyle.COLOR -> R.string.hidden_cover_color
    HiddenCoverStyle.STRIPES -> R.string.hidden_cover_stripes
    HiddenCoverStyle.CHECKER -> R.string.hidden_cover_checker
}

/** Which color a picker dialog is changing. */
private enum class HiddenCoverColorSlot { PLAIN, A, B, PALETTE_NEW }

private val HiddenCoverStyleRows = HiddenCoverStyle.entries.chunked(4)
private val HiddenCoverPreviewScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))
private val HueSpectrumBrush = Brush.horizontalGradient(List(13) { i -> Color.hsv(i * 30f % 360f, 0.8f, 0.9f) })

/**
 * Settings of hidden folders' covers: the style (each tile shows it on a real cover) and its
 * options, with a large preview on top.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HiddenCoverSettingsPage(
    config: HiddenCoverConfig,
    albums: List<Album>,
    onUpdate: ((HiddenCoverConfig) -> HiddenCoverConfig) -> Unit,
    onPickImage: (android.net.Uri) -> Unit,
    onBack: () -> Unit,
) {
    // A hidden folder's own cover when there is one, else any.
    val previewAlbum = remember(albums) { albums.firstOrNull { it.isHidden && it.cover != null } ?: albums.firstOrNull { it.cover != null } }
    val previewCover = previewAlbum?.cover
    var picking by remember { mutableStateOf<HiddenCoverColorSlot?>(null) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPickImage)
    }

    // Buffer slider values locally during drag so SharedPreferences, GalleryApp, and the small
    // style tiles only update on release, while the large preview stays live.
    var pixels by remember(config.pixels) { mutableIntStateOf(config.pixels) }
    var blur by remember(config.blur) { mutableIntStateOf(config.blur) }
    var stripeCount by remember(config.stripeCount) { mutableIntStateOf(config.stripeCount) }
    var stripeWidth by remember(config.stripeWidth) { mutableIntStateOf(config.stripeWidth) }
    var checkerCells by remember(config.checkerCells) { mutableIntStateOf(config.checkerCells) }
    var angle by remember(config.angle) { mutableIntStateOf(config.angle) }
    var hueFrom by remember(config.hueFrom) { mutableIntStateOf(config.hueFrom) }
    var hueTo by remember(config.hueTo) { mutableIntStateOf(config.hueTo) }
    val liveConfig = if (
        pixels == config.pixels &&
        blur == config.blur &&
        stripeCount == config.stripeCount &&
        stripeWidth == config.stripeWidth &&
        checkerCells == config.checkerCells &&
        angle == config.angle &&
        hueFrom == config.hueFrom &&
        hueTo == config.hueTo
    ) {
        config
    } else {
        config.copy(
            pixels = pixels,
            blur = blur,
            stripeCount = stripeCount,
            stripeWidth = stripeWidth,
            checkerCells = checkerCells,
            angle = angle,
            hueFrom = hueFrom,
            hueTo = hueTo,
        )
    }

    Column(Modifier.fillMaxSize()) {
        PageBar(stringResource(R.string.hidden_cover_title), onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.hidden_cover_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            // Large preview inside a borderless tonal stage.
            Surface(
                shape = RoundedCornerShape(AlexetDesignTokens.GroupOuterCorner),
                color = settingsCardColor(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(180.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(AlexetDesignTokens.FolderCardCorner))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        if (config.style == HiddenCoverStyle.OFF) {
                            if (previewCover != null) {
                                dev.ander.alexet.ui.components.MediaThumbnail(
                                    media = previewCover,
                                    modifier = Modifier.fillMaxSize(),
                                    showPlayIcon = false,
                                    showDuration = false,
                                    shape = androidx.compose.ui.graphics.RectangleShape,
                                )
                            } else {
                                Icon(Icons.Rounded.Folder, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.Center).size(48.dp))
                            }
                        } else {
                            HiddenFolderCover(previewCover, liveConfig, Modifier.fillMaxSize())
                        }
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(HiddenCoverPreviewScrim),
                        )
                        Text(
                            previewAlbum?.name ?: stringResource(R.string.settings_category_folders),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.hidden_cover_style),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp),
                )
                Surface(
                    shape = RoundedCornerShape(AlexetDesignTokens.GroupOuterCorner),
                    color = settingsCardColor(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Rows of four of the same width (a flow row measured the square tiles too wide and
                    // left two in a row).
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HiddenCoverStyleRows.forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { style ->
                                    StyleTile(
                                        style = style,
                                        selected = config.style == style,
                                        previewConfig = config.copy(style = style),
                                        cover = previewCover,
                                        onClick = { onUpdate { it.copy(style = style) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                // Empty places keep the last row's tiles as wide as the others.
                                repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }

            if (config.style != HiddenCoverStyle.OFF) {
                Surface(
                    shape = RoundedCornerShape(AlexetDesignTokens.GroupOuterCorner),
                    color = settingsCardColor(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when (config.style) {
                            HiddenCoverStyle.OFF -> Unit
                            HiddenCoverStyle.PIXELATE -> IntSlider(
                                label = stringResource(R.string.hidden_cover_pixels),
                                value = pixels,
                                range = HiddenCoverConfig.MIN_PIXELS..HiddenCoverConfig.MAX_PIXELS,
                                shown = "${pixels}×${pixels}",
                                onChange = { pixels = it },
                                onFinished = { onUpdate { it.copy(pixels = pixels) } },
                            )
                            HiddenCoverStyle.BLUR -> IntSlider(
                                label = stringResource(R.string.hidden_cover_blur_strength),
                                value = blur,
                                range = HiddenCoverConfig.MIN_BLUR..HiddenCoverConfig.MAX_BLUR,
                                shown = blur.toString(),
                                onChange = { blur = it },
                                onFinished = { onUpdate { it.copy(blur = blur) } },
                            )
                            HiddenCoverStyle.IMAGE -> FilledTonalButton(
                                onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                                Text(
                                    stringResource(if (config.imagePath == null) R.string.hidden_cover_pick_image else R.string.hidden_cover_change_image),
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            HiddenCoverStyle.COLOR -> ColorRow(stringResource(R.string.hidden_cover_color), config.color) { picking = HiddenCoverColorSlot.PLAIN }
                            HiddenCoverStyle.STRIPES, HiddenCoverStyle.CHECKER -> {
                                val stripes = config.style == HiddenCoverStyle.STRIPES
                                if (stripes) {
                                    IntSlider(
                                        label = stringResource(R.string.hidden_cover_stripe_count),
                                        value = stripeCount,
                                        range = HiddenCoverConfig.MIN_STRIPES..HiddenCoverConfig.MAX_STRIPES,
                                        shown = stripeCount.toString(),
                                        onChange = { stripeCount = it },
                                        onFinished = { onUpdate { it.copy(stripeCount = stripeCount) } },
                                    )
                                    IntSlider(
                                        label = stringResource(R.string.hidden_cover_stripe_width),
                                        value = stripeWidth,
                                        range = HiddenCoverConfig.MIN_STRIPE_WIDTH..HiddenCoverConfig.MAX_STRIPE_WIDTH,
                                        shown = "${stripeWidth}%",
                                        onChange = { stripeWidth = it },
                                        onFinished = { onUpdate { it.copy(stripeWidth = stripeWidth) } },
                                    )
                                } else {
                                    // Further right: bigger squares, so fewer along a side.
                                    val min = HiddenCoverConfig.MIN_CELLS
                                    val max = HiddenCoverConfig.MAX_CELLS
                                    IntSlider(
                                        label = stringResource(R.string.hidden_cover_cells),
                                        value = min + max - checkerCells,
                                        range = min..max,
                                        shown = "${checkerCells}×${checkerCells}",
                                        onChange = { v -> checkerCells = min + max - v },
                                        onFinished = { onUpdate { it.copy(checkerCells = checkerCells) } },
                                    )
                                }
                                IntSlider(
                                    label = stringResource(R.string.hidden_cover_angle),
                                    value = angle,
                                    range = 0..179,
                                    shown = if (config.randomOrientation) stringResource(R.string.hidden_cover_random_value) else "${angle}°",
                                    enabled = !config.randomOrientation,
                                    onChange = { angle = it },
                                    onFinished = { onUpdate { it.copy(angle = angle) } },
                                )
                                ColorRow(
                                    stringResource(if (stripes) R.string.hidden_cover_color_stripes else R.string.hidden_cover_color_squares),
                                    config.colorA,
                                    enabled = !config.randomColors,
                                ) { picking = HiddenCoverColorSlot.A }

                                SettingsItemDivider(startIndent = 0.dp)
                                Text(stringResource(R.string.hidden_cover_random), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                SettingsSegmentedRow(
                                    options = listOf(
                                        HiddenCoverRandom.NONE to stringResource(R.string.hidden_cover_random_none),
                                        HiddenCoverRandom.ORIENTATION to stringResource(R.string.hidden_cover_random_orientation),
                                        HiddenCoverRandom.COLOR to stringResource(R.string.hidden_cover_random_color),
                                        HiddenCoverRandom.ALL to stringResource(R.string.hidden_cover_random_all),
                                    ),
                                    selected = config.random,
                                    onSelect = { r -> onUpdate { it.copy(random = r) } },
                                )
                                if (config.randomColors) {
                                    Text(stringResource(R.string.hidden_cover_limit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    SettingsSegmentedRow(
                                        options = listOf(
                                            HiddenCoverColorLimit.NONE to stringResource(R.string.hidden_cover_limit_none),
                                            HiddenCoverColorLimit.RANGE to stringResource(R.string.hidden_cover_limit_range),
                                            HiddenCoverColorLimit.PALETTE to stringResource(R.string.hidden_cover_limit_palette),
                                        ),
                                        selected = config.colorLimit,
                                        onSelect = { l -> onUpdate { it.copy(colorLimit = l) } },
                                    )
                                    when (config.colorLimit) {
                                        HiddenCoverColorLimit.NONE -> Unit
                                        HiddenCoverColorLimit.RANGE -> HueRange(
                                            from = hueFrom,
                                            to = hueTo,
                                            onChange = { from, to ->
                                                hueFrom = from
                                                hueTo = to
                                            },
                                            onFinished = {
                                                onUpdate { it.copy(hueFrom = hueFrom, hueTo = hueTo) }
                                            },
                                        )
                                        HiddenCoverColorLimit.PALETTE -> PaletteEditor(
                                            palette = config.palette,
                                            onRemove = { i -> onUpdate { it.copy(palette = it.palette.filterIndexed { j, _ -> j != i }) } },
                                            onAdd = { picking = HiddenCoverColorSlot.PALETTE_NEW },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    picking?.let { slot ->
        Dialog(onDismissRequest = { picking = null }) {
            AdvancedColorPickerView(
                initialColor = when (slot) {
                    HiddenCoverColorSlot.PLAIN -> config.color
                    HiddenCoverColorSlot.A -> config.colorA
                    HiddenCoverColorSlot.B -> config.colorB
                    HiddenCoverColorSlot.PALETTE_NEW -> config.palette.lastOrNull() ?: config.colorA
                },
                onColorSelected = { argb ->
                    onUpdate {
                        when (slot) {
                            HiddenCoverColorSlot.PLAIN -> it.copy(color = argb)
                            HiddenCoverColorSlot.A -> it.copy(colorA = argb)
                            HiddenCoverColorSlot.B -> it.copy(colorB = argb)
                            HiddenCoverColorSlot.PALETTE_NEW -> it
                        }
                    }
                    if (slot == HiddenCoverColorSlot.PALETTE_NEW) {
                        // One color added per opening of the picker.
                        onUpdate {
                            if (argb in it.palette || it.palette.size >= HiddenCoverConfig.MAX_PALETTE) it
                            else it.copy(palette = it.palette + argb)
                        }
                        picking = null
                    }
                },
                onOpenEyedropper = null,
                onClose = { picking = null },
                shape = RoundedCornerShape(28.dp),
            )
        }
    }
}

@Composable
private fun StyleTile(
    style: HiddenCoverStyle,
    selected: Boolean,
    previewConfig: HiddenCoverConfig,
    cover: dev.ander.alexet.data.GalleryMedia?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .then(
                        if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(11.dp))
                        else Modifier,
                    ),
            ) {
                if (style == HiddenCoverStyle.OFF) {
                    if (cover != null) {
                        dev.ander.alexet.ui.components.MediaThumbnail(
                            media = cover,
                            modifier = Modifier.fillMaxSize(),
                            showPlayIcon = false,
                            showDuration = false,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                        )
                    }
                } else {
                    HiddenFolderCover(cover, previewConfig, Modifier.fillMaxSize())
                }
            }
            Text(
                stringResource(hiddenCoverStyleName(style)),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IntSlider(
    label: String,
    value: Int,
    range: IntRange,
    shown: String,
    enabled: Boolean = true,
    onFinished: () -> Unit = {},
    onChange: (Int) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                modifier = Modifier.weight(1f),
            )
            Text(
                shown,
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
        }
        Slider(
            value = value.coerceIn(range).toFloat(),
            onValueChange = { v -> v.roundToInt().takeIf { it != value }?.let(onChange) },
            onValueChangeFinished = onFinished,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            enabled = enabled,
        )
    }
}

@Composable
private fun ColorRow(label: String, color: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.weight(1f),
        )
        if (enabled) {
            ColorSwatch(color, Modifier.size(34.dp))
        } else {
            Text(stringResource(R.string.hidden_cover_random_value), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ColorSwatch(color: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(CircleShape)
            .background(Color(color))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f), CircleShape),
    )
}

/** Two hues (from, to) over a hue strip; the strip shows the range random colors come from. */
@Composable
private fun HueRange(from: Int, to: Int, onChange: (Int, Int) -> Unit, onFinished: () -> Unit) {
    val rangeBrush = remember(from, to) {
        val span = if (to >= from) to - from else to + 360 - from
        Brush.horizontalGradient(List(7) { i -> Color.hsv((from + span * i / 6f) % 360f, 0.8f, 0.9f) })
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(CircleShape)
                .background(HueSpectrumBrush),
        )
        // The chosen range, from its first hue to its last (round through red when from > to).
        Box(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(rangeBrush),
        )
        IntSlider(
            label = stringResource(R.string.hidden_cover_hue_from),
            value = from,
            range = 0..359,
            shown = "$from°",
            onChange = { v -> onChange(v, to) },
            onFinished = onFinished,
        )
        IntSlider(
            label = stringResource(R.string.hidden_cover_hue_to),
            value = to,
            range = 0..359,
            shown = "$to°",
            onChange = { v -> onChange(from, v) },
            onFinished = onFinished,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteEditor(palette: List<Int>, onRemove: (Int) -> Unit, onAdd: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEachIndexed { i, color ->
                Box(Modifier.size(44.dp).clip(CircleShape).clickable { onRemove(i) }) {
                    ColorSwatch(color, Modifier.fillMaxSize())
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
            if (palette.size < HiddenCoverConfig.MAX_PALETTE) {
                Surface(
                    onClick = onAdd,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.hidden_cover_palette_add), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Text(
            stringResource(if (palette.isEmpty()) R.string.hidden_cover_palette_empty else R.string.hidden_cover_palette_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
