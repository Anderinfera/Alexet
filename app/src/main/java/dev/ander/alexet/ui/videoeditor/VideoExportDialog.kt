package dev.ander.alexet.ui.videoeditor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ander.alexet.R
import dev.ander.alexet.data.videoeditor.ExportFormat
import dev.ander.alexet.data.videoeditor.ExportResolution
import dev.ander.alexet.data.videoeditor.VideoExportConfig
import dev.ander.alexet.data.videoeditor.VideoExportEngine
import dev.ander.alexet.data.videoeditor.VideoProjectState
import dev.ander.alexet.ui.components.DialogCard
import dev.ander.alexet.ui.components.DialogIconBadge
import dev.ander.alexet.ui.gallery.formatFileSize
import dev.ander.alexet.ui.theme.tabular

@Composable
fun VideoExportDialog(
    initialConfig: VideoExportConfig,
    project: VideoProjectState,
    onConfirm: (VideoExportConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var config by remember { mutableStateOf(initialConfig.forFormat(initialConfig.format)) }
    val estimatedBytes = remember(config, project) { VideoExportEngine.estimatedSizeBytes(project, config) }
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.surfaceContainerHigh,
        icon = { DialogIconBadge(icon = Icons.Rounded.Tune, highlighted = true) },
        title = {
            Text(stringResource(R.string.export_settings), style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. Format Selection
                DialogCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.format),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ExportFormat.entries) { fmt ->
                                val selected = config.format == fmt
                                FilterChip(
                                    selected = selected,
                                    onClick = { config = config.forFormat(fmt) },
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
                                    label = { Text(fmt.name, style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                    }
                }

                // 2. Resolution Selection
                if (config.format != ExportFormat.AUDIO_ONLY) {
                    DialogCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.resolution),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(resolutionsFor(config.format)) { res ->
                                    val selected = config.resolution == res
                                    FilterChip(
                                        selected = selected,
                                        onClick = { config = config.copy(resolution = res) },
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
                                        label = { Text(res.label, style = MaterialTheme.typography.labelMedium.tabular()) },
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Quality & Compression Slider
                if (config.format != ExportFormat.GIF) {
                    DialogCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.quality),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${config.qualityPercent}%",
                                    style = MaterialTheme.typography.titleMedium.tabular(),
                                    color = colors.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Slider(
                                value = config.qualityPercent.toFloat(),
                                onValueChange = { config = config.copy(qualityPercent = kotlin.math.round(it).toInt()) },
                                valueRange = 10f..100f,
                                steps = 17, // 5% increments
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.primary,
                                    activeTrackColor = colors.primary,
                                    inactiveTrackColor = colors.surfaceContainerHighest,
                                ),
                            )
                            if (estimatedBytes != null) {
                                Text(
                                    text = stringResource(
                                        R.string.export_estimated_size,
                                        formatFileSize(estimatedBytes),
                                    ),
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(config) },
                shape = CircleShape,
            ) {
                Text(stringResource(R.string.export))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_no))
            }
        },
    )
}

/** GIF stops at 1080p: a 4K GIF is hundreds of MB and takes very long to make. */
private fun resolutionsFor(format: ExportFormat): List<ExportResolution> =
    if (format == ExportFormat.GIF) ExportResolution.entries.filter { it != ExportResolution.RES_4K }
    else ExportResolution.entries

private fun VideoExportConfig.forFormat(format: ExportFormat): VideoExportConfig = copy(
    format = format,
    resolution = if (resolution in resolutionsFor(format)) resolution else ExportResolution.RES_1080P,
)
