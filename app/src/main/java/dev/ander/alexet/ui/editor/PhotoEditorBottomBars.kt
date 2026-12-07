package dev.ander.alexet.ui.editor

import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.ander.alexet.R
import dev.ander.alexet.data.BlurConfig
import dev.ander.alexet.data.BlurType
import dev.ander.alexet.data.ImageEditState
import dev.ander.alexet.ui.components.AnimatedVisibility
import dev.ander.alexet.ui.components.DialogCard
import dev.ander.alexet.ui.components.DialogCardDivider
import dev.ander.alexet.ui.components.DialogIconBadge
import dev.ander.alexet.ui.components.DialogRadioRow
import dev.ander.alexet.ui.components.animateColorAsState
import dev.ander.alexet.ui.theme.tabular
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PhotoEditorMainTabs(
    currentTab: PhotoEditorTab,
    onTabSelected: (PhotoEditorTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PhotoEditorTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val containerColor by animateColorAsState(
                    targetValue = if (selected) colors.primaryContainer else colors.surfaceContainer,
                    label = "PhotoEditorTabBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    label = "PhotoEditorTabFg",
                )
                Surface(
                    onClick = { onTabSelected(tab) },
                    shape = CircleShape,
                    color = containerColor,
                    contentColor = contentColor,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(tab.titleRes),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AspectControlsBar(
    editState: ImageEditState,
    selectedOption: AspectOption,
    onOptionSelected: (AspectOption) -> Unit,
    onFlipH: () -> Unit,
    onFlipV: () -> Unit,
    onRotateDelta: (Int) -> Unit,
    onSetRotationAngle: (Int) -> Unit,
    onApplyExactCropRatio: (Float) -> Unit,
    onApplyCrop: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var showRotationDialog by remember { mutableStateOf(false) }
    var showExactDialog by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val applyCropAction = onApplyCrop?.takeIf {
            editState.crop.isValid &&
                (editState.crop.left > 0.005f || editState.crop.top > 0.005f || editState.crop.right < 0.995f || editState.crop.bottom < 0.995f)
        }

        val tonalBtnColors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
        )

        // Top row: Flip H, Flip V, Rotate Angle pill + Apply Crop CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = onFlipH,
                    colors = tonalBtnColors,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.Rounded.Flip, contentDescription = stringResource(R.string.flip_horizontal), modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = onFlipV,
                    colors = tonalBtnColors,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(
                        Icons.Rounded.Flip,
                        contentDescription = stringResource(R.string.flip_vertical),
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { rotationZ = 90f },
                    )
                }
                FilledTonalIconButton(
                    onClick = { onRotateDelta(-90) },
                    colors = tonalBtnColors,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = stringResource(R.string.rotate_left), modifier = Modifier.size(18.dp))
                }
                FilledTonalIconButton(
                    onClick = { onRotateDelta(90) },
                    colors = tonalBtnColors,
                    modifier = Modifier.size(38.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = stringResource(R.string.rotate_right), modifier = Modifier.size(18.dp))
                }
                FilledTonalButton(
                    onClick = { showRotationDialog = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (editState.rotation != 0) colors.primaryContainer else colors.surfaceContainerHigh,
                        contentColor = if (editState.rotation != 0) colors.onPrimaryContainer else colors.onSurface,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(38.dp),
                ) {
                    Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${editState.rotation}°",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (applyCropAction != null) {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = applyCropAction,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.height(38.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.apply_crop),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Bottom row: Scrollable Aspect Ratio Pill Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AspectOption.entries.forEach { option ->
                val selected = selectedOption == option
                FilterChip(
                    selected = selected,
                    onClick = {
                        if (option == AspectOption.EXACT) {
                            showExactDialog = true
                        } else {
                            onOptionSelected(option)
                        }
                    },
                    shape = CircleShape,
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.outlineVariant.copy(alpha = 0.35f),
                        selectedBorderColor = Color.Transparent,
                    ),
                    label = {
                        Text(
                            text = stringResource(option.labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.surfaceContainer,
                        labelColor = colors.onSurfaceVariant,
                        selectedContainerColor = colors.primaryContainer,
                        selectedLabelColor = colors.onPrimaryContainer,
                    ),
                )
            }
        }
    }

    if (showRotationDialog) {
        RotationAngleDialog(
            currentRotation = editState.rotation,
            onApply = { angle ->
                onSetRotationAngle(angle)
                showRotationDialog = false
            },
            onDismiss = { showRotationDialog = false },
        )
    }

    if (showExactDialog) {
        ExactAspectDialog(
            onApply = { ratio ->
                // onOptionSelected(EXACT) would recompute a free crop and wipe the ratio just set.
                onApplyExactCropRatio(ratio)
                showExactDialog = false
            },
            onDismiss = { showExactDialog = false },
        )
    }
}

private fun ImageEditState.adjustValueOf(param: AdjustParam): Float = when (param) {
    AdjustParam.BRIGHTNESS -> brightness
    AdjustParam.CONTRAST -> contrast
    AdjustParam.SATURATION -> saturation
    AdjustParam.SHADOWS -> shadows
    AdjustParam.HIGHLIGHTS -> highlights
    AdjustParam.EXPOSURE -> exposure
    AdjustParam.GAMMA -> gamma
    AdjustParam.TEMPERATURE -> temperature
    AdjustParam.SHARPNESS -> sharpness
}

@Composable
fun AdjustControlsBar(
    editState: ImageEditState,
    currentParam: AdjustParam,
    onParamSelected: (AdjustParam) -> Unit,
    onParamValueChange: (AdjustParam, Float) -> Unit,
    onParamValueChangeFinished: () -> Unit = {},
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val currentValue = editState.adjustValueOf(currentParam)
    val percentValue = (currentValue * 100).roundToInt()
    val isModified = abs(currentValue) > 0.005f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Top row: Compact Undo/Redo + parameter label & tabular % + Default tonal pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val undoRedoColors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = colors.surfaceContainerHigh,
                contentColor = colors.onSurface,
                disabledContainerColor = colors.surfaceContainer,
                disabledContentColor = colors.onSurface.copy(alpha = 0.32f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilledTonalIconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    colors = undoRedoColors,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = stringResource(R.string.undo),
                        modifier = Modifier.size(18.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    colors = undoRedoColors,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = stringResource(R.string.redo),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${stringResource(currentParam.labelRes)} ${if (percentValue > 0) "+$percentValue%" else "$percentValue%"}",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = if (isModified) colors.primary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FilledTonalButton(
                    onClick = {
                        onParamValueChange(currentParam, 0f)
                        onParamValueChangeFinished()
                    },
                    enabled = currentValue != 0f,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(32.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.surfaceContainerHigh,
                        contentColor = colors.onSurface,
                        disabledContainerColor = colors.surfaceContainer,
                        disabledContentColor = colors.onSurface.copy(alpha = 0.35f),
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.default_label),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        // Center slider: -------|------- (refined center tick at 0)
        val tickColor = colors.onSurfaceVariant.copy(alpha = 0.55f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Every parameter starts at the middle (sharpness below 0 softens).
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawLine(
                    color = tickColor,
                    start = Offset(cx, cy - 7.dp.toPx()),
                    end = Offset(cx, cy + 7.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            Slider(
                value = currentValue,
                onValueChange = { onParamValueChange(currentParam, it) },
                onValueChangeFinished = onParamValueChangeFinished,
                valueRange = -1f..1f,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                    inactiveTrackColor = colors.surfaceContainerHighest,
                ),
            )
        }

        // Parameter selector pill chips with active primary dot on modified parameters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AdjustParam.entries.forEach { param ->
                val selected = currentParam == param
                val paramModified = abs(editState.adjustValueOf(param)) > 0.005f
                FilterChip(
                    selected = selected,
                    onClick = { onParamSelected(param) },
                    shape = CircleShape,
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.outlineVariant.copy(alpha = 0.35f),
                        selectedBorderColor = Color.Transparent,
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.surfaceContainer,
                        labelColor = colors.onSurfaceVariant,
                        selectedContainerColor = colors.primaryContainer,
                        selectedLabelColor = colors.onPrimaryContainer,
                    ),
                    label = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (paramModified) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) colors.onPrimaryContainer else colors.primary),
                                )
                            }
                            Text(
                                text = stringResource(param.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun BlurControlsBar(
    config: BlurConfig,
    onConfigChange: (BlurConfig) -> Unit,
    onConfigChangeFinished: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Blur Type Pill Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BlurType.entries.forEach { type ->
                val labelRes = when (type) {
                    BlurType.NONE -> R.string.blur_none
                    BlurType.RADIAL -> R.string.blur_radial
                    BlurType.MIRROR -> R.string.blur_mirror
                    BlurType.LINEAR -> R.string.blur_linear
                    BlurType.GAUSSIAN -> R.string.blur_gaussian
                }
                val selected = config.type == type
                FilterChip(
                    selected = selected,
                    onClick = {
                        val newRadius = if (type != BlurType.NONE && config.radius <= 1f) 25f else config.radius
                        onConfigChange(config.copy(type = type, radius = newRadius))
                        onConfigChangeFinished()
                    },
                    shape = CircleShape,
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = colors.outlineVariant.copy(alpha = 0.35f),
                        selectedBorderColor = Color.Transparent,
                    ),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = colors.surfaceContainer,
                        labelColor = colors.onSurfaceVariant,
                        selectedContainerColor = colors.primaryContainer,
                        selectedLabelColor = colors.onPrimaryContainer,
                    ),
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    },
                )
            }
        }

        if (config.type != BlurType.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.blur_strength),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = "${config.radius.roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
            }
            Slider(
                value = config.radius,
                onValueChange = { onConfigChange(config.copy(radius = it)) },
                onValueChangeFinished = onConfigChangeFinished,
                valueRange = 0f..100f,
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                    inactiveTrackColor = colors.surfaceContainerHighest,
                ),
            )
            // Focus types only: how quickly sharp turns into full blur.
            if (config.type != BlurType.GAUSSIAN) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.blur_falloff),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = "${(config.falloff * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                    )
                }
                Slider(
                    value = config.falloff,
                    onValueChange = { onConfigChange(config.copy(falloff = it)) },
                    onValueChangeFinished = onConfigChangeFinished,
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.surfaceContainerHighest,
                    ),
                )
            }
        }
    }
}

@Composable
fun StickerControlsBar(
    hasSelection: Boolean,
    onAddStickerClick: () -> Unit,
    onRotateStep: (Float) -> Unit,
    onMoveStep: (Float, Float) -> Unit,
    onDeleteSelected: () -> Unit,
    onDeselect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tonalBtnColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    )
    // A selected item's buttons don't all fit on a phone: the row scrolls (the last one, x, was cut off).
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (hasSelection) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = if (hasSelection) Arrangement.spacedBy(8.dp) else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!hasSelection) {
            FilledTonalButton(
                onClick = onAddStickerClick,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.add_sticker), style = MaterialTheme.typography.labelLarge)
            }
        } else {
            // Selected item options: -90°, +90°, move by 1% of the image, delete
            FilledTonalIconButton(onClick = { onRotateStep(-90f) }, colors = tonalBtnColors) {
                Text("-90°", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall.tabular())
            }
            FilledTonalIconButton(onClick = { onRotateStep(90f) }, colors = tonalBtnColors) {
                Text("+90°", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall.tabular())
            }
            FilledTonalIconButton(onClick = { onMoveStep(0f, -MOVE_STEP) }, colors = tonalBtnColors) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.move_up))
            }
            FilledTonalIconButton(onClick = { onMoveStep(0f, MOVE_STEP) }, colors = tonalBtnColors) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.move_down))
            }
            FilledTonalIconButton(onClick = { onMoveStep(-MOVE_STEP, 0f) }, colors = tonalBtnColors) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.move_left))
            }
            FilledTonalIconButton(onClick = { onMoveStep(MOVE_STEP, 0f) }, colors = tonalBtnColors) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.move_right))
            }
            FilledTonalIconButton(
                onClick = onDeleteSelected,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                ),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete_clip))
            }
            FilledTonalIconButton(onClick = onDeselect, colors = tonalBtnColors) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
            }
        }
    }
}

@Composable
fun TextControlsBar(
    hasSelection: Boolean,
    onAddTextClick: () -> Unit,
    onEditTextClick: () -> Unit,
    onRotateStep: (Float) -> Unit,
    onMoveStep: (Float, Float) -> Unit,
    onDeleteSelected: () -> Unit,
    onDeselect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tonalBtnColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    )
    // A selected item's buttons don't all fit on a phone: the row scrolls (the last one, x, was cut off).
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (hasSelection) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = if (hasSelection) Arrangement.spacedBy(8.dp) else Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!hasSelection) {
            FilledTonalButton(
                onClick = onAddTextClick,
                shape = CircleShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.add_text), style = MaterialTheme.typography.labelLarge)
            }
        } else {
            FilledTonalIconButton(
                onClick = onEditTextClick,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                ),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.edit))
            }
            FilledTonalIconButton(onClick = { onRotateStep(-90f) }, colors = tonalBtnColors) {
                Text("-90°", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall.tabular())
            }
            FilledTonalIconButton(onClick = { onRotateStep(90f) }, colors = tonalBtnColors) {
                Text("+90°", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall.tabular())
            }
            FilledTonalIconButton(onClick = { onMoveStep(0f, -MOVE_STEP) }, colors = tonalBtnColors) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.move_up))
            }
            FilledTonalIconButton(onClick = { onMoveStep(0f, MOVE_STEP) }, colors = tonalBtnColors) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = stringResource(R.string.move_down))
            }
            FilledTonalIconButton(onClick = { onMoveStep(-MOVE_STEP, 0f) }, colors = tonalBtnColors) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.move_left))
            }
            FilledTonalIconButton(onClick = { onMoveStep(MOVE_STEP, 0f) }, colors = tonalBtnColors) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = stringResource(R.string.move_right))
            }
            FilledTonalIconButton(
                onClick = onDeleteSelected,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.errorContainer,
                    contentColor = colors.onErrorContainer,
                ),
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete))
            }
            FilledTonalIconButton(onClick = onDeselect, colors = tonalBtnColors) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
            }
        }
    }
}

/** Text Editing Panel with full formatting toolbar, color swatches, full color picker, and pill actions. */
@Composable
fun TextEditExpandedPanel(
    initialText: String,
    initialAlignment: Int,
    initialBold: Boolean,
    initialItalic: Boolean,
    initialUnderline: Boolean,
    initialStrikethrough: Boolean,
    initialFontSize: Float,
    initialColor: Int,
    onConfirm: (text: String, align: Int, bold: Boolean, italic: Boolean, underline: Boolean, strike: Boolean, size: Float, color: Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    panelKey: Any? = null,
) {
    var text by remember(panelKey) { mutableStateOf(initialText) }
    var alignment by remember(panelKey) { mutableIntStateOf(initialAlignment) }
    var isBold by remember(panelKey) { mutableStateOf(initialBold) }
    var isItalic by remember(panelKey) { mutableStateOf(initialItalic) }
    var isUnderline by remember(panelKey) { mutableStateOf(initialUnderline) }
    var isStrikethrough by remember(panelKey) { mutableStateOf(initialStrikethrough) }
    var fontSize by remember(panelKey) { mutableFloatStateOf(initialFontSize) }
    var color by remember(panelKey) { mutableIntStateOf(initialColor) }
    var showFullColorPicker by remember(panelKey) { mutableStateOf(false) }

    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Clean single-border filled text input area
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.text_hint),
                        color = colors.onSurfaceVariant,
                    )
                },
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainer,
                    unfocusedContainerColor = colors.surfaceContainer,
                    focusedBorderColor = colors.primary,
                    unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.4f),
                    cursorColor = colors.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 210.dp),
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = Color(color),
                    fontSize = fontSize.sp,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal,
                    textDecoration = when {
                        isUnderline && isStrikethrough -> TextDecoration.combine(
                            listOf(TextDecoration.Underline, TextDecoration.LineThrough),
                        )
                        isUnderline -> TextDecoration.Underline
                        isStrikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    },
                    textAlign = when (alignment) {
                        0 -> TextAlign.Left
                        2 -> TextAlign.Right
                        else -> TextAlign.Center
                    },
                ),
            )

            // Formatting toolbar: [L] [C] [R] | [B] [I] [U] [S] | [-] [size] [+]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                @Composable
                fun FormatToggle(
                    active: Boolean,
                    onClick: () -> Unit,
                    content: @Composable () -> Unit,
                ) {
                    FilledTonalIconButton(
                        onClick = onClick,
                        modifier = Modifier.size(38.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (active) colors.primaryContainer else colors.surfaceContainer,
                            contentColor = if (active) colors.onPrimaryContainer else colors.onSurface,
                        ),
                    ) {
                        content()
                    }
                }

                // Alignments
                FormatToggle(active = alignment == 0, onClick = { alignment = 0 }) {
                    Icon(Icons.AutoMirrored.Rounded.FormatAlignLeft, contentDescription = stringResource(R.string.align_left), modifier = Modifier.size(18.dp))
                }
                FormatToggle(active = alignment == 1, onClick = { alignment = 1 }) {
                    Icon(Icons.Rounded.FormatAlignCenter, contentDescription = stringResource(R.string.align_center), modifier = Modifier.size(18.dp))
                }
                FormatToggle(active = alignment == 2, onClick = { alignment = 2 }) {
                    Icon(Icons.AutoMirrored.Rounded.FormatAlignRight, contentDescription = stringResource(R.string.align_right), modifier = Modifier.size(18.dp))
                }

                Spacer(Modifier.width(4.dp))

                // Styles: B, I, U, S
                FormatToggle(active = isBold, onClick = { isBold = !isBold }) {
                    Text("B", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                FormatToggle(active = isItalic, onClick = { isItalic = !isItalic }) {
                    Text("I", fontStyle = FontStyle.Italic, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                }
                FormatToggle(active = isUnderline, onClick = { isUnderline = !isUnderline }) {
                    Icon(Icons.Rounded.FormatUnderlined, contentDescription = stringResource(R.string.underline), modifier = Modifier.size(18.dp))
                }
                FormatToggle(active = isStrikethrough, onClick = { isStrikethrough = !isStrikethrough }) {
                    Icon(Icons.Rounded.FormatStrikethrough, contentDescription = stringResource(R.string.strikethrough), modifier = Modifier.size(18.dp))
                }

                Spacer(Modifier.width(4.dp))

                // Font size pill [-] [size] [+]
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainer,
                    contentColor = colors.onSurface,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    ) {
                        IconButton(
                            onClick = { fontSize = (fontSize - 2f).coerceAtLeast(8f) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.font_smaller), modifier = Modifier.size(18.dp))
                        }
                        Text(
                            text = "${fontSize.roundToInt()}",
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp),
                        )
                        IconButton(
                            onClick = { fontSize = (fontSize + 2f).coerceAtMost(72f) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.font_larger), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Quick Color Swatches + Full Color Picker button
            val swatches = remember {
                listOf(
                    android.graphics.Color.WHITE,
                    android.graphics.Color.BLACK,
                    android.graphics.Color.YELLOW,
                    android.graphics.Color.RED,
                    android.graphics.Color.GREEN,
                    android.graphics.Color.CYAN,
                    android.graphics.Color.MAGENTA,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val isCustomColor = color !in swatches
                FilledTonalIconButton(
                    onClick = { showFullColorPicker = true },
                    modifier = Modifier.size(38.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (isCustomColor) colors.primaryContainer else colors.surfaceContainer,
                        contentColor = if (isCustomColor) colors.onPrimaryContainer else colors.onSurface,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = stringResource(R.string.brush_color),
                        modifier = Modifier.size(19.dp),
                    )
                }

                swatches.forEach { c ->
                    val isSelected = color == c
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { color = c },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (isSelected) 28.dp else 24.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) colors.primary else colors.outlineVariant,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }

            // Bottom action bar: Pill Cancel & Filled Primary Pill Confirm
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = onCancel,
                    shape = CircleShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.surfaceContainer,
                        contentColor = colors.onSurface,
                    ),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.cancel))
                }

                Button(
                    onClick = {
                        if (text.isNotBlank()) {
                            onConfirm(text, alignment, isBold, isItalic, isUnderline, isStrikethrough, fontSize, color)
                        }
                    },
                    enabled = text.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.edit_confirm))
                }
            }
        }
    }

    if (showFullColorPicker) {
        Dialog(onDismissRequest = { showFullColorPicker = false }) {
            AdvancedColorPickerView(
                initialColor = color,
                onColorSelected = { color = it },
                onOpenEyedropper = null,
                onClose = { showFullColorPicker = false },
                shape = RoundedCornerShape(28.dp),
            )
        }
    }
}

/** Brush controls with smooth animated Size/Hardness slider and circular tonal buttons. */
@Composable
fun BrushControlsBar(
    activeMode: BrushToolMode,
    onModeSelected: (BrushToolMode) -> Unit,
    brushColor: Int,
    brushSize: Float,
    onBrushSizeChange: (Float) -> Unit,
    brushHardness: Float,
    onBrushHardnessChange: (Float) -> Unit,
    onOpenColorPicker: () -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Animated slider panel when Size or Hardness is active
        AnimatedVisibility(
            visible = activeMode == BrushToolMode.SIZE || activeMode == BrushToolMode.HARDNESS,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
            ) {
                if (activeMode == BrushToolMode.SIZE) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size((brushSize * 0.4f).coerceIn(3f, 38f).dp)
                                    .clip(CircleShape)
                                    .background(Color(brushColor))
                                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), CircleShape),
                            )
                        }
                        Slider(
                            value = brushSize,
                            onValueChange = onBrushSizeChange,
                            valueRange = 4f..100f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.primary,
                                activeTrackColor = colors.primary,
                                inactiveTrackColor = colors.surfaceContainerHighest,
                            ),
                        )
                        Text(
                            text = "${brushSize.roundToInt()}",
                            color = colors.onSurface,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp),
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.brush_hardness),
                            color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Slider(
                            value = brushHardness,
                            onValueChange = onBrushHardnessChange,
                            valueRange = 0.05f..1.0f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.primary,
                                activeTrackColor = colors.primary,
                                inactiveTrackColor = colors.surfaceContainerHighest,
                            ),
                        )
                        Text(
                            text = "${(brushHardness * 100f).roundToInt()}%",
                            color = colors.onSurface,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(40.dp),
                        )
                    }
                }
            }
        }

        // 3 Circular tonal buttons: [Color], [Size], [Hardness]
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. Color
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenColorPicker() }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(brushColor))
                        .border(
                            width = if (activeMode == BrushToolMode.COLOR) 2.5.dp else 1.5.dp,
                            color = if (activeMode == BrushToolMode.COLOR) colors.primary else colors.outlineVariant,
                            shape = CircleShape,
                        ),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.brush_color),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurface,
                )
            }

            // 2. Size
            val sizeActive = activeMode == BrushToolMode.SIZE
            val sizeBg by animateColorAsState(
                targetValue = if (sizeActive) colors.primaryContainer else colors.surfaceContainerHigh,
                label = "BrushSizeBg",
            )
            val sizeFg by animateColorAsState(
                targetValue = if (sizeActive) colors.onPrimaryContainer else colors.onSurface,
                label = "BrushSizeFg",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onModeSelected(if (sizeActive) BrushToolMode.NONE else BrushToolMode.SIZE)
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(sizeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.OpenInFull, contentDescription = null, tint = sizeFg, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.brush_size),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sizeActive) colors.primary else colors.onSurface,
                )
            }

            // 3. Hardness
            val hardnessActive = activeMode == BrushToolMode.HARDNESS
            val hardnessBg by animateColorAsState(
                targetValue = if (hardnessActive) colors.primaryContainer else colors.surfaceContainerHigh,
                label = "BrushHardnessBg",
            )
            val hardnessFg by animateColorAsState(
                targetValue = if (hardnessActive) colors.onPrimaryContainer else colors.onSurface,
                label = "BrushHardnessFg",
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        onModeSelected(if (hardnessActive) BrushToolMode.NONE else BrushToolMode.HARDNESS)
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(hardnessBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Opacity, contentDescription = null, tint = hardnessFg, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.brush_hardness),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hardnessActive) colors.primary else colors.onSurface,
                )
            }
        }
    }
}

/** Full HSV + Alpha Color-Picker View with preset swatches and Eyedropper. */
@Composable
fun AdvancedColorPickerView(
    initialColor: Int,
    onColorSelected: (Int) -> Unit,
    onOpenEyedropper: (() -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
) {
    val initialHsv = remember(initialColor) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor, hsv)
        Triple(hsv[0], hsv[1], hsv[2])
    }
    val initialAlpha = remember(initialColor) {
        android.graphics.Color.alpha(initialColor) / 255f
    }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv.first) }
    var sat by remember(initialColor) { mutableFloatStateOf(initialHsv.second) }
    var valB by remember(initialColor) { mutableFloatStateOf(initialHsv.third) }
    var alpha by remember(initialColor) { mutableFloatStateOf(initialAlpha) }

    val computedColor = remember(hue, sat, valB, alpha) {
        android.graphics.Color.HSVToColor((alpha * 255).roundToInt(), floatArrayOf(hue, sat, valB))
    }
    val hexCode = remember(computedColor) {
        String.format(Locale.US, "#%08X", computedColor)
    }
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding(),
        color = colors.surfaceContainerHigh,
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Upper section: Hue strip (left), Sat/Val 2D Canvas (center), Alpha strip (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left: Hue strip. Top = 360, bottom = 0 (same direction as the old rotated slider).
                // Custom input: a Slider rotated inside a 32 dp box was clamped to ~32 dp of travel.
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Red, Color.Magenta, Color.Blue,
                                    Color.Cyan, Color.Green, Color.Yellow, Color.Red,
                                ),
                            ),
                        )
                        .fractionInput(initialColor) { _, fy -> hue = (1f - fy) * 360f },
                ) {
                    StripThumb(fraction = 1f - hue / 360f)
                }

                // Center: Saturation (x) & Value (y) field, tap or drag to pick
                val baseHueColor = remember(hue) {
                    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.horizontalGradient(listOf(Color.White, baseHueColor)),
                        )
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black)),
                        )
                        .fractionInput(initialColor) { fx, fy ->
                            sat = fx
                            valB = 1f - fy
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = sat * size.width
                        val cy = (1f - valB) * size.height
                        drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
                        drawCircle(Color.Black, radius = 6.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                    }
                }

                // Right: Alpha strip. Top = opaque, bottom = transparent.
                val opaqueColor = remember(hue, sat, valB) {
                    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, valB)))
                }
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceContainerHighest)
                        .background(Brush.verticalGradient(listOf(opaqueColor, opaqueColor.copy(alpha = 0f))))
                        .fractionInput(initialColor) { _, fy -> alpha = 1f - fy },
                ) {
                    StripThumb(fraction = 1f - alpha)
                }
            }

            // Swatches row with Eyedropper button on the left
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onOpenEyedropper != null) {
                    FilledTonalIconButton(
                        onClick = onOpenEyedropper,
                        modifier = Modifier
                            .size(40.dp)
                            .border(1.5.dp, colors.primary, CircleShape),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.surfaceContainer,
                            contentColor = colors.primary,
                        ),
                    ) {
                        Icon(Icons.Rounded.Colorize, contentDescription = stringResource(R.string.eyedropper), modifier = Modifier.size(20.dp))
                    }
                }

                val swatches = remember {
                    listOf(
                        android.graphics.Color.WHITE,
                        android.graphics.Color.GRAY,
                        android.graphics.Color.BLACK,
                        android.graphics.Color.CYAN,
                        android.graphics.Color.BLUE,
                        0xFF8A2BE2.toInt(),
                        0xFFFF69B4.toInt(),
                        android.graphics.Color.MAGENTA,
                        android.graphics.Color.RED,
                        android.graphics.Color.YELLOW,
                        android.graphics.Color.GREEN,
                    )
                }
                swatches.forEach { c ->
                    val selected = computedColor == c
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.6f),
                                shape = CircleShape,
                            )
                            .clickable {
                                val hsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(c, hsv)
                                hue = hsv[0]
                                sat = hsv[1]
                                valB = hsv[2]
                                alpha = android.graphics.Color.alpha(c) / 255f
                            },
                    )
                }
            }

            // Bottom Bar: Cancel pill | Color preview + hex | Confirm pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = onClose,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.surfaceContainer,
                        contentColor = colors.onSurface,
                    ),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                }

                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(computedColor))
                                .border(1.dp, colors.outlineVariant, CircleShape),
                        )
                        Text(
                            text = hexCode,
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = colors.onSurface,
                        )
                    }
                }

                Button(
                    onClick = {
                        onColorSelected(computedColor)
                        onClose()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.edit_confirm), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun RotationAngleDialog(
    currentRotation: Int,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var angle by remember { mutableFloatStateOf(currentRotation.toFloat()) }
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.surfaceContainerHigh,
        icon = { DialogIconBadge(icon = Icons.AutoMirrored.Rounded.RotateRight, highlighted = true) },
        title = { Text(stringResource(R.string.rotate_right)) },
        text = {
            DialogCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${angle.roundToInt()}°",
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Slider(
                        value = angle,
                        onValueChange = { angle = it },
                        // Quarter turns only: a free angle cannot be reproduced by the export.
                        valueRange = 0f..270f,
                        steps = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(0, 90, 180, 270).forEach { preset ->
                            val selected = angle.roundToInt() == preset
                            FilledTonalButton(
                                onClick = { angle = preset.toFloat() },
                                shape = CircleShape,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
                                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                                ),
                            ) {
                                Text("$preset°", style = MaterialTheme.typography.labelMedium.tabular(), maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(((angle / 90f).roundToInt() * 90) % 360) },
                shape = CircleShape,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_no))
            }
        },
    )
}

@Composable
private fun ExactAspectDialog(
    onApply: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var isPixelMode by remember { mutableStateOf(false) }
    var valX by remember { mutableStateOf("16") }
    var valY by remember { mutableStateOf("9") }
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.surfaceContainerHigh,
        icon = { DialogIconBadge(icon = Icons.Rounded.AspectRatio, highlighted = true) },
        title = { Text(stringResource(R.string.aspect_exact)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogCard {
                    DialogRadioRow(
                        selected = !isPixelMode,
                        title = stringResource(R.string.ratio_mode),
                        onClick = {
                            isPixelMode = false
                            valX = "16"
                            valY = "9"
                        },
                    )
                    DialogCardDivider()
                    DialogRadioRow(
                        selected = isPixelMode,
                        title = stringResource(R.string.pixel_mode),
                        onClick = {
                            isPixelMode = true
                            valX = "1920"
                            valY = "1080"
                        },
                    )
                }

                DialogCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = valX,
                            onValueChange = { valX = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("X") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.tabular(),
                            modifier = Modifier.weight(1f),
                        )
                        Text(if (isPixelMode) "×" else ":", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        OutlinedTextField(
                            value = valY,
                            onValueChange = { valY = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("Y") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            textStyle = MaterialTheme.typography.bodyLarge.tabular(),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            val ratio = parseExactAspectRatio(valX, valY)
            Button(
                // Empty, zero, non-finite, or extreme ratios are rejected (extreme ratios freeze crop handles).
                enabled = ratio != null,
                shape = CircleShape,
                onClick = {
                    if (ratio != null) onApply(ratio)
                },
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_no))
            }
        },
    )
}

internal fun parseExactAspectRatio(valX: String, valY: String): Float? {
    val x = valX.toFloatOrNull() ?: return null
    val y = valY.toFloatOrNull() ?: return null
    if (!x.isFinite() || !y.isFinite() || x <= 0f || y <= 0f) return null
    val ratio = x / y
    if (!ratio.isFinite() || ratio < 0.05f || ratio > 20f) return null
    return ratio
}

/** Tap/drag anywhere in the element reports the pointer as fractions (0..1) of width and height. */
private fun Modifier.fractionInput(key: Any?, onFraction: (Float, Float) -> Unit): Modifier =
    pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown()
            fun emit(p: Offset) = onFraction(
                (p.x / size.width).coerceIn(0f, 1f),
                (p.y / size.height).coerceIn(0f, 1f),
            )
            down.consume()
            emit(down.position)
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                change.consume()
                emit(change.position)
            }
        }
    }

/** Horizontal marker across a vertical strip at [fraction] of its height. */
@Composable
private fun StripThumb(fraction: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val y = fraction.coerceIn(0f, 1f) * size.height
        drawRect(
            color = Color.Black,
            topLeft = Offset(0f, y - 3.dp.toPx()),
            size = Size(size.width, 6.dp.toPx()),
            style = Stroke(1.dp.toPx()),
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(1.dp.toPx(), y - 2.dp.toPx()),
            size = Size(size.width - 2.dp.toPx(), 4.dp.toPx()),
            style = Stroke(2.dp.toPx()),
        )
    }
}

/** Arrow buttons move a selected sticker/text by 1% of the image (independent of the screen). */
private const val MOVE_STEP = 0.01f
