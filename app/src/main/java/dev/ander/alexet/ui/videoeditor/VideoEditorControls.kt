package dev.ander.alexet.ui.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ander.alexet.R
import dev.ander.alexet.data.videoeditor.VideoProjectAspectRatio
import dev.ander.alexet.ui.components.DialogActionRow
import dev.ander.alexet.ui.components.DialogCard
import dev.ander.alexet.ui.components.DialogCardDivider
import dev.ander.alexet.ui.components.DialogIconBadge
import dev.ander.alexet.ui.components.animateColorAsState
import dev.ander.alexet.ui.theme.tabular
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val EmeraldAudioTint = Color(0xFF34D399)

@Composable
fun VideoEditorControls(
    state: VideoEditorStateHolder,
    onAddAudioClick: () -> Unit,
    onAddVideoAsAudioClick: () -> Unit,
    onAddStickerClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Another picture for the sticker with this id. */
    onReplaceStickerClick: (String) -> Unit = {},
) {
    val selectedClip = state.project.selectedClip
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary

    var showRotationDialog by remember { mutableStateOf(false) }
    var showAudioSourceDialog by remember { mutableStateOf(false) }

    val tonalIconColors = IconButtonDefaults.filledTonalIconButtonColors(
        containerColor = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
    )
    val sliderColors = SliderDefaults.colors(
        thumbColor = colors.primary,
        activeTrackColor = colors.primary,
        inactiveTrackColor = colors.surfaceContainerHighest,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow),
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = colors.outlineVariant.copy(alpha = 0.22f),
        )

        // --- Tool Specific Content Area ---
        when (state.currentTab) {
            VideoEditorTab.TIMELINE, VideoEditorTab.TRIM_SPLIT -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.trim_split),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                    )
                    // Stepper buttons to move the playhead by exact amounts: equal widths, one line each.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PlayheadStepPresets.forEach { (delta, label) ->
                            FilledTonalButton(
                                onClick = { state.seekTo(state.playheadMs + delta) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colors.surfaceContainerHigh,
                                    contentColor = colors.onSurface,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    // Split Button
                    Button(
                        onClick = { state.splitSelectedClipAtPlayhead() },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.split_clip))
                    }
                }
            }

            VideoEditorTab.SPEED -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    var applyToAll by remember { mutableStateOf(false) }
                    val currentSpeed = selectedClip?.speed ?: 1.0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${stringResource(R.string.speed)}: ${currentSpeed}x",
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.apply_to_all),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = applyToAll, onCheckedChange = { applyToAll = it })
                        }
                    }

                    // Speed Pill Chips
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(SpeedPresets) { spd ->
                            val selected = currentSpeed == spd
                            VideoToolPillChip(
                                selected = selected,
                                onClick = { state.updateSpeed(spd, applyToAll) },
                                label = "${spd}x",
                                tabular = true,
                            )
                        }
                    }
                }
            }

            VideoEditorTab.AUDIO -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val clip = selectedClip
                    val isMuted = clip?.isMuted ?: false
                    val volume = clip?.volume ?: 1.0f

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = if (isMuted) colors.onSurfaceVariant else colors.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.clip_volume)}: ${(volume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.mute_original),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = isMuted,
                                onCheckedChange = { state.updateVolume(volume, it) },
                            )
                        }
                    }

                    if (!isMuted) {
                        Slider(
                            value = volume,
                            // One undo step per slide (updateVolume records it): a second one
                            // here made the first Undo after it do nothing.
                            onValueChange = { state.updateVolume(it, false, recordUndo = false) },
                            valueRange = 0f..2f,
                            colors = sliderColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Add Audio CTA
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showAudioSourceDialog = true },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.add_audio))
                        }
                    }

                    // Audio Tracks List
                    if (state.project.audioTracks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.project.audioTracks.forEach { track ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.surfaceContainerHigh,
                                    contentColor = colors.onSurface,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(
                                                imageVector = if (track.isVideoSource) Icons.Rounded.VideoLibrary else Icons.Rounded.Audiotrack,
                                                contentDescription = null,
                                                tint = EmeraldAudioTint,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = track.displayName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        FilledTonalIconButton(
                                            onClick = { state.removeAudioTrack(track.id) },
                                            modifier = Modifier.size(30.dp),
                                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                                containerColor = colors.errorContainer,
                                                contentColor = colors.onErrorContainer,
                                            ),
                                        ) {
                                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            VideoEditorTab.ADJUST -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val clip = selectedClip ?: state.project.clips.firstOrNull() ?: return@Column
                    var currentParam by remember { mutableStateOf("brightness") }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (currentParam) {
                                "brightness" -> "${stringResource(R.string.brightness)}: ${(clip.brightness * 100).roundToInt()}%"
                                "contrast" -> "${stringResource(R.string.contrast)}: ${(clip.contrast * 100).roundToInt()}%"
                                "saturation" -> "${stringResource(R.string.saturation)}: ${(clip.saturation * 100).roundToInt()}%"
                                else -> "${stringResource(R.string.gamma)}: ${String.format(Locale.US, "%.2f", clip.gamma)}"
                            },
                            style = MaterialTheme.typography.titleSmall.tabular(),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )

                        // Rotation, Flip & Reset
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalIconButton(
                                onClick = { state.updateRotationFlip((clip.rotation - 90 + 360) % 360, clip.flipH, clip.flipV) },
                                colors = tonalIconColors,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            FilledTonalIconButton(
                                onClick = { state.updateRotationFlip((clip.rotation + 90) % 360, clip.flipH, clip.flipV) },
                                colors = tonalIconColors,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            FilledTonalIconButton(
                                onClick = { state.updateRotationFlip(clip.rotation, !clip.flipH, clip.flipV) },
                                colors = tonalIconColors,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(17.dp))
                            }
                            FilledTonalIconButton(
                                onClick = { state.updateAdjust(0f, 0f, 0f, 1.0f) },
                                colors = tonalIconColors,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    val currentValue = when (currentParam) {
                        "brightness" -> clip.brightness
                        "contrast" -> clip.contrast
                        "saturation" -> clip.saturation
                        else -> clip.gamma - 1f
                    }

                    Slider(
                        value = currentValue,
                        onValueChange = { newVal ->
                            when (currentParam) {
                                "brightness" -> state.updateAdjust(newVal, clip.contrast, clip.saturation, clip.gamma)
                                "contrast" -> state.updateAdjust(clip.brightness, newVal, clip.saturation, clip.gamma)
                                "saturation" -> state.updateAdjust(clip.brightness, clip.contrast, newVal, clip.gamma)
                                "gamma" -> state.updateAdjust(clip.brightness, clip.contrast, clip.saturation, 1f + newVal)
                            }
                        },
                        valueRange = -1f..1f,
                        colors = sliderColors,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Horizontally scrollable chips so verbose locales never clip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VideoToolPillChip(
                            selected = currentParam == "brightness",
                            modified = abs(clip.brightness) > 0.005f,
                            onClick = { currentParam = "brightness" },
                            label = stringResource(R.string.brightness),
                        )
                        VideoToolPillChip(
                            selected = currentParam == "contrast",
                            modified = abs(clip.contrast) > 0.005f,
                            onClick = { currentParam = "contrast" },
                            label = stringResource(R.string.contrast),
                        )
                        VideoToolPillChip(
                            selected = currentParam == "saturation",
                            modified = abs(clip.saturation) > 0.005f,
                            onClick = { currentParam = "saturation" },
                            label = stringResource(R.string.saturation),
                        )
                        VideoToolPillChip(
                            selected = currentParam == "gamma",
                            modified = abs(clip.gamma - 1f) > 0.005f,
                            onClick = { currentParam = "gamma" },
                            label = stringResource(R.string.gamma),
                        )
                    }
                }
            }

            VideoEditorTab.ASPECT -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.aspect_ratio),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // "Fit" toggle: the picture fits the frame and stays inside it; lit while on.
                            FilledTonalButton(
                                onClick = { state.toggleFit() },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(36.dp),
                                colors = if (state.fitLocked) {
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer,
                                    )
                                } else {
                                    ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colors.surfaceContainerHigh,
                                        contentColor = colors.onSurface,
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.FitScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(stringResource(R.string.fit_screen), style = MaterialTheme.typography.labelMedium)
                            }

                            // Video rotation button opening popup dialog
                            FilledTonalIconButton(
                                onClick = { showRotationDialog = true },
                                colors = tonalIconColors,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                    contentDescription = stringResource(R.string.rotate_right),
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            val currentClipForFraming = selectedClip ?: state.project.clips.firstOrNull()
                            if (currentClipForFraming?.let { it.zoomScale != 1.0f || it.panX != 0f || it.panY != 0f } == true) {
                                FilledTonalIconButton(
                                    onClick = {
                                        state.fitLocked = false
                                        state.framingLocked = false
                                        state.updateFraming(0f, 0f, 1.0f)
                                    },
                                    colors = tonalIconColors,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.RestartAlt,
                                        contentDescription = stringResource(R.string.reset_changes),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(VideoProjectAspectRatio.entries) { opt ->
                            VideoToolPillChip(
                                selected = state.project.aspectRatio == opt,
                                onClick = { state.setAspectRatio(opt) },
                                label = stringResource(opt.labelRes),
                            )
                        }
                    }
                }
            }

            VideoEditorTab.TEXT -> {
                val selectedText = state.project.textOverlays.find { it.id == state.project.selectedTextId }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selectedText != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = selectedText.text,
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = { state.textPanel = TextPanelRequest(selectedText.id) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.height(34.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.edit), style = MaterialTheme.typography.labelMedium)
                                }
                                FilledTonalIconButton(
                                    onClick = { state.removeTextOverlay(selectedText.id) },
                                    modifier = Modifier.size(34.dp),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = colors.errorContainer,
                                        contentColor = colors.onErrorContainer,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(17.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.rotate_overlay)}: ${selectedText.rotationDeg.roundToInt()}°",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                OverlayRotationPresets.forEach { deg ->
                                    VideoToolPillChip(
                                        selected = selectedText.rotationDeg.roundToInt() == deg.toInt(),
                                        onClick = {
                                            state.setTextRotation(selectedText.id, deg)
                                            state.endGesture()
                                        },
                                        label = "${deg.toInt()}°",
                                        tabular = true,
                                    )
                                }
                            }
                        }
                        Slider(
                            value = selectedText.rotationDeg.coerceIn(0f, 359f),
                            onValueChange = { state.setTextRotation(selectedText.id, it) },
                            onValueChangeFinished = { state.endGesture() },
                            valueRange = 0f..359f,
                            colors = sliderColors,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.scale_overlay)}: ${String.format(Locale.US, "%.1fx", selectedText.scale)}",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = colors.onSurface,
                            )
                            FilledTonalButton(
                                onClick = { state.textPanel = TextPanelRequest(null) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(34.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colors.surfaceContainerHigh,
                                    contentColor = colors.onSurface,
                                ),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.add_text), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Slider(
                            value = selectedText.scale.coerceIn(0.3f, 3f),
                            onValueChange = { newScale -> state.scaleTextOverlay(selectedText.id, newScale - selectedText.scale) },
                            onValueChangeFinished = { state.endGesture() },
                            valueRange = 0.3f..3f,
                            colors = sliderColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Button(
                            onClick = { state.textPanel = TextPanelRequest(null) },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.add_text))
                        }
                    }
                }
            }

            VideoEditorTab.STICKER -> {
                val selectedImage = state.project.imageOverlays.find { it.id == state.project.selectedImageId }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (selectedImage != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.add_sticker),
                                color = colors.onSurface,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = { onReplaceStickerClick(selectedImage.id) },
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    modifier = Modifier.height(34.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = colors.primaryContainer,
                                        contentColor = colors.onPrimaryContainer,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.change_image), style = MaterialTheme.typography.labelMedium)
                                }
                                FilledTonalIconButton(
                                    onClick = { state.removeImageOverlay(selectedImage.id) },
                                    modifier = Modifier.size(34.dp),
                                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                                        containerColor = colors.errorContainer,
                                        contentColor = colors.onErrorContainer,
                                    ),
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(17.dp))
                                }
                            }
                        }

                        // Rotation Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.rotate_overlay)}: ${selectedImage.rotationDeg.roundToInt()}°",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = accent,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                OverlayRotationPresets.forEach { deg ->
                                    VideoToolPillChip(
                                        selected = selectedImage.rotationDeg.roundToInt() == deg.toInt(),
                                        onClick = {
                                            state.setImageRotation(selectedImage.id, deg)
                                            state.endGesture()
                                        },
                                        label = "${deg.toInt()}°",
                                        tabular = true,
                                    )
                                }
                            }
                        }

                        Slider(
                            value = selectedImage.rotationDeg.coerceIn(0f, 359f),
                            onValueChange = { state.setImageRotation(selectedImage.id, it) },
                            onValueChangeFinished = { state.endGesture() },
                            valueRange = 0f..359f,
                            colors = sliderColors,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // Scale Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${stringResource(R.string.scale_overlay)}: ${String.format(Locale.US, "%.1fx", selectedImage.scale)}",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = colors.onSurface,
                            )
                            FilledTonalButton(
                                onClick = onAddStickerClick,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier.height(34.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = colors.surfaceContainerHigh,
                                    contentColor = colors.onSurface,
                                ),
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.add_sticker), style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Slider(
                            value = selectedImage.scale.coerceIn(0.3f, 5.0f),
                            onValueChange = { newScale ->
                                state.scaleImageOverlay(selectedImage.id, newScale - selectedImage.scale)
                            },
                            onValueChangeFinished = { state.endGesture() },
                            valueRange = 0.3f..5.0f,
                            colors = sliderColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Button(
                            onClick = onAddStickerClick,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.add_sticker))
                        }
                    }
                }
            }
        }

        // --- Scrollable Google Photos Pill Tool Tab Strip ---
        Surface(
            color = colors.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.TRIM_SPLIT || state.currentTab == VideoEditorTab.TIMELINE,
                    icon = Icons.Rounded.ContentCut,
                    label = stringResource(R.string.tab_trim),
                    onClick = { state.currentTab = VideoEditorTab.TRIM_SPLIT },
                )
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.SPEED,
                    icon = Icons.Rounded.Speed,
                    label = stringResource(R.string.speed),
                    onClick = { state.currentTab = VideoEditorTab.SPEED },
                )
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.AUDIO,
                    icon = Icons.Rounded.Audiotrack,
                    label = stringResource(R.string.audio_mixer),
                    onClick = { state.currentTab = VideoEditorTab.AUDIO },
                )
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.ADJUST,
                    icon = Icons.Rounded.Tune,
                    label = stringResource(R.string.adjust),
                    onClick = { state.currentTab = VideoEditorTab.ADJUST },
                )
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.ASPECT,
                    icon = Icons.Rounded.AspectRatio,
                    label = stringResource(R.string.aspect_ratio),
                    onClick = { state.currentTab = VideoEditorTab.ASPECT },
                )
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.TEXT,
                    icon = Icons.Rounded.TextFields,
                    label = stringResource(R.string.tab_text),
                    onClick = { state.currentTab = VideoEditorTab.TEXT },
                )
                VideoTabPill(
                    selected = state.currentTab == VideoEditorTab.STICKER,
                    icon = Icons.Rounded.Image,
                    label = stringResource(R.string.tab_stickers),
                    onClick = { state.currentTab = VideoEditorTab.STICKER },
                )
            }
        }
    }

    // Add Audio Source Chooser Dialog
    if (showAudioSourceDialog) {
        AlertDialog(
            onDismissRequest = { showAudioSourceDialog = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = colors.surfaceContainerHigh,
            icon = { DialogIconBadge(icon = Icons.Rounded.Audiotrack, highlighted = true) },
            title = { Text(stringResource(R.string.add_audio)) },
            text = {
                DialogCard {
                    DialogActionRow(
                        icon = Icons.Rounded.Audiotrack,
                        title = stringResource(R.string.select_audio_file),
                        highlighted = true,
                        onClick = {
                            showAudioSourceDialog = false
                            onAddAudioClick()
                        },
                    )
                    DialogCardDivider()
                    DialogActionRow(
                        icon = Icons.Rounded.VideoLibrary,
                        title = stringResource(R.string.extract_audio_from_video),
                        onClick = {
                            showAudioSourceDialog = false
                            onAddVideoAsAudioClick()
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAudioSourceDialog = false }) {
                    Text(stringResource(R.string.action_no))
                }
            },
        )
    }

    if (showRotationDialog) {
        val targetClip = selectedClip ?: state.project.clips.firstOrNull()
        if (targetClip != null) {
            AlertDialog(
                onDismissRequest = { showRotationDialog = false },
                shape = RoundedCornerShape(28.dp),
                containerColor = colors.surfaceContainerHigh,
                icon = { DialogIconBadge(icon = Icons.AutoMirrored.Rounded.RotateRight, highlighted = true) },
                title = { Text(stringResource(R.string.rotate_overlay)) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DialogCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Current angle display
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.ve_rotation_angle),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "${targetClip.rotation}°",
                                        style = MaterialTheme.typography.titleMedium.tabular(),
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primary,
                                    )
                                }

                                // Presets: -90°, +90°, 180°, 0°
                                Text(
                                    text = stringResource(R.string.ve_quick_options),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            val newRot = (targetClip.rotation - 90 + 360) % 360
                                            state.updateRotationFlip(newRot, targetClip.flipH, targetClip.flipV)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                    ) {
                                        Text("-90°", style = MaterialTheme.typography.labelMedium.tabular(), maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val newRot = (targetClip.rotation + 90) % 360
                                            state.updateRotationFlip(newRot, targetClip.flipH, targetClip.flipV)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                    ) {
                                        Text("+90°", style = MaterialTheme.typography.labelMedium.tabular(), maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val newRot = (targetClip.rotation + 180) % 360
                                            state.updateRotationFlip(newRot, targetClip.flipH, targetClip.flipV)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                    ) {
                                        Text("180°", style = MaterialTheme.typography.labelMedium.tabular(), maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            state.updateRotationFlip(0, targetClip.flipH, targetClip.flipV)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 6.dp),
                                    ) {
                                        Text("0°", style = MaterialTheme.typography.labelMedium.tabular(), maxLines = 1)
                                    }
                                }
                            }
                        }

                        DialogCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                // Custom angle slider (0°..359°)
                                Text(
                                    text = stringResource(R.string.ve_custom_angle),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Slider(
                                    value = targetClip.rotation.toFloat().coerceIn(0f, 359f),
                                    onValueChange = { newVal ->
                                        // One undo step per drag (recorded inside updateRotationFlip).
                                        val rounded = (newVal.roundToInt() % 360 + 360) % 360
                                        state.updateRotationFlip(rounded, targetClip.flipH, targetClip.flipV, recordUndo = false)
                                    },
                                    onValueChangeFinished = { state.endGesture() },
                                    valueRange = 0f..359f,
                                    colors = sliderColors,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                // Stepper buttons -1° / +1°
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            val newRot = (targetClip.rotation - 1 + 360) % 360
                                            state.updateRotationFlip(newRot, targetClip.flipH, targetClip.flipV)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "-1°", modifier = Modifier.size(18.dp))
                                    }

                                    Text(
                                        text = stringResource(R.string.ve_step_1deg),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )

                                    FilledTonalIconButton(
                                        onClick = {
                                            val newRot = (targetClip.rotation + 1) % 360
                                            state.updateRotationFlip(newRot, targetClip.flipH, targetClip.flipV)
                                        },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "+1°", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { showRotationDialog = false },
                        shape = CircleShape,
                    ) {
                        Text(stringResource(R.string.action_yes))
                    }
                },
            )
        }
    }
}

@Composable
private fun VideoTabPill(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.primaryContainer else colors.surfaceContainer,
        label = "VideoEditorTabBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        label = "VideoEditorTabFg",
    )
    Surface(
        onClick = onClick,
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
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun VideoToolPillChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modified: Boolean = false,
    tabular: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val baseStyle = MaterialTheme.typography.labelMedium
    FilterChip(
        selected = selected,
        onClick = onClick,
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
                if (modified) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.onPrimaryContainer else colors.primary),
                    )
                }
                Text(
                    text = label,
                    style = if (tabular) baseStyle.tabular() else baseStyle,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    )
}

private val PlayheadStepPresets = listOf(-1000L to "-1s", -100L to "-100ms", 100L to "+100ms", 1000L to "+1s")
private val SpeedPresets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)
private val OverlayRotationPresets = listOf(0f, 90f, 180f, 270f)
