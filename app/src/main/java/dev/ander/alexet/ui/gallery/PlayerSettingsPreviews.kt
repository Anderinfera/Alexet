package dev.ander.alexet.ui.gallery

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import dev.ander.alexet.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ander.alexet.ui.components.LocalLightMode
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Player option shown by [PlayerOptionPreview]. */
internal enum class PlayerPreviewKind {
    VOLUME,
    BRIGHTNESS,
    LONG_PRESS,
    DOUBLE_TAP,
    AUTO_HIDE,
    DOUBLE_CLICK_PLAYER,
    NAV_ARROWS,
    GIF,
    PIP,
    BACKGROUND_PLAY,
}

internal val PreviewScreen = Color(0xFF1C1D20)
internal val PreviewWhite = Color.White
internal val PreviewClipShape = RoundedCornerShape(10.dp)
private val SunRayCos = FloatArray(8) { cos(it * PI.toFloat() / 4f) }
private val SunRaySin = FloatArray(8) { sin(it * PI.toFloat() / 4f) }

/** Theme-adaptive M3 outer bezel framing option and player previews. */
@Composable
internal fun previewBezelColor(): Color = MaterialTheme.colorScheme.surfaceContainerHighest

/**
 * Theme-adaptive dark viewport inside option and player previews so white strokes and
 * video playback diagrams stay high-contrast while harmonizing with Light/Dark dynamic color.
 */
@Composable
internal fun previewViewportColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) {
        scheme.surfaceContainerLowest
    } else {
        scheme.inverseSurface
    }
}

/** Draws the theme-adaptive M3 bezel around the inner dark media viewport. */
internal fun DrawScope.drawPreviewFrame(bezelColor: Color, viewportColor: Color) {
    val inset = 1.5.dp.toPx()
    drawRect(bezelColor)
    drawRoundRect(
        color = viewportColor,
        topLeft = Offset(inset, inset),
        size = Size(size.width - inset * 2f, size.height - inset * 2f),
        cornerRadius = CornerRadius(7.dp.toPx()),
    )
}

/**
 * A small player screen acting out its option in a loop: the gesture and what it does, with the
 * current values (speed, seek step, hide time). An option that is off stands dimmed and still;
 * light mode shows one still frame.
 */
@Composable
internal fun PlayerOptionPreview(
    kind: PlayerPreviewKind,
    active: Boolean,
    modifier: Modifier = Modifier,
    speed: Float = 2f,
    seekSeconds: Int = 10,
    hideSeconds: Int = 4,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    PlayerPreviewCanvas(kind, active, modifier.clip(PreviewClipShape).clickable { open = true }, speed, seekSeconds, hideSeconds)
    if (open) {
        val (title, info) = playerPreviewInfo(kind)
        PreviewInfoCard(
            title = stringResource(title),
            body = stringResource(info),
            onDismiss = { open = false },
        ) { scaled ->
            PlayerPreviewCanvas(kind, active = true, modifier = scaled, speed = speed, seekSeconds = seekSeconds, hideSeconds = hideSeconds)
        }
    }
}

/** Name and explanation of each player option picture. */
private fun playerPreviewInfo(kind: PlayerPreviewKind): Pair<Int, Int> = when (kind) {
    PlayerPreviewKind.VOLUME -> R.string.player_volume_gesture_title to R.string.preview_info_volume
    PlayerPreviewKind.BRIGHTNESS -> R.string.player_brightness_gesture_title to R.string.preview_info_brightness
    PlayerPreviewKind.LONG_PRESS -> R.string.player_long_press_speed_title to R.string.preview_info_long_press
    PlayerPreviewKind.DOUBLE_TAP -> R.string.player_double_tap_seek_title to R.string.preview_info_double_tap
    PlayerPreviewKind.AUTO_HIDE -> R.string.player_auto_hide_selector to R.string.preview_info_auto_hide
    PlayerPreviewKind.DOUBLE_CLICK_PLAYER -> R.string.video_double_click_gallery to R.string.preview_info_double_click_player
    PlayerPreviewKind.NAV_ARROWS -> R.string.nav_arrows_title to R.string.preview_info_nav_arrows
    PlayerPreviewKind.GIF -> R.string.autoplay_gifs to R.string.preview_info_gif
    PlayerPreviewKind.PIP -> R.string.pip_title to R.string.preview_info_pip
    PlayerPreviewKind.BACKGROUND_PLAY -> R.string.background_play_title to R.string.preview_info_background_play
}

internal fun safeAutoHideSeconds(hideSeconds: Int): Int = hideSeconds.coerceIn(1, 60)

@Composable
private fun PlayerPreviewCanvas(
    kind: PlayerPreviewKind,
    active: Boolean,
    modifier: Modifier = Modifier,
    speed: Float = 2f,
    seekSeconds: Int = 10,
    hideSeconds: Int = 4,
) {
    val safeHideSeconds = safeAutoHideSeconds(hideSeconds)
    val cycleMs = when (kind) {
        PlayerPreviewKind.VOLUME, PlayerPreviewKind.BRIGHTNESS -> 2200
        PlayerPreviewKind.LONG_PRESS -> 2600
        PlayerPreviewKind.DOUBLE_TAP -> 1800
        // Real time: the controls stay up as long as they will in the player.
        PlayerPreviewKind.AUTO_HIDE -> safeHideSeconds * 1000 + 1600
        PlayerPreviewKind.DOUBLE_CLICK_PLAYER -> 2800
        PlayerPreviewKind.NAV_ARROWS -> 3200
        PlayerPreviewKind.GIF -> 1600
        PlayerPreviewKind.PIP -> 3000
        PlayerPreviewKind.BACKGROUND_PLAY -> 3200
    }
    val stillFrame = when (kind) {
        PlayerPreviewKind.AUTO_HIDE -> (300f + safeHideSeconds * 300f) / cycleMs
        PlayerPreviewKind.DOUBLE_CLICK_PLAYER -> 0.75f
        PlayerPreviewKind.NAV_ARROWS -> 0.2f
        PlayerPreviewKind.GIF -> 0.3f
        PlayerPreviewKind.PIP -> 0.7f
        PlayerPreviewKind.BACKGROUND_PLAY -> 0.7f
        else -> 0.5f
    }
    val onScreen = rememberPreviewOnScreen()
    // Read only while drawing: the frames redraw the canvas without recomposing the row.
    val time: State<Float>? = if (active && !LocalLightMode.current && onScreen.value) {
        key(cycleMs) {
            rememberInfiniteTransition(label = "playerPreview").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(cycleMs, easing = LinearEasing), RepeatMode.Restart),
                label = "playerPreviewTime",
            )
        }
    } else {
        null
    }
    val drawTime = rememberPreviewDrawTime(time, cycleMs)
    val accent = MaterialTheme.colorScheme.primary
    val bezelColor = previewBezelColor()
    val viewportColor = previewViewportColor()
    val labelText = when (kind) {
        PlayerPreviewKind.LONG_PRESS -> String.format(Locale.US, "%.1fx", speed)
        PlayerPreviewKind.DOUBLE_TAP -> "+${seekSeconds}s"
        PlayerPreviewKind.GIF -> "GIF"
        PlayerPreviewKind.AUTO_HIDE -> "${safeHideSeconds}s"
        else -> null
    }
    val label = if (labelText != null) {
        val textMeasurer = rememberTextMeasurer()
        remember(labelText, textMeasurer) {
            textMeasurer.measure(labelText, TextStyle(color = PreviewWhite, fontSize = 8.sp, fontWeight = FontWeight.Bold))
        }
    } else {
        null
    }
    val scratchPath = remember { Path() }
    Canvas(
        modifier
            .size(width = 56.dp, height = 40.dp)
            .graphicsLayer { alpha = if (active) 1f else 0.45f }
            .clip(PreviewClipShape)
            .then(onScreen.modifier),
    ) {
        val t = drawTime?.value ?: stillFrame
        drawPreviewFrame(bezelColor = bezelColor, viewportColor = viewportColor)
        when (kind) {
            PlayerPreviewKind.VOLUME -> drawSideSwipe(t, rightSide = true, accent = accent, path = scratchPath)
            PlayerPreviewKind.BRIGHTNESS -> drawSideSwipe(t, rightSide = false, accent = accent, path = scratchPath)
            PlayerPreviewKind.LONG_PRESS -> drawLongPress(t, speed, accent, label)
            PlayerPreviewKind.DOUBLE_TAP -> drawDoubleTap(t, accent, label, scratchPath)
            PlayerPreviewKind.AUTO_HIDE -> drawAutoHide(t * cycleMs, safeHideSeconds, accent, label, scratchPath)
            PlayerPreviewKind.DOUBLE_CLICK_PLAYER -> drawDoubleClickToPlayer(t, accent, scratchPath)
            PlayerPreviewKind.NAV_ARROWS -> drawNavArrows(t, accent, scratchPath)
            PlayerPreviewKind.GIF -> drawGif(t, active, accent, label, scratchPath)
            PlayerPreviewKind.PIP -> drawPip(t, accent, scratchPath)
            PlayerPreviewKind.BACKGROUND_PLAY -> drawBackgroundPlay(t, accent, scratchPath)
        }
    }
}

/** 0 before [a], 1 after [b], linear between. */
internal fun seg(t: Float, a: Float, b: Float): Float = ((t - a) / (b - a)).coerceIn(0f, 1f)

internal fun ease(x: Float): Float = x * x * (3f - 2f * x)

internal fun lerp(a: Float, b: Float, f: Float): Float = a + (b - a) * f

internal fun DrawScope.drawFinger(center: Offset, alpha: Float) {
    if (alpha <= 0f) return
    drawCircle(PreviewWhite.copy(alpha = 0.85f * alpha), radius = 3.5.dp.toPx(), center = center)
    drawCircle(PreviewWhite.copy(alpha = 0.35f * alpha), radius = 5.5.dp.toPx(), center = center, style = Stroke(1.dp.toPx()))
}

/** A ring spreading out of a tap, [p] from 0 (tap) to 1 (gone). */
internal fun DrawScope.drawRipple(center: Offset, p: Float, color: Color) {
    if (p <= 0f || p >= 1f) return
    drawCircle(
        color.copy(alpha = (1f - p) * 0.9f),
        radius = lerp(3.dp.toPx(), 11.dp.toPx(), p),
        center = center,
        style = Stroke(1.5.dp.toPx()),
    )
}

internal fun DrawScope.drawLabel(label: TextLayoutResult?, center: Offset, alpha: Float, background: Color? = null) {
    if (label == null || alpha <= 0f) return
    val w = label.size.width.toFloat()
    val h = label.size.height.toFloat()
    val topLeft = Offset(center.x - w / 2f, center.y - h / 2f)
    if (background != null) {
        val pad = 3.dp.toPx()
        drawRoundRect(
            background.copy(alpha = background.alpha * alpha),
            topLeft = Offset(topLeft.x - pad, topLeft.y - 1.dp.toPx()),
            size = Size(w + pad * 2f, h + 2.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
    }
    drawText(label, topLeft = topLeft, alpha = alpha)
}

internal fun DrawScope.drawPlayTriangle(center: Offset, radius: Float, color: Color, path: Path = Path()) {
    path.rewind()
    path.moveTo(center.x - radius * 0.6f, center.y - radius)
    path.lineTo(center.x + radius, center.y)
    path.lineTo(center.x - radius * 0.6f, center.y + radius)
    path.close()
    drawPath(path, color)
}

internal fun DrawScope.drawChevron(center: Offset, half: Float, pointsRight: Boolean, color: Color, stroke: Float, path: Path = Path()) {
    val dir = if (pointsRight) 1f else -1f
    path.rewind()
    path.moveTo(center.x - dir * half * 0.5f, center.y - half)
    path.lineTo(center.x + dir * half * 0.5f, center.y)
    path.lineTo(center.x - dir * half * 0.5f, center.y + half)
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
}

/** Volume (right edge) or brightness (left edge): a finger slides up and the level fills. */
private fun DrawScope.drawSideSwipe(t: Float, rightSide: Boolean, accent: Color, path: Path) {
    val w = size.width
    val h = size.height
    val move = ease(seg(t, 0.15f, 0.65f))
    val back = seg(t, 0.85f, 1f)
    val level = 0.25f + 0.55f * move * (1f - back)
    val fingerAlpha = seg(t, 0.08f, 0.15f) * (1f - seg(t, 0.68f, 0.76f))
    val shown = seg(t, 0.12f, 0.2f) * (1f - seg(t, 0.8f, 0.9f))

    // Level bar at the swiped edge.
    val barX = if (rightSide) w * 0.88f else w * 0.12f
    val top = h * 0.2f
    val bottom = h * 0.8f
    val barW = 3.dp.toPx()
    val radius = CornerRadius(barW / 2f)
    drawRoundRect(PreviewWhite.copy(alpha = 0.22f), Offset(barX - barW / 2f, top), Size(barW, bottom - top), radius)
    val fillTop = bottom - (bottom - top) * level
    drawRoundRect(accent, Offset(barX - barW / 2f, fillTop), Size(barW, bottom - fillTop), radius)

    // What the swipe changes, in the middle while it lasts.
    val c = Offset(w * 0.5f, h * 0.5f)
    val glyph = PreviewWhite.copy(alpha = 0.35f + 0.65f * shown)
    if (rightSide) {
        val u = 1.dp.toPx()
        path.rewind()
        path.moveTo(c.x - 5f * u, c.y - 2.5f * u)
        path.lineTo(c.x - 2f * u, c.y - 2.5f * u)
        path.lineTo(c.x + 2f * u, c.y - 6f * u)
        path.lineTo(c.x + 2f * u, c.y + 6f * u)
        path.lineTo(c.x - 2f * u, c.y + 2.5f * u)
        path.lineTo(c.x - 5f * u, c.y + 2.5f * u)
        path.close()
        drawPath(path, glyph)
        val waves = 1 + (level * 2.99f).toInt()
        repeat(waves) { i ->
            val r = (4f + 3f * i) * u
            drawArc(
                glyph,
                startAngle = -45f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(c.x + 1f * u - r, c.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(1.2f * u, cap = StrokeCap.Round),
            )
        }
    } else {
        val u = 1.dp.toPx()
        drawCircle(glyph, radius = (2f + 1.5f * level) * u, center = c)
        val innerR = 5f * u
        val outerR = (6.5f + 1.5f * level) * u
        val sw = 1.2f * u
        for (i in 0 until 8) {
            val dx = SunRayCos[i]
            val dy = SunRaySin[i]
            drawLine(glyph, Offset(c.x + dx * innerR, c.y + dy * innerR), Offset(c.x + dx * outerR, c.y + dy * outerR), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }

    val fingerX = if (rightSide) w * 0.68f else w * 0.32f
    drawFinger(Offset(fingerX, lerp(h * 0.75f, h * 0.3f, move)), fingerAlpha)
}

/** Hold: a finger presses, the speed shows on top and the progress runs faster. */
private fun DrawScope.drawLongPress(t: Float, speed: Float, accent: Color, label: TextLayoutResult?) {
    val w = size.width
    val h = size.height
    val pressed = seg(t, 0.15f, 0.2f) * (1f - seg(t, 0.8f, 0.85f))
    val finger = Offset(w * 0.5f, h * 0.55f)
    drawFinger(finger, seg(t, 0.08f, 0.15f) * (1f - seg(t, 0.85f, 0.92f)))
    if (pressed > 0f) {
        val pulse = (t * 5f) % 1f
        drawCircle(accent.copy(alpha = (1f - pulse) * 0.7f * pressed), radius = lerp(5.dp.toPx(), 10.dp.toPx(), pulse), center = finger, style = Stroke(1.2.dp.toPx()))
    }
    drawLabel(label, Offset(w * 0.5f, 8.dp.toPx()), pressed, background = accent.copy(alpha = 0.85f))

    // Progress: faster while held, by the chosen speed.
    val y = h - 4.dp.toPx()
    val x0 = 5.dp.toPx()
    val x1 = w - 5.dp.toPx()
    val played = (0.1f + 0.3f * t + 0.2f * (speed - 1f) * seg(t, 0.15f, 0.8f)).coerceAtMost(0.98f)
    drawLine(PreviewWhite.copy(alpha = 0.25f), Offset(x0, y), Offset(x1, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(accent, Offset(x0, y), Offset(lerp(x0, x1, played), y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** Two taps on the right: the step jumps forward and shows as "+Ns". */
private fun DrawScope.drawDoubleTap(t: Float, accent: Color, label: TextLayoutResult?, path: Path) {
    val w = size.width
    val h = size.height
    val tap = Offset(w * 0.72f, h * 0.55f)
    val shown = seg(t, 0.28f, 0.34f) * (1f - seg(t, 0.75f, 0.85f))
    if (shown > 0f) {
        drawCircle(PreviewWhite.copy(alpha = 0.12f * shown), radius = w * 0.45f, center = Offset(w * 1.05f, h * 0.5f))
    }
    drawFinger(tap, seg(t, 0.04f, 0.08f) * (1f - seg(t, 0.4f, 0.46f)))
    drawRipple(tap, seg(t, 0.08f, 0.3f), PreviewWhite)
    drawRipple(tap, seg(t, 0.2f, 0.42f), PreviewWhite)
    if (shown > 0f) {
        val cy = h * 0.3f
        val stroke = 1.4.dp.toPx()
        drawChevron(Offset(w * 0.7f, cy), 3.dp.toPx(), true, PreviewWhite.copy(alpha = shown), stroke, path)
        drawChevron(Offset(w * 0.7f + 4.dp.toPx(), cy), 3.dp.toPx(), true, PreviewWhite.copy(alpha = shown), stroke, path)
    }
    drawLabel(label, Offset(w * 0.72f, h * 0.72f), shown)

    // Progress jumps by the step.
    val y = h - 4.dp.toPx()
    val x0 = 5.dp.toPx()
    val x1 = w - 5.dp.toPx()
    val played = 0.3f + 0.25f * ease(seg(t, 0.3f, 0.4f)) * (1f - seg(t, 0.9f, 1f))
    drawLine(PreviewWhite.copy(alpha = 0.25f), Offset(x0, y), Offset(x1, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(accent, Offset(x0, y), Offset(lerp(x0, x1, played), y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** A tap brings the controls; they go after the chosen time, counted down around the play button. */
private fun DrawScope.drawAutoHide(ms: Float, hideSeconds: Int, accent: Color, label: TextLayoutResult?, path: Path) {
    val w = size.width
    val h = size.height
    val hideMs = safeAutoHideSeconds(hideSeconds) * 1000f
    val visible = seg(ms, 100f, 300f) * (1f - seg(ms, 300f + hideMs, 600f + hideMs))
    val c = Offset(w * 0.5f, h * 0.48f)
    drawFinger(c, seg(ms, 0f, 80f) * (1f - seg(ms, 250f, 400f)))
    drawRipple(c, seg(ms, 60f, 400f), PreviewWhite)
    if (visible <= 0f) return

    drawRect(Color.Black.copy(alpha = 0.3f * visible))
    drawPlayTriangle(c, 4.dp.toPx(), PreviewWhite.copy(alpha = visible), path)
    // Time left before they hide.
    val left = 1f - seg(ms, 300f, 300f + hideMs)
    val r = 8.dp.toPx()
    drawArc(
        accent.copy(alpha = visible),
        startAngle = -90f,
        sweepAngle = 360f * left,
        useCenter = false,
        topLeft = Offset(c.x - r, c.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round),
    )
    drawLabel(label, Offset(w - 9.dp.toPx(), 7.dp.toPx()), visible)
    val y = h - 4.dp.toPx()
    val x0 = 5.dp.toPx()
    val x1 = w - 5.dp.toPx()
    drawLine(PreviewWhite.copy(alpha = 0.25f * visible), Offset(x0, y), Offset(x1, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(accent.copy(alpha = visible), Offset(x0, y), Offset(lerp(x0, x1, 0.4f), y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** Double tap on a video tile in the grid: it opens straight in the player. */
private fun DrawScope.drawDoubleClickToPlayer(t: Float, accent: Color, path: Path) {
    val w = size.width
    val h = size.height
    val gap = 3.dp.toPx()
    val tileW = (w - gap * 4f) / 3f
    val tileH = tileW * 0.85f
    val top = (h - tileH) / 2f
    val radius = CornerRadius(2.dp.toPx())
    val tileSize = Size(tileW, tileH)
    val dimTileColor = PreviewWhite.copy(alpha = 0.22f)
    drawRoundRect(dimTileColor, Offset(gap, top), tileSize, radius)
    drawRoundRect(dimTileColor, Offset(gap + 2f * (tileW + gap), top), tileSize, radius)
    val open = ease(seg(t, 0.42f, 0.58f)) * (1f - seg(t, 0.92f, 1f))
    val fromLeft = gap + tileW + gap
    val fromRight = fromLeft + tileW
    val fromBottom = top + tileH
    val rectLeft = lerp(fromLeft, 0f, open)
    val rectTop = lerp(top, 0f, open)
    val rectRight = lerp(fromRight, w, open)
    val rectBottom = lerp(fromBottom, h, open)
    drawRoundRect(
        accent.copy(alpha = 0.55f + 0.2f * open),
        Offset(rectLeft, rectTop),
        Size(rectRight - rectLeft, rectBottom - rectTop),
        CornerRadius(lerp(2.dp.toPx(), 0f, open)),
    )
    drawPlayTriangle(
        Offset((rectLeft + rectRight) / 2f, (rectTop + rectBottom) / 2f),
        lerp(2.5.dp.toPx(), 5.dp.toPx(), open),
        PreviewWhite,
        path,
    )
    val tap = Offset(fromLeft + tileW / 2f + 2.dp.toPx(), top + tileH / 2f + 3.dp.toPx())
    drawFinger(tap, seg(t, 0.04f, 0.1f) * (1f - seg(t, 0.38f, 0.44f)))
    drawRipple(tap, seg(t, 0.1f, 0.3f), PreviewWhite)
    drawRipple(tap, seg(t, 0.2f, 0.4f), PreviewWhite)
}

/** Side arrows: a tap on the right one slides to the next picture, the left one back. */
private fun DrawScope.drawNavArrows(t: Float, accent: Color, path: Path) {
    val w = size.width
    val h = size.height
    val forward = ease(seg(t, 0.35f, 0.5f)) - ease(seg(t, 0.8f, 0.95f))
    val inset = Rect(10.dp.toPx(), 5.dp.toPx(), w - 10.dp.toPx(), h - 5.dp.toPx())
    val radius = CornerRadius(2.dp.toPx())
    drawRoundRect(accent.copy(alpha = 0.6f), inset.topLeft + Offset(-w * forward, 0f), inset.size, radius)
    drawRoundRect(PreviewWhite.copy(alpha = 0.35f), inset.topLeft + Offset(w * (1f - forward), 0f), inset.size, radius)

    val cy = h * 0.5f
    val half = 3.5.dp.toPx()
    val stroke = 1.6.dp.toPx()
    val left = Offset(5.dp.toPx(), cy)
    val right = Offset(w - 5.dp.toPx(), cy)
    drawChevron(left, half, false, PreviewWhite, stroke, path)
    drawChevron(right, half, true, PreviewWhite, stroke, path)
    drawRipple(right, seg(t, 0.25f, 0.45f), PreviewWhite)
    drawRipple(left, seg(t, 0.7f, 0.9f), PreviewWhite)
}

/** A GIF tile playing by itself; off, it waits for a tap. */
private fun DrawScope.drawGif(t: Float, active: Boolean, accent: Color, label: TextLayoutResult?, path: Path) {
    val w = size.width
    val h = size.height
    val tri = if (t < 0.5f) t * 2f else 2f - t * 2f
    val ball = Offset(lerp(w * 0.25f, w * 0.75f, tri), h * 0.75f - abs(sin(t * 2f * PI.toFloat() * 2f)) * h * 0.4f)
    drawLine(PreviewWhite.copy(alpha = 0.25f), Offset(w * 0.12f, h * 0.82f), Offset(w * 0.88f, h * 0.82f), strokeWidth = 1.dp.toPx())
    drawCircle(accent, radius = 4.dp.toPx(), center = ball)
    drawLabel(label, Offset(11.dp.toPx(), 8.dp.toPx()), 1f, background = Color.Black.copy(alpha = 0.6f))
    if (!active) drawPlayTriangle(Offset(w * 0.5f, h * 0.45f), 5.dp.toPx(), PreviewWhite, path)
}

/**
 * Picture in picture: the button at the top is tapped, the video shrinks into a small window in
 * the corner, over other apps (tiles), and plays on there.
 */
private fun DrawScope.drawPip(t: Float, accent: Color, path: Path) {
    val w = size.width
    val h = size.height
    val button = Offset(w - 7.dp.toPx(), 6.dp.toPx())
    val tap = seg(t, 0.12f, 0.2f)
    val shrink = ease(seg(t, 0.25f, 0.55f))
    val back = seg(t, 0.9f, 1f)
    val f = shrink * (1f - back)
    // Other apps under the window, showing as the video leaves the screen.
    if (f > 0f) {
        val tileW = (w - 4.dp.toPx() * 4f) / 3f
        val tileH = (h - 4.dp.toPx() * 3f) / 2f
        repeat(2) { row ->
            repeat(3) { col ->
                drawRoundRect(
                    PreviewWhite.copy(alpha = 0.16f * f),
                    topLeft = Offset(4.dp.toPx() + col * (tileW + 4.dp.toPx()), 4.dp.toPx() + row * (tileH + 4.dp.toPx())),
                    size = Size(tileW, tileH),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
        }
    }
    val small = Rect(Offset(w * 0.5f, h * 0.52f), Size(w * 0.44f, h * 0.4f))
    val frame = Rect(
        Offset(lerp(0f, small.left, f), lerp(0f, small.top, f)),
        Size(lerp(w, small.width, f), lerp(h, small.height, f)),
    )
    drawRoundRect(
        Color(0xFF34363C),
        topLeft = frame.topLeft,
        size = frame.size,
        cornerRadius = CornerRadius(lerp(0f, 3.dp.toPx(), f)),
    )
    drawRoundRect(
        accent.copy(alpha = 0.9f * f),
        topLeft = frame.topLeft,
        size = frame.size,
        cornerRadius = CornerRadius(3.dp.toPx()),
        style = Stroke(1.dp.toPx()),
    )
    drawPlayTriangle(frame.center, lerp(5.dp.toPx(), 3.dp.toPx(), f), PreviewWhite.copy(alpha = 0.85f), path)
    // The button (a small window in a frame), until the video has gone.
    val buttonAlpha = 1f - seg(t, 0.25f, 0.35f) * (1f - back)
    if (buttonAlpha > 0f) {
        val bw = 7.dp.toPx()
        val bh = 5.dp.toPx()
        drawRoundRect(
            PreviewWhite.copy(alpha = 0.8f * buttonAlpha),
            topLeft = Offset(button.x - bw / 2f, button.y - bh / 2f),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(1.dp.toPx()),
            style = Stroke(1.dp.toPx()),
        )
        drawRect(
            PreviewWhite.copy(alpha = 0.8f * buttonAlpha),
            topLeft = Offset(button.x, button.y),
            size = Size(bw / 2f - 1.dp.toPx(), bh / 2f - 1.dp.toPx()),
        )
    }
    drawRipple(button, seg(t, 0.18f, 0.4f), accent)
    drawFinger(button, tap * (1f - seg(t, 0.24f, 0.3f)))
}

/**
 * Background playback: the app is left (the screen goes dark), the sound plays on (waves), and
 * the notification at the top has the pause button.
 */
private fun DrawScope.drawBackgroundPlay(t: Float, accent: Color, path: Path) {
    val w = size.width
    val h = size.height
    val dark = ease(seg(t, 0.15f, 0.35f)) * (1f - seg(t, 0.9f, 1f))
    // The video, fading out as the app is left.
    drawRect(Color(0xFF34363C).copy(alpha = 1f - dark))
    drawPlayTriangle(Offset(w / 2f, h / 2f), 5.dp.toPx(), PreviewWhite.copy(alpha = 0.85f * (1f - dark)), path)
    if (dark <= 0f) return
    // Sound waves around a note: it still plays.
    val center = Offset(w / 2f, h * 0.62f)
    val pulse = (t * 3f) % 1f
    repeat(2) { i ->
        val p = (pulse + i * 0.5f) % 1f
        drawCircle(
            accent.copy(alpha = (1f - p) * 0.8f * dark),
            radius = lerp(4.dp.toPx(), 12.dp.toPx(), p),
            center = center,
            style = Stroke(1.dp.toPx()),
        )
    }
    drawCircle(PreviewWhite.copy(alpha = 0.9f * dark), radius = 2.dp.toPx(), center = Offset(center.x - 1.5.dp.toPx(), center.y + 2.dp.toPx()))
    drawLine(
        PreviewWhite.copy(alpha = 0.9f * dark),
        start = Offset(center.x + 0.4.dp.toPx(), center.y + 2.dp.toPx()),
        end = Offset(center.x + 0.4.dp.toPx(), center.y - 4.dp.toPx()),
        strokeWidth = 1.dp.toPx(),
    )
    // The notification, sliding down from the top.
    val slide = ease(seg(t, 0.3f, 0.45f))
    val barH = 9.dp.toPx()
    val top = lerp(-barH, 3.dp.toPx(), slide)
    drawRoundRect(
        PreviewWhite.copy(alpha = 0.22f * dark),
        topLeft = Offset(4.dp.toPx(), top),
        size = Size(w - 8.dp.toPx(), barH),
        cornerRadius = CornerRadius(2.dp.toPx()),
    )
    val pause = Offset(w - 10.dp.toPx(), top + barH / 2f)
    val bar = 1.dp.toPx()
    drawRect(PreviewWhite.copy(alpha = 0.9f * dark), topLeft = Offset(pause.x - 2.dp.toPx(), pause.y - 2.5.dp.toPx()), size = Size(bar, 5.dp.toPx()))
    drawRect(PreviewWhite.copy(alpha = 0.9f * dark), topLeft = Offset(pause.x + 1.dp.toPx(), pause.y - 2.5.dp.toPx()), size = Size(bar, 5.dp.toPx()))
    drawRoundRect(
        accent.copy(alpha = 0.8f * dark),
        topLeft = Offset(7.dp.toPx(), top + barH / 2f - 1.dp.toPx()),
        size = Size((w - 24.dp.toPx()) * (0.3f + 0.4f * seg(t, 0.35f, 0.9f)), 2.dp.toPx()),
        cornerRadius = CornerRadius(1.dp.toPx()),
    )
}
