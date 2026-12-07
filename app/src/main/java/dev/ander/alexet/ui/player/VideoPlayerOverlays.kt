package dev.ander.alexet.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.ander.alexet.R
import dev.ander.alexet.ui.components.ExpressiveGroupCard
import dev.ander.alexet.ui.components.groupedItemPosition
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular

internal const val SPEED_SLIDER_MIN = 0.25f
internal const val SPEED_SLIDER_MAX = 3.0f
/** 55 intervals of exact 0.05× between 0.25× and 3.00× (so 1.00× and 1.50× are always reachable). */
internal const val SPEED_SLIDER_STEPS = 54

internal fun snapPlaybackSpeed(raw: Float): Float =
    (Math.round(raw.coerceIn(SPEED_SLIDER_MIN, SPEED_SLIDER_MAX) * 20f) / 20f)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
    /** A step of the slider: plays at that speed, saved by [onSelectSpeed] once the slide ends. */
    onSlideSpeed: (Float) -> Unit = onSelectSpeed,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var speed by remember(currentSpeed) { mutableFloatStateOf(currentSpeed) }
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    // The last slider step not yet given to onSelectSpeed (NaN: none).
    val slid = remember { floatArrayOf(Float.NaN) }
    fun select(value: Float) {
        slid[0] = Float.NaN
        onSelectSpeed(value)
    }
    // A sheet closed in the middle of a slide still saves where it stopped.
    val latestOnSelectSpeed by rememberUpdatedState(onSelectSpeed)
    DisposableEffect(Unit) {
        onDispose {
            val pending = slid[0]
            if (!pending.isNaN()) {
                slid[0] = Float.NaN
                latestOnSelectSpeed(pending)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AlexetDesignTokens.SheetCorner,
            topEnd = AlexetDesignTokens.SheetCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.select_playback_speed),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Borderless tonal stepper + slider card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val next = (speed - 0.1f).coerceAtLeast(0.25f)
                                speed = (Math.round(next * 100f) / 100f)
                                select(speed)
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = null)
                        }

                        Text(
                            text = String.format(
                                androidx.compose.ui.platform.LocalLocale.current.platformLocale,
                                "%.2f×",
                                speed,
                            ),
                            style = MaterialTheme.typography.headlineMedium.tabular().copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            ),
                            textAlign = TextAlign.Center,
                        )

                        FilledTonalIconButton(
                            onClick = {
                                val next = (speed + 0.1f).coerceAtMost(3.0f)
                                speed = (Math.round(next * 100f) / 100f)
                                select(speed)
                            },
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                        }
                    }

                    Slider(
                        value = speed,
                        valueRange = SPEED_SLIDER_MIN..SPEED_SLIDER_MAX,
                        steps = SPEED_SLIDER_STEPS,
                        onValueChange = {
                            speed = snapPlaybackSpeed(it)
                            slid[0] = speed
                            onSlideSpeed(speed)
                        },
                        // Saved once, at the end of the slide, instead of at every step.
                        onValueChangeFinished = {
                            val pending = slid[0]
                            if (!pending.isNaN()) select(pending)
                        },
                    )
                }
            }

            // Pill preset chips
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    val isSelected = Math.abs(preset - speed) < 0.04f
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            speed = preset
                            select(preset)
                        },
                        shape = CircleShape,
                        border = null,
                        label = {
                            Text(
                                text = if (preset == 1.0f) "1.0× (Normal)" else "${preset}×",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                            )
                        },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoScaleSheet(
    currentScale: VideoContentScale,
    onSelectScale: (VideoContentScale) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val entries = VideoContentScale.entries

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AlexetDesignTokens.SheetCorner,
            topEnd = AlexetDesignTokens.SheetCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.video_scale),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
            )

            Column(verticalArrangement = Arrangement.spacedBy(AlexetDesignTokens.GroupItemGap)) {
                entries.forEachIndexed { index, scaleOption ->
                    val isSelected = scaleOption == currentScale
                    val colors = MaterialTheme.colorScheme
                    ExpressiveGroupCard(
                        position = groupedItemPosition(index, entries.size),
                        containerColor = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                        onClick = {
                            onSelectScale(scaleOption)
                            onDismiss()
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Icon(
                                imageVector = scaleOption.icon,
                                contentDescription = null,
                                tint = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )

                            Text(
                                text = stringResource(scaleOption.titleRes),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                ),
                                modifier = Modifier.weight(1f),
                            )

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
