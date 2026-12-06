package dev.ander.alexet.ui.gallery

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.ander.alexet.R
import dev.ander.alexet.data.AppBackgroundConfig
import dev.ander.alexet.data.BackgroundTarget
import dev.ander.alexet.data.PaneBackground
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular
import kotlin.math.roundToInt

/** What the background settings do; given by the gallery to the settings screen. */
internal class BackgroundSettingsUi(
    val onUpdate: (BackgroundTarget, (PaneBackground) -> PaneBackground) -> Unit,
    val onPickImage: (BackgroundTarget, Uri) -> Unit,
    val onRemoveImage: (BackgroundTarget) -> Unit,
)

/** Null where no gallery gives it (the row is then not shown). */
internal val LocalBackgroundSettings = staticCompositionLocalOf<BackgroundSettingsUi?> { null }

/** "Folders: picture · Files: color". */
@Composable
internal fun backgroundSummary(config: AppBackgroundConfig): String {
    fun kind(background: PaneBackground) = if (background.isSet) R.string.background_kind_picture else R.string.background_kind_color
    return stringResource(
        R.string.background_summary,
        stringResource(kind(config.folders)),
        stringResource(kind(config.content)),
    )
}

/** Pictures behind the folders and behind the files, each with its blur and darkening. */
@Composable
internal fun BackgroundSettingsPage(config: AppBackgroundConfig, ui: BackgroundSettingsUi, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        PageBar(stringResource(R.string.background_title), onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                stringResource(R.string.background_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            BackgroundTargetSection(BackgroundTarget.FOLDERS, config.folders, ui)
            BackgroundTargetSection(BackgroundTarget.CONTENT, config.content, ui)
            Spacer(Modifier.height(16.dp))
        }
    }
}

private val PreviewWidth: Dp = 104.dp
private const val PreviewRatio = 9f / 19.5f

@Composable
private fun BackgroundTargetSection(target: BackgroundTarget, background: PaneBackground, ui: BackgroundSettingsUi) {
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { ui.onPickImage(target, it) }
    }
    // Moved freely on the preview; saved when the finger lifts (the gallery's picture is made once).
    var blur by remember(target, background.blur) { mutableIntStateOf(background.blur) }
    var dim by remember(target, background.dim) { mutableIntStateOf(background.dim) }
    val folders = target == BackgroundTarget.FOLDERS

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (folders) R.string.background_folders else R.string.background_content),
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BackgroundPreview(
                        background = background.copy(blur = blur, dim = dim),
                        folders = folders,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(if (background.isSet) R.string.hidden_cover_change_image else R.string.hidden_cover_pick_image),
                                modifier = Modifier.padding(start = 8.dp),
                            )
                        }
                        if (background.isSet) {
                            FilledTonalButton(
                                onClick = { ui.onRemoveImage(target) },
                                shape = CircleShape,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.background_remove), modifier = Modifier.padding(start = 8.dp))
                            }
                        } else {
                            Text(
                                stringResource(R.string.background_none),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
                PercentSlider(
                    label = stringResource(R.string.background_blur),
                    value = blur,
                    max = PaneBackground.MAX_BLUR,
                    enabled = background.isSet,
                    onChange = { blur = it },
                    onDone = { ui.onUpdate(target) { it.copy(blur = blur) } },
                )
                PercentSlider(
                    label = stringResource(R.string.background_dim),
                    value = dim,
                    max = PaneBackground.MAX_DIM,
                    enabled = background.isSet,
                    onChange = { dim = it },
                    onDone = { ui.onUpdate(target) { it.copy(dim = dim) } },
                )
            }
        }
    }
}

/** A small screen: the picture as the gallery shows it, under a few made-up tiles. */
@Composable
private fun BackgroundPreview(background: PaneBackground, folders: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    val neededPx = with(LocalDensity.current) { (PreviewWidth / PreviewRatio).roundToPx() }
    Box(
        Modifier
            .width(PreviewWidth)
            .aspectRatio(PreviewRatio)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(2.dp)
            .clip(RoundedCornerShape(14.dp))
            // The plain color the pane has without a picture.
            .background(if (folders) Color.Black else MaterialTheme.colorScheme.surfaceContainer),
    ) {
        PaneBackdrop(background, Modifier.fillMaxSize(), neededPx = neededPx)
        val tileColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f)
        val columns = if (folders) 2 else 3
        val gap = if (folders) 6.dp else 2.dp
        Column(Modifier.padding(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            repeat(if (folders) 2 else 3) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(columns) {
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(if (folders) 6.dp else 2.dp))
                                .background(tileColor),
                        ) {
                            if (folders) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .background(Color.Black.copy(alpha = 0.45f)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PercentSlider(label: String, value: Int, max: Int, enabled: Boolean, onChange: (Int) -> Unit, onDone: () -> Unit) {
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
                "$value%",
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            )
        }
        Slider(
            value = value.coerceIn(0, max).toFloat(),
            onValueChange = { v -> v.roundToInt().takeIf { it != value }?.let(onChange) },
            onValueChangeFinished = onDone,
            valueRange = 0f..max.toFloat(),
            enabled = enabled,
        )
    }
}
