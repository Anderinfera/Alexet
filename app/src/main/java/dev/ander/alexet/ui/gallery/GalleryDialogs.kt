package dev.ander.alexet.ui.gallery

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.shape.CircleShape
import dev.ander.alexet.ui.components.LocalLightMode
import dev.ander.alexet.ui.components.AnimatedVisibility
import dev.ander.alexet.ui.components.DialogActionRow
import dev.ander.alexet.ui.components.DialogCard
import dev.ander.alexet.ui.components.DialogCardDivider
import dev.ander.alexet.ui.components.DialogCheckRow
import dev.ander.alexet.ui.components.DialogIconBadge
import dev.ander.alexet.ui.components.DialogRadioRow
import androidx.compose.animation.core.Spring
import dev.ander.alexet.ui.components.deferredAnimateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.ander.alexet.R
import dev.ander.alexet.data.Album
import dev.ander.alexet.data.GalleryMedia
import dev.ander.alexet.data.RenameRequest
import dev.ander.alexet.data.SortField
import dev.ander.alexet.data.SortOrder
import dev.ander.alexet.data.SortSpec
import dev.ander.alexet.ui.theme.AlexetDesignTokens

enum class AlbumPickMode { COPY, MOVE, RESTORE, EXTRACT }

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "kB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt().coerceIn(0, units.size - 1)
    val formatted = String.format(java.util.Locale.getDefault(), "%.1f", bytes / Math.pow(1024.0, digitGroups.toDouble()))
    return "$formatted ${units[digitGroups]}"
}

@Composable
fun DeleteConfirmDialog(
    itemName: String? = null,
    itemSize: Long? = null,
    count: Int = 1,
    inTrash: Boolean = false,
    onConfirm: (dontAskAgainSession: Boolean, skipTrash: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var dontAskSession by remember { mutableStateOf(false) }
    var skipTrash by remember { mutableStateOf(false) }

    val titleText = when {
        inTrash -> {
            if (!itemName.isNullOrBlank()) {
                stringResource(R.string.delete_permanently_confirm_single, itemName)
            } else {
                stringResource(R.string.delete_permanently_confirm_multiple, count)
            }
        }
        !itemName.isNullOrBlank() && itemSize != null -> {
            stringResource(R.string.move_to_trash_confirm_single, itemName, formatFileSize(itemSize))
        }
        !itemName.isNullOrBlank() -> {
            stringResource(R.string.move_to_trash_confirm_single, itemName, "")
        }
        else -> {
            stringResource(R.string.move_to_trash_confirm_multiple, count)
        }
    }

    val isDestructive = inTrash || skipTrash
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            DialogIconBadge(
                icon = if (inTrash) Icons.Rounded.DeleteForever else Icons.Rounded.DeleteOutline,
                isDestructive = isDestructive,
                highlighted = !isDestructive,
            )
        },
        title = {
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = if (!inTrash) {
            {
                DialogCard {
                    DialogCheckRow(
                        checked = dontAskSession,
                        title = stringResource(R.string.dont_ask_again_session),
                        onCheckedChange = { dontAskSession = it },
                    )
                    DialogCardDivider()
                    DialogCheckRow(
                        checked = skipTrash,
                        title = stringResource(R.string.skip_trash_delete_direct),
                        onCheckedChange = { skipTrash = it },
                    )
                }
            }
        } else null,
        confirmButton = {
            Button(
                onClick = { onConfirm(dontAskSession, skipTrash) },
                shape = CircleShape,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
            ) {
                Text(text = stringResource(R.string.action_yes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text(stringResource(R.string.action_no))
            }
        },
    )
}

internal fun stripFileExtensionForRename(name: String): String {
    val dot = name.lastIndexOf('.')
    return if (dot > 0) name.substring(0, dot) else name
}

internal fun coerceRenameSimpleMode(simpleMode: Int, canSwap: Boolean, canReverseOrder: Boolean): Int = when {
    simpleMode == 3 && !canSwap -> 2
    simpleMode == 4 && !canReverseOrder -> 2
    else -> simpleMode
}

internal fun canConfirmRename(
    selectedTab: Int,
    simpleMode: Int,
    selectionCount: Int,
    simpleText: String,
    replaceFindText: String,
    replaceNewText: String,
    canSwap: Boolean,
    canReverseOrder: Boolean,
): Boolean = if (selectedTab == 0) {
    when (coerceRenameSimpleMode(simpleMode, canSwap, canReverseOrder)) {
        0, 1 -> simpleText.isNotEmpty()
        2 -> if (selectionCount == 1) {
            replaceNewText.isNotBlank()
        } else {
            replaceFindText.isNotEmpty() || replaceNewText.isNotBlank()
        }
        3 -> canSwap
        4 -> canReverseOrder
        else -> false
    }
} else {
    true
}

@Composable
fun RenameDialog(
    onConfirm: (RenameRequest) -> Unit,
    onDismiss: () -> Unit,
    selectionCount: Int = 1,
    /** Name of the one selected file: "Zamień nazwę" starts with it (the extension stays as it is). */
    initialName: String? = null,
) {
    // Saved: after a process restart the dialog comes back with what was typed.
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var simpleMode by rememberSaveable { mutableStateOf(2) } // 0: Append, 1: Prepend, 2: Replace, 3: Swap, 4: ReverseOrder
    var simpleText by rememberSaveable { mutableStateOf("") }
    var replaceFindText by rememberSaveable { mutableStateOf("") }
    var replaceNewText by rememberSaveable {
        mutableStateOf(initialName?.let(::stripFileExtensionForRename).orEmpty())
    }
    var patternText by rememberSaveable { mutableStateOf("") }
    val canSwap = selectionCount == 2
    val canReverseOrder = selectionCount >= 2
    val effectiveSimpleMode = coerceRenameSimpleMode(simpleMode, canSwap, canReverseOrder)
    LaunchedEffect(effectiveSimpleMode) {
        if (simpleMode != effectiveSimpleMode) simpleMode = effectiveSimpleMode
    }
    val canConfirm = canConfirmRename(
        selectedTab = selectedTab,
        simpleMode = effectiveSimpleMode,
        selectionCount = selectionCount,
        simpleText = simpleText,
        replaceFindText = replaceFindText,
        replaceNewText = replaceNewText,
        canSwap = canSwap,
        canReverseOrder = canReverseOrder,
    )

    val fieldShape = RoundedCornerShape(14.dp)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DialogIconBadge(
                        icon = Icons.Rounded.Edit,
                        highlighted = true,
                    )
                    Text(
                        text = stringResource(R.string.rename),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(Modifier.height(16.dp))

                // M3 Expressive pill segmented tab switcher with ripple
                SettingsSegmentedRow(
                    options = listOf(
                        0 to stringResource(R.string.rename_simple_tab),
                        1 to stringResource(R.string.rename_pattern_tab),
                    ),
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                )

                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (selectedTab == 0) {
                        // Simple rename text fields depending on mode
                        if (effectiveSimpleMode == 0 || effectiveSimpleMode == 1) {
                            OutlinedTextField(
                                value = simpleText,
                                onValueChange = { simpleText = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.rename_string_to_add),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    )
                                },
                                singleLine = true,
                                shape = fieldShape,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(14.dp))
                        } else if (effectiveSimpleMode == 2) {
                            if (selectionCount > 1) {
                                OutlinedTextField(
                                    value = replaceFindText,
                                    onValueChange = { replaceFindText = it },
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.rename_find_text),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        )
                                    },
                                    singleLine = true,
                                    shape = fieldShape,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            OutlinedTextField(
                                value = replaceNewText,
                                onValueChange = { replaceNewText = it },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.rename_replace_text),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    )
                                },
                                singleLine = true,
                                shape = fieldShape,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(14.dp))
                        }

                        DialogCard {
                            DialogRadioRow(
                                selected = effectiveSimpleMode == 2,
                                title = stringResource(R.string.rename_replace),
                                subtitle = stringResource(R.string.rename_replace_hint),
                                onClick = { simpleMode = 2 },
                            )
                            DialogCardDivider()
                            DialogRadioRow(
                                selected = effectiveSimpleMode == 0,
                                title = stringResource(R.string.rename_append),
                                subtitle = stringResource(R.string.rename_append_hint),
                                onClick = { simpleMode = 0 },
                            )
                            DialogCardDivider()
                            DialogRadioRow(
                                selected = effectiveSimpleMode == 1,
                                title = stringResource(R.string.rename_prepend),
                                subtitle = stringResource(R.string.rename_prepend_hint),
                                onClick = { simpleMode = 1 },
                            )
                            if (canSwap) {
                                DialogCardDivider()
                                DialogRadioRow(
                                    selected = effectiveSimpleMode == 3,
                                    title = stringResource(R.string.rename_swap),
                                    onClick = { simpleMode = 3 },
                                )
                            }
                            if (canReverseOrder) {
                                DialogCardDivider()
                                DialogRadioRow(
                                    selected = effectiveSimpleMode == 4,
                                    title = stringResource(R.string.rename_reverse_order),
                                    subtitle = stringResource(R.string.rename_reverse_order_hint),
                                    onClick = { simpleMode = 4 },
                                )
                            }
                        }
                    } else {
                        // Pattern rename
                        OutlinedTextField(
                            value = patternText,
                            onValueChange = { patternText = it },
                            placeholder = {
                                Text(
                                    text = "IMG_%Y%M%D_%h%m%s.jpg",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            },
                            singleLine = true,
                            shape = fieldShape,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(14.dp))

                        DialogCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(stringResource(R.string.rename_pattern_legend_y), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.rename_pattern_legend_m_cap), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.rename_pattern_legend_d), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.rename_pattern_legend_h), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.rename_pattern_legend_m), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.rename_pattern_legend_s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(stringResource(R.string.rename_pattern_legend_i), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Bottom actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, shape = CircleShape) {
                        Text(text = stringResource(R.string.cancel))
                    }
                    Button(
                        enabled = canConfirm,
                        shape = CircleShape,
                        onClick = {
                            if (selectedTab == 0) {
                                when (effectiveSimpleMode) {
                                    0 -> {
                                        if (simpleText.isNotEmpty()) onConfirm(RenameRequest.Simple(text = simpleText, isAppend = true))
                                    }
                                    1 -> {
                                        if (simpleText.isNotEmpty()) onConfirm(RenameRequest.Simple(text = simpleText, isAppend = false))
                                    }
                                    2 -> {
                                        if (selectionCount == 1) {
                                            if (replaceNewText.isNotBlank()) onConfirm(RenameRequest.SetBase(newBase = replaceNewText.trim()))
                                        } else {
                                            if (replaceFindText.isNotEmpty()) {
                                                onConfirm(RenameRequest.Replace(findText = replaceFindText, replaceText = replaceNewText))
                                            } else if (replaceNewText.isNotBlank()) {
                                                onConfirm(RenameRequest.SetBase(newBase = replaceNewText.trim()))
                                            }
                                        }
                                    }
                                    3 -> {
                                        if (canSwap) onConfirm(RenameRequest.Swap)
                                    }
                                    4 -> {
                                        if (canReverseOrder) onConfirm(RenameRequest.ReverseOrder)
                                    }
                                }
                            } else {
                                val finalPattern = patternText.trim().ifEmpty { "IMG_%Y%M%D_%h%m%s" }
                                onConfirm(RenameRequest.Pattern(pattern = finalPattern))
                            }
                        },
                    ) {
                        Text(text = stringResource(R.string.action_ok))
                    }
                }
            }
        }
    }
}

@Composable
fun RenameFolderDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    /** For a new folder: its own title, button and a line under the name; the given name is accepted as is. */
    title: String? = null,
    confirmLabel: String? = null,
    note: String? = null,
) {
    var textValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(
            TextFieldValue(
                text = currentName,
                selection = TextRange(0, currentName.length),
            )
        )
    }
    val focusRequester = remember { FocusRequester() }
    val trimmed = textValue.text.trim()
    val isValid = trimmed.isNotEmpty() &&
        (trimmed != currentName || title != null) &&
        trimmed != "." && trimmed != ".." &&
        !trimmed.contains('/') &&
        !trimmed.contains('\\') &&
        !trimmed.contains(':') &&
        !trimmed.contains('*') &&
        !trimmed.contains('?') &&
        !trimmed.contains('"') &&
        !trimmed.contains('<') &&
        !trimmed.contains('>') &&
        !trimmed.contains('|')

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DialogIconBadge(
                        icon = if (title != null) Icons.Rounded.CreateNewFolder else Icons.Rounded.Edit,
                        highlighted = true,
                    )
                    Text(
                        text = title ?: stringResource(R.string.rename_folder_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(16.dp))
                DialogCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = textValue,
                            onValueChange = { textValue = it },
                            label = { Text(stringResource(R.string.folder_name)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                        if (note != null) {
                            Text(
                                text = note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, shape = CircleShape) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = { if (isValid) onConfirm(trimmed) },
                        enabled = isValid,
                        shape = CircleShape,
                    ) {
                        Text(confirmLabel ?: stringResource(R.string.rename))
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumPickerDialog(
    albums: List<Album>,
    allAlbums: List<Album>,
    hiddenAlbumIds: Set<Long>,
    showingHidden: Boolean,
    showHiddenToggle: Boolean = true,
    onPick: (Long) -> Unit,
    onOtherFolder: () -> Unit,
    onRevealHidden: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    /** A "New folder" button: the files go into a folder made for them. */
    onNewFolder: (() -> Unit)? = null,
) {
    var showHidden by remember { mutableStateOf(showingHidden) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val displayed = remember(showHidden, allAlbums, albums) {
        (if (showHidden) allAlbums else albums).distinctBy { it.id }
    }
    LaunchedEffect(displayed) {
        if (selectedId != null && displayed.none { it.id == selectedId }) {
            selectedId = null
        }
    }
    val validSelection = selectedId?.takeIf { id -> displayed.any { it.id == id } }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {},
                ),
            shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.choose_destination),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (showHiddenToggle) {
                        FilledTonalIconButton(
                            onClick = {
                                val next = !showHidden
                                showHidden = next
                                if (!next && selectedId != null && albums.none { it.id == selectedId }) {
                                    selectedId = null
                                }
                                onRevealHidden(next)
                            },
                            colors = if (showHidden) {
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                IconButtonDefaults.filledTonalIconButtonColors()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = stringResource(R.string.picker_show_hidden),
                            )
                        }
                    }
                }
                // Dedicated tonal pill action strip cleanly separated from Cancel / OK
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onOtherFolder,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.other_folder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (onNewFolder != null) {
                        FilledTonalButton(
                            onClick = onNewFolder,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.new_folder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val tileShape = RoundedCornerShape(AlexetDesignTokens.FolderCardCorner)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(AlexetDesignTokens.FolderGridGap),
                        verticalArrangement = Arrangement.spacedBy(AlexetDesignTokens.FolderGridGap),
                    ) {
                        items(displayed, key = { it.id }) { album ->
                            val isSelected = album.id == selectedId
                            val itemScale by deferredAnimateFloatAsState(
                                targetValue = if (isSelected) 0.93f else 1f,
                                restingValue = 1f,
                                animationSpec = spring(
                                    stiffness = Spring.StiffnessMediumLow,
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                ),
                                label = "albumPickerDialogTileScale",
                            )
                            Box(
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .then(if (LocalLightMode.current) Modifier else Modifier.animateItem())
                                    .graphicsLayer {
                                        scaleX = itemScale
                                        scaleY = itemScale
                                    }
                                    .clip(tileShape)
                                    .clickable { selectedId = if (isSelected) null else album.id },
                            ) {
                                FolderCover(
                                    album = album,
                                    stamped = isSelected,
                                    hidden = album.isHidden || album.id in hiddenAlbumIds,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss, shape = CircleShape) {
                        Text(stringResource(R.string.cancel))
                    }
                    Button(
                        onClick = { validSelection?.let(onPick) },
                        enabled = validSelection != null,
                        shape = CircleShape,
                    ) {
                        Text(stringResource(R.string.action_ok))
                    }
                }
            }
        }
        }
    }
}

@Composable
fun SortDialog(
    sortSpec: SortSpec,
    folderSortOnly: Boolean,
    hasContentOrder: Boolean = false,
    onApply: (SortSpec, Boolean, Boolean) -> Unit,
    onStripPriority: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onActionCompleted: () -> Unit = onDismiss,
) {
    var draft by remember { mutableStateOf(sortSpec) }
    var draftOnly by remember { mutableStateOf(folderSortOnly) }
    var forceSort by remember { mutableStateOf(false) }
    var showingExtras by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {
            if (showingExtras) showingExtras = false else onDismiss()
        },
        shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = if (!showingExtras) {
            { DialogIconBadge(icon = Icons.Rounded.SwapVert, highlighted = true) }
        } else null,
        title = {
            if (!showingExtras) {
                Text(
                    text = stringResource(R.string.sort_by),
                    style = MaterialTheme.typography.headlineSmall,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showingExtras = false }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.sort_extras),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!showingExtras) {
                    DialogCard {
                        SortField.entries.forEachIndexed { index, field ->
                            if (index > 0) DialogCardDivider()
                            DialogRadioRow(
                                selected = draft.field == field,
                                title = stringResource(sortFieldLabel(field)),
                                icon = sortFieldIcon(field),
                                onClick = { draft = draft.copy(field = field) },
                            )
                        }
                    }

                    if (draft.field != SortField.RANDOM) {
                        SettingsSegmentedRow(
                            options = listOf(
                                SortOrder.ASCENDING to stringResource(R.string.sort_asc),
                                SortOrder.DESCENDING to stringResource(R.string.sort_desc),
                            ),
                            selected = draft.order,
                            onSelect = { draft = draft.copy(order = it) },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        )
                    }

                    DialogCard(highlighted = draftOnly) {
                        DialogCheckRow(
                            checked = draftOnly,
                            title = stringResource(R.string.sort_only_this_folder),
                            description = stringResource(R.string.sort_grouping_hint),
                            onCheckedChange = { draftOnly = it },
                        )
                    }
                } else {
                    DialogCard(highlighted = forceSort) {
                        DialogCheckRow(
                            checked = forceSort,
                            title = stringResource(R.string.sort_force),
                            description = stringResource(
                                if (hasContentOrder) R.string.sort_force_hint_active else R.string.sort_force_hint,
                            ),
                            onCheckedChange = { forceSort = it },
                        )
                    }

                    if (onStripPriority != null) {
                        DialogCard {
                            DialogActionRow(
                                icon = Icons.Rounded.CleaningServices,
                                title = stringResource(R.string.strip_priority_title),
                                subtitle = stringResource(R.string.strip_priority_desc),
                                highlighted = true,
                                onClick = {
                                    onStripPriority()
                                    onActionCompleted()
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    TextButton(
                        onClick = { showingExtras = !showingExtras },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(if (!showingExtras) R.string.sort_extras else R.string.back),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cancel),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Button(
                        onClick = {
                            onApply(draft, draftOnly, forceSort)
                            onActionCompleted()
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_ok),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        },
        dismissButton = null,
    )
}

private fun sortFieldIcon(field: SortField) = when (field) {
    SortField.NAME -> Icons.Rounded.SortByAlpha
    SortField.PATH -> Icons.Rounded.Folder
    SortField.SIZE -> Icons.Rounded.DataUsage
    SortField.DATE_MODIFIED -> Icons.Rounded.Schedule
    SortField.DATE_TAKEN -> Icons.Rounded.CalendarToday
    SortField.RANDOM -> Icons.Rounded.Shuffle
}

fun sortFieldLabel(field: SortField): Int = when (field) {
    SortField.NAME -> R.string.sort_name
    SortField.PATH -> R.string.sort_path
    SortField.SIZE -> R.string.sort_size
    SortField.DATE_MODIFIED -> R.string.sort_modified
    SortField.DATE_TAKEN -> R.string.sort_taken
    SortField.RANDOM -> R.string.sort_random
}

@Composable
fun SetAsDialog(
    media: GalleryMedia,
    onSetWallpaperHome: () -> Unit,
    onSetWallpaperLock: () -> Unit,
    onSetWallpaperBoth: () -> Unit,
    onSetContact: () -> Unit,
    onSetSystem: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { DialogIconBadge(icon = Icons.Rounded.Wallpaper, highlighted = true) },
        title = {
            Text(
                text = stringResource(R.string.set_as_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DialogCard {
                    DialogActionRow(
                        icon = Icons.Rounded.Wallpaper,
                        title = stringResource(R.string.wallpaper_home),
                        onClick = {
                            onSetWallpaperHome()
                            onDismiss()
                        },
                    )
                    DialogCardDivider()
                    DialogActionRow(
                        icon = Icons.Rounded.Lock,
                        title = stringResource(R.string.wallpaper_lock),
                        onClick = {
                            onSetWallpaperLock()
                            onDismiss()
                        },
                    )
                    DialogCardDivider()
                    DialogActionRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        title = stringResource(R.string.wallpaper_both),
                        onClick = {
                            onSetWallpaperBoth()
                            onDismiss()
                        },
                    )
                }
                DialogCard {
                    DialogActionRow(
                        icon = Icons.Rounded.AccountCircle,
                        title = stringResource(R.string.set_as_contact),
                        onClick = {
                            onSetContact()
                            onDismiss()
                        },
                    )
                    DialogCardDivider()
                    DialogActionRow(
                        icon = Icons.Rounded.Settings,
                        title = stringResource(R.string.set_as_system),
                        onClick = {
                            onSetSystem()
                            onDismiss()
                        },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
fun SetPrivateFolderDialog(
    folderName: String,
    onDismiss: () -> Unit,
    onConfirm: (password: String, hint: String?, backupPassword: String?) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var hasBackupPassword by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var repeatBackupPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val passwordFocus = remember { FocusRequester() }
    val repeatFocus = remember { FocusRequester() }
    val hintFocus = remember { FocusRequester() }
    val backupFocus = remember { FocusRequester() }
    val repeatBackupFocus = remember { FocusRequester() }

    val passMismatchMsg = stringResource(R.string.passwords_do_not_match)
    val passEmptyMsg = stringResource(R.string.password_cannot_be_empty)
    val backupEmptyMsg = stringResource(R.string.backup_password_cannot_be_empty)
    val backupMismatchMsg = stringResource(R.string.backup_passwords_do_not_match)

    LaunchedEffect(Unit) {
        passwordFocus.requestFocus()
    }

    fun confirm() {
        when {
            password.isBlank() -> errorText = passEmptyMsg
            password != repeatPassword -> errorText = passMismatchMsg
            hasBackupPassword && backupPassword.isBlank() -> errorText = backupEmptyMsg
            hasBackupPassword && backupPassword != repeatBackupPassword -> errorText = backupMismatchMsg
            else -> onConfirm(
                password.trim(),
                hint.trim().takeIf { it.isNotBlank() },
                if (hasBackupPassword) backupPassword.trim() else null,
            )
        }
    }

    val fieldShape = RoundedCornerShape(14.dp)

    // A full-window dialog laid out above the keyboard: an AlertDialog stays centred on the whole
    // screen, so the keyboard covered its buttons.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onDismiss,
                )
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {},
                    ),
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DialogIconBadge(
                            icon = Icons.Rounded.Lock,
                            highlighted = true,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.set_private_dialog_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = folderName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DialogCard {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        errorText = null
                                    },
                                    label = { Text(stringResource(R.string.password_label)) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { repeatFocus.requestFocus() }),
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = null,
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus),
                                )

                                OutlinedTextField(
                                    value = repeatPassword,
                                    onValueChange = {
                                        repeatPassword = it
                                        errorText = null
                                    },
                                    label = { Text(stringResource(R.string.repeat_password_label)) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    keyboardActions = KeyboardActions(onNext = { hintFocus.requestFocus() }),
                                    modifier = Modifier.fillMaxWidth().focusRequester(repeatFocus),
                                )

                                OutlinedTextField(
                                    value = hint,
                                    onValueChange = { hint = it },
                                    label = { Text(stringResource(R.string.password_hint_label)) },
                                    singleLine = true,
                                    shape = fieldShape,
                                    keyboardOptions = KeyboardOptions(imeAction = if (hasBackupPassword) ImeAction.Next else ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onNext = { if (hasBackupPassword) backupFocus.requestFocus() },
                                        onDone = { if (!hasBackupPassword) confirm() },
                                    ),
                                    modifier = Modifier.fillMaxWidth().focusRequester(hintFocus),
                                )
                            }
                        }

                        DialogCard(highlighted = hasBackupPassword) {
                            DialogCheckRow(
                                checked = hasBackupPassword,
                                title = stringResource(R.string.add_backup_password),
                                onCheckedChange = { hasBackupPassword = it },
                            )
                            AnimatedVisibility(visible = hasBackupPassword) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedTextField(
                                        value = backupPassword,
                                        onValueChange = {
                                            backupPassword = it
                                            errorText = null
                                        },
                                        label = { Text(stringResource(R.string.backup_password_label)) },
                                        singleLine = true,
                                        shape = fieldShape,
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        keyboardActions = KeyboardActions(onNext = { repeatBackupFocus.requestFocus() }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(backupFocus),
                                    )
                                    OutlinedTextField(
                                        value = repeatBackupPassword,
                                        onValueChange = {
                                            repeatBackupPassword = it
                                            errorText = null
                                        },
                                        label = { Text(stringResource(R.string.repeat_backup_password_label)) },
                                        singleLine = true,
                                        shape = fieldShape,
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = { confirm() }),
                                        modifier = Modifier.fillMaxWidth().focusRequester(repeatBackupFocus),
                                    )
                                }
                            }
                        }

                        if (errorText != null) {
                            Text(
                                text = errorText.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onDismiss, shape = CircleShape) {
                            Text(stringResource(R.string.cancel))
                        }
                        Button(onClick = { confirm() }, shape = CircleShape) {
                            Text(stringResource(R.string.encrypt_and_hide))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DecryptFolderDialog(
    folderName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(AlexetDesignTokens.DialogCorner),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { DialogIconBadge(icon = Icons.Rounded.LockOpen, highlighted = true) },
        title = {
            Text(
                text = stringResource(R.string.decrypt_folder_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            DialogCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DialogIconBadge(icon = Icons.Rounded.Folder, highlighted = true)
                        Text(
                            text = folderName,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.decrypt_folder_dialog_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, shape = CircleShape) {
                Text(stringResource(R.string.decrypt_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = CircleShape) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
