@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package dev.ander.alexet.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.View
import android.view.ViewParent
import android.view.Window
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.expressiveLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import java.util.WeakHashMap

private val lightScheme = expressiveLightColorScheme().copy(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    inversePrimary = inversePrimaryLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    surfaceTint = primaryLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    surfaceDim = surfaceDimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
)

private val darkScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    inversePrimary = inversePrimaryDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    surfaceTint = primaryDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    surfaceDim = surfaceDimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
)

val AlexetShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
    largeIncreased = RoundedCornerShape(32.dp),
)

/**
 * Shared spacing, corner radius, and overlay tokens so grids, grouped cards,
 * dialogs, and sheets across the app stay visually cohesive.
 */
object AlexetDesignTokens {
    val MediaGridGap = 3.dp
    val MediaTileCorner = 4.dp
    val FolderGridGap = 4.dp
    val FolderCardCorner = 16.dp
    val GroupOuterCorner = 24.dp
    val GroupInnerCorner = 6.dp
    val GroupItemGap = 2.dp
    val DialogCorner = 28.dp
    val SheetCorner = 28.dp
}

val MEDIA_GRID_GAP = AlexetDesignTokens.MediaGridGap
val MEDIA_TILE_CORNER = AlexetDesignTokens.MediaTileCorner
val FOLDER_CARD_CORNER = AlexetDesignTokens.FolderCardCorner

/**
 * Per-window tracker for system bar icon contrast so nested or cross-fading overlays
 * (e.g. ViewerPane -> PhotoEditorPane, or AlexetVideoPlayer inside ViewerPane) never
 * overwrite each other on dispose, and live `uiMode` changes always update the base theme.
 */
internal class SystemBarOverrideTracker {
    private var baseDark: Boolean = false
    private val overrides = LinkedHashMap<Any, Boolean>()

    fun setBaseDark(darkBackground: Boolean): Boolean {
        baseDark = darkBackground
        return effectiveDark()
    }

    fun putOverride(token: Any, darkBackground: Boolean): Boolean {
        overrides[token] = darkBackground
        return effectiveDark()
    }

    fun removeOverride(token: Any): Boolean {
        overrides.remove(token)
        return effectiveDark()
    }

    fun effectiveDark(): Boolean = overrides.values.lastOrNull() ?: baseDark
}

private object SystemBarRegistry {
    private val trackers = WeakHashMap<Window, SystemBarOverrideTracker>()

    private fun tracker(window: Window): SystemBarOverrideTracker =
        trackers.getOrPut(window) { SystemBarOverrideTracker() }

    fun setBaseDark(window: Window, darkBackground: Boolean): Boolean =
        tracker(window).setBaseDark(darkBackground)

    fun putOverride(window: Window, token: Any, darkBackground: Boolean): Boolean =
        tracker(window).putOverride(token, darkBackground)

    fun removeOverride(window: Window, token: Any): Boolean =
        trackers[window]?.removeOverride(token) ?: false
}

private val LocalSystemBarWindow = staticCompositionLocalOf<Window?> { null }

private fun findWindow(view: View): Window? {
    if (view is DialogWindowProvider) return view.window
    var parent: ViewParent? = view.parent
    while (parent != null) {
        if (parent is DialogWindowProvider) return parent.window
        parent = parent.parent
    }
    var ctx: Context? = view.context
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx.window
        ctx = ctx.baseContext
    }
    return null
}

private fun applySystemBarAppearance(window: Window, view: View, darkBackground: Boolean) {
    val controller = WindowCompat.getInsetsController(window, view)
    controller.isAppearanceLightStatusBars = !darkBackground
    controller.isAppearanceLightNavigationBars = !darkBackground
}

/**
 * Sets status and navigation bar icon contrast for a surface with [darkBackground]
 * (`true` = light/white icons on dark background; `false` = dark icons on light background)
 * and restores the enclosing theme/override cleanly on dispose.
 */
@Composable
fun SystemBarAppearance(darkBackground: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val window = findWindow(view) ?: return
    val token = remember { Any() }
    DisposableEffect(window, view, darkBackground) {
        val effectiveDark = SystemBarRegistry.putOverride(window, token, darkBackground)
        applySystemBarAppearance(window, view, darkBackground = effectiveDark)
        onDispose {
            val restoredDark = SystemBarRegistry.removeOverride(window, token)
            applySystemBarAppearance(window, view, darkBackground = restoredDark)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlexetTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val parentWindow = LocalSystemBarWindow.current
    val currentWindow = if (view.isInEditMode) null else findWindow(view)
    val isWindowRoot = currentWindow != null && currentWindow !== parentWindow

    if (currentWindow != null) {
        if (isWindowRoot) {
            DisposableEffect(currentWindow, view, darkTheme) {
                val effectiveDark = SystemBarRegistry.setBaseDark(currentWindow, darkTheme)
                applySystemBarAppearance(currentWindow, view, darkBackground = effectiveDark)
                onDispose {}
            }
        } else {
            SystemBarAppearance(darkBackground = darkTheme)
        }
    }

    // Remembered so rotation, fold and window resizes (handled in-place by the
    // Activity) don't hand a new ColorScheme to the whole tree on every step.
    val colorScheme = remember(darkTheme, dynamicColor, context) {
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            darkTheme -> darkScheme
            else -> lightScheme
        }
    }
    val motionScheme = remember { MotionScheme.expressive() }

    CompositionLocalProvider(LocalSystemBarWindow provides currentWindow) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = AlexetShapes,
            typography = AlexetTypography,
            content = content,
        )
    }
}
