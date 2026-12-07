package dev.ander.alexet.ui.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Contrasting Pixel Settings canvas: soft tonal `surfaceContainer` in Light mode
 * and deep `surface` in Dark mode so borderless tonal cards lift cleanly off the canvas.
 */
@Composable
internal fun settingsCanvasColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) scheme.surface else scheme.surfaceContainer
}

/** Optional override for borderless grouped settings cards inside a `surface` detail pane. */
internal val LocalSettingsCardColor = staticCompositionLocalOf<Color?> { null }

/** Borderless elevated tonal card color paired with [settingsCanvasColor]. */
@Composable
internal fun settingsCardColor(): Color {
    LocalSettingsCardColor.current?.let { return it }
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) scheme.surfaceContainer else scheme.surfaceContainerLowest
}

/** Tracks whether a full-screen settings sub-page (wide overlay or phone Dialog) currently covers the settings list. */
class SettingsCoverState {
    var depth by mutableIntStateOf(0)
    val covered: Boolean get() = depth > 0
}

val LocalSettingsCover = staticCompositionLocalOf<SettingsCoverState?> { null }

/** The detail pane of the wide settings: a page opened from a card is shown over it. */
class SettingsSubPageSlot {
    var page by mutableStateOf<(@Composable () -> Unit)?>(null)
    private var closeAction: (() -> Unit)? = null

    internal fun attach(page: @Composable () -> Unit, onClose: () -> Unit) {
        this.page = page
        this.closeAction = onClose
    }

    internal fun detach(page: @Composable () -> Unit) {
        if (this.page === page) {
            this.page = null
            this.closeAction = null
        }
    }

    /** Closes whichever sub-page is currently shown in this slot, if any. */
    fun close() {
        closeAction?.invoke()
    }
}

val LocalSettingsSubPageSlot = staticCompositionLocalOf<SettingsSubPageSlot?> { null }

/**
 * A page of its own opened from a settings card (e.g. "Customize"). Wide settings show it in their
 * detail pane, next to the list of categories; on a phone it covers the screen.
 */
@Composable
fun SettingsSubPage(
    open: Boolean,
    onClose: () -> Unit,
    content: @Composable (onBack: () -> Unit) -> Unit,
) {
    if (!open) return
    val latestContent = rememberUpdatedState(content)
    val latestClose = rememberUpdatedState(onClose)
    val cover = LocalSettingsCover.current
    DisposableEffect(cover) {
        if (cover != null) cover.depth++
        onDispose { if (cover != null) cover.depth = (cover.depth - 1).coerceAtLeast(0) }
    }
    val slot = LocalSettingsSubPageSlot.current
    if (slot != null) {
        DisposableEffect(slot) {
            val page: @Composable () -> Unit = {
                BackHandler { latestClose.value() }
                Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
                    latestContent.value { latestClose.value() }
                }
            }
            slot.attach(page) { latestClose.value() }
            onDispose { slot.detach(page) }
        }
    } else {
        Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(color = settingsCanvasColor(), modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    latestContent.value { latestClose.value() }
                }
            }
        }
    }
}
