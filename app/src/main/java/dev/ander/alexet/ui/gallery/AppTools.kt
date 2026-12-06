package dev.ander.alexet.ui.gallery

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import dev.ander.alexet.ui.components.DialogCard
import dev.ander.alexet.ui.components.DialogIconBadge
import dev.ander.alexet.ui.components.DialogMessageCard
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.tabular
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.ander.alexet.BuildConfig
import dev.ander.alexet.R
import dev.ander.alexet.data.AppSettings
import dev.ander.alexet.data.DuplicateFinder
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.integration.AppUpdates
import dev.ander.alexet.ui.components.MediaThumbnail
import kotlinx.coroutines.flow.StateFlow

/** The tools of Settings → App that live in the view model: duplicates and updates. */
@androidx.compose.runtime.Stable
class AppTools(
    val duplicates: StateFlow<GalleryViewModel.DuplicateScan>,
    val onFindDuplicates: () -> Unit,
    val onCancelDuplicates: () -> Unit,
    val onTrashDuplicates: (Set<Long>) -> Unit,
    val updates: StateFlow<AppUpdates.State>,
    val onCheckUpdates: (Boolean) -> Unit,
    val onCheckUpdatesNow: () -> Unit,
)

val LocalAppTools = staticCompositionLocalOf<AppTools?> { null }

/** "Find duplicates": the row and its page. */
@Composable
internal fun DuplicatesSettingsRow() {
    val tools = LocalAppTools.current ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsActionRow(
        title = stringResource(R.string.duplicates_title),
        modifier = Modifier.settingsSearchTarget(R.string.duplicates_title),
        body = stringResource(R.string.duplicates_body),
        icon = Icons.Rounded.ContentCopy,
        onClick = { open = true },
    )
    SettingsSubPage(open = open, onClose = { open = false }) { onBack ->
        DuplicatesPage(tools, onBack)
    }
}

/** "Check for updates" and "Check now". */
@Composable
internal fun UpdatesSettingsRows(settings: AppSettings) {
    val tools = LocalAppTools.current ?: return
    val state by tools.updates.collectAsStateWithLifecycle()
    SettingsSwitchRow(
        title = stringResource(R.string.check_updates_title),
        modifier = Modifier.settingsSearchTarget(R.string.check_updates_title),
        body = stringResource(R.string.check_updates_body),
        checked = settings.checkUpdates,
        onCheckedChange = tools.onCheckUpdates,
        icon = Icons.Rounded.Update,
    )
    SettingsItemDivider()
    SettingsActionRow(
        title = stringResource(R.string.check_updates_now),
        modifier = Modifier.settingsSearchTarget(R.string.check_updates_now),
        body = when (val s = state) {
            AppUpdates.State.Checking -> stringResource(R.string.update_status_checking)
            AppUpdates.State.UpToDate -> stringResource(R.string.update_status_up_to_date, BuildConfig.VERSION_NAME)
            is AppUpdates.State.Available -> stringResource(R.string.update_status_available, s.release.version)
            is AppUpdates.State.Downloading -> stringResource(R.string.update_downloading, (s.progress * 100).toInt())
            is AppUpdates.State.Failed -> stringResource(R.string.update_status_failed)
            AppUpdates.State.Idle -> stringResource(R.string.update_status_current, BuildConfig.VERSION_NAME)
        },
        icon = Icons.Rounded.SystemUpdate,
        onClick = tools.onCheckUpdatesNow,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DuplicatesPage(tools: AppTools, onBack: () -> Unit) {
    val scan by tools.duplicates.collectAsStateWithLifecycle()
    val lightMode = LocalLightMode.current
    Column(Modifier.fillMaxSize()) {
        PageBar(stringResource(R.string.duplicates_title), onBack)
        when (val s = scan) {
            GalleryViewModel.DuplicateScan.Idle -> DuplicatesIntro {
                Button(onClick = tools.onFindDuplicates, shape = CircleShape) {
                    Text(stringResource(R.string.duplicates_start))
                }
            }
            is GalleryViewModel.DuplicateScan.Running -> DuplicatesIntro {
                if (lightMode) {
                    LinearProgressIndicator(
                        progress = { s.progress },
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier.fillMaxWidth().height(6.dp),
                    )
                } else {
                    LinearWavyProgressIndicator(
                        progress = { s.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = stringResource(R.string.duplicates_running, (s.progress * 100).toInt()),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = tools.onCancelDuplicates, shape = CircleShape) {
                    Text(stringResource(R.string.cancel))
                }
            }
            is GalleryViewModel.DuplicateScan.Done -> DuplicatesResults(s, tools)
        }
    }
}

@Composable
private fun DuplicatesIntro(actions: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(AlexetDesignTokens.GroupOuterCorner),
            color = settingsCardColor(),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.duplicates_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                actions()
            }
        }
    }
}

@Composable
private fun DuplicatesResults(done: GalleryViewModel.DuplicateScan.Done, tools: AppTools) {
    // All but the best copy of each group are chosen for the trash; a tap changes that.
    var marked by remember(done.scanId) {
        mutableStateOf(done.groups.flatMap { g -> g.items.drop(1).map { it.id } }.toSet())
    }
    val items = remember(done) { done.groups.flatMap { it.items }.associateBy { it.id } }
    val chosen = marked.filter { it in items }
    val bytes = chosen.sumOf { items.getValue(it).sizeBytes }
    if (done.groups.isEmpty()) {
        DuplicatesIntro {
            Text(stringResource(R.string.duplicates_none), style = MaterialTheme.typography.titleMedium)
            if (!done.usedAi) {
                Text(
                    text = stringResource(R.string.duplicates_no_ai),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = tools.onFindDuplicates, shape = CircleShape) {
                Text(stringResource(R.string.duplicates_again))
            }
        }
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!done.usedAi) {
                item(key = "no_ai_note") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.duplicates_no_ai),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            items(done.groups, key = { group -> group.items.first().id }) { group ->
                DuplicateGroupCard(
                    group = group,
                    marked = marked,
                    onToggle = { id -> marked = if (id in marked) marked - id else marked + id },
                )
            }
        }
        // Sticky bottom tonal floating action bar
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.duplicates_summary,
                        done.groups.size,
                        chosen.size,
                        formatFileSize(bytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            val ids = chosen.toSet()
                            tools.onTrashDuplicates(ids)
                            marked = marked - ids
                        },
                        enabled = chosen.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.duplicates_trash, chosen.size),
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = tools.onFindDuplicates,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.duplicates_again),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateGroupCard(group: DuplicateFinder.Group, marked: Set<Long>, onToggle: (Long) -> Unit) {
    Surface(
        shape = RoundedCornerShape(AlexetDesignTokens.GroupOuterCorner),
        color = settingsCardColor(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(if (group.identical) R.string.duplicates_identical else R.string.duplicates_similar),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(group.items, key = { it.id }) { media ->
                    DuplicateTile(media = media, toTrash = media.id in marked, onClick = { onToggle(media.id) })
                }
            }
        }
    }
}

@Composable
private fun DuplicateTile(media: GalleryMedia, toTrash: Boolean, onClick: () -> Unit) {
    val danger = MaterialTheme.colorScheme.error
    val tileShape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .width(114.dp)
            .clip(tileShape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(114.dp)
                .clip(tileShape)
                .then(if (toTrash) Modifier.border(3.dp, danger, tileShape) else Modifier),
        ) {
            MediaThumbnail(media = media, modifier = Modifier.fillMaxSize(), shape = tileShape)
            if (toTrash) {
                Box(Modifier.fillMaxSize().background(danger.copy(alpha = 0.28f)))
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.duplicates_to_trash),
                    tint = MaterialTheme.colorScheme.onError,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(danger, CircleShape)
                        .padding(4.dp)
                        .size(16.dp),
                )
            } else {
                Text(
                    text = stringResource(R.string.duplicates_keep),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            text = media.bucketName,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = buildString {
                if (media.width > 0 && media.height > 0) append("${media.width}×${media.height} · ")
                append(formatFileSize(media.sizeBytes))
            },
            style = MaterialTheme.typography.labelSmall.tabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 4.dp),
        )
    }
}

/** A newer version was found: what changed, and its download with progress. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun UpdateCard(
    state: AppUpdates.State,
    onInstall: () -> Unit,
    onClose: () -> Unit,
) {
    val release = when (state) {
        is AppUpdates.State.Available -> state.release
        is AppUpdates.State.Downloading -> state.release
        is AppUpdates.State.Failed -> state.release
        else -> null
    } ?: return
    val context = LocalContext.current
    val downloading = state as? AppUpdates.State.Downloading
    val lightMode = LocalLightMode.current
    AlertDialog(
        onDismissRequest = { if (downloading == null) onClose() },
        shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { DialogIconBadge(icon = Icons.Rounded.SystemUpdate, highlighted = true) },
        title = {
            Text(
                text = stringResource(R.string.update_card_title, release.version),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DialogCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.update_card_installed, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (release.notes.isNotBlank()) {
                            Text(
                                text = release.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .heightIn(max = 300.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                }
                if (downloading != null) {
                    DialogCard(highlighted = true) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (lightMode) {
                                LinearProgressIndicator(
                                    progress = { downloading.progress },
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                )
                            } else {
                                LinearWavyProgressIndicator(
                                    progress = { downloading.progress },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Text(
                                text = stringResource(R.string.update_downloading, (downloading.progress * 100).toInt()),
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (state is AppUpdates.State.Failed) {
                    DialogMessageCard(
                        text = stringResource(R.string.update_failed),
                        isDestructive = true,
                        textColor = MaterialTheme.colorScheme.error,
                    )
                    if (release.pageUrl.startsWith("https://")) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.pageUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            shape = CircleShape,
                        ) { Text(stringResource(R.string.update_open_page)) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onInstall,
                enabled = downloading == null,
                shape = CircleShape,
            ) {
                Text(stringResource(R.string.update_install))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onClose,
                enabled = downloading == null,
                shape = CircleShape,
            ) {
                Text(stringResource(R.string.update_later))
            }
        },
    )
}
