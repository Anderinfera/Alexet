package dev.ander.alexet.ui.videoeditor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.ander.alexet.ui.components.LocalLightMode
import kotlin.math.PI
import kotlin.math.sin

/** Drag of one edge of a timeline item: finger movement in px. */
@Immutable
internal class EdgeDrag(
    val onStart: () -> Unit,
    val onDrag: (Float) -> Unit,
    val onEnd: () -> Unit,
)

/**
 * Whether an edge can still grow ([canGrow]: more of the source left, not at the start of the
 * timeline) and the free space before the next item on its track ([roomPx]; null = none there).
 */
@Immutable
internal data class EdgeRoom(val canGrow: Boolean, val roomPx: Float?)

internal val EmptyEdgeRoom = EdgeRoom(canGrow = false, roomPx = null)

@Immutable
internal data class EdgeHandleKey(val itemId: String, val pxPerMs: Float, val slot: String)

private val InnerStartShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp)
private val InnerEndShape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
private val OuterStartShape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp)
private val OuterEndShape = RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp)

/** Handle outside a selected item, for items too short to grab by their edges. */
private val OUTER_HANDLE_WIDTH = 14.dp
private val WAVE_MIN_WIDTH = 8.dp

/**
 * The trim handles of one timeline item, laid over its track (siblings of the item, so they get
 * the touch before the item's own move gesture):
 * - always a thin handle on each edge, flush with it;
 * - when selected, a wider one outside each edge that can still grow; where a neighbour leaves no
 *   room for it, a moving wave between the two instead.
 */
@Composable
internal fun EdgeHandles(
    itemId: String,
    pxPerMs: Float,
    leftDp: Dp,
    widthDp: Dp,
    selected: Boolean,
    color: Color,
    innerWidth: Dp,
    startRoom: EdgeRoom,
    endRoom: EdgeRoom,
    startDrag: EdgeDrag,
    endDrag: EdgeDrag,
) {
    val density = LocalDensity.current
    val inner = minOf(innerWidth, widthDp / 3)
    val innerColor = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    // Keep an actively dragged outer handle mounted even if canGrow/room flips mid-drag at a boundary.
    var draggingSlot by remember(itemId) { mutableStateOf<String?>(null) }
    EdgeHandle(
        key = EdgeHandleKey(itemId, pxPerMs, "inner-start"),
        modifier = Modifier.offset(x = leftDp).width(inner),
        color = innerColor,
        shape = InnerStartShape,
        drag = startDrag,
        grip = false,
    )
    EdgeHandle(
        key = EdgeHandleKey(itemId, pxPerMs, "inner-end"),
        modifier = Modifier.offset(x = leftDp + widthDp - inner).width(inner),
        color = innerColor,
        shape = InnerEndShape,
        drag = endDrag,
        grip = false,
    )
    if (!selected && draggingSlot == null) return

    val outerPx = with(density) { OUTER_HANDLE_WIDTH.toPx() }
    val showOuterStart = draggingSlot == "outer-start" ||
        (selected && startRoom.canGrow && (startRoom.roomPx == null || startRoom.roomPx >= outerPx))
    if (showOuterStart) {
        EdgeHandle(
            key = EdgeHandleKey(itemId, pxPerMs, "outer-start"),
            modifier = Modifier.offset(x = leftDp - OUTER_HANDLE_WIDTH).width(OUTER_HANDLE_WIDTH),
            color = color,
            shape = OuterStartShape,
            drag = startDrag,
            grip = true,
            onDragStateChange = { active ->
                if (active) draggingSlot = "outer-start" else if (draggingSlot == "outer-start") draggingSlot = null
            },
        )
    } else if (selected && startRoom.canGrow) {
        val room = startRoom.roomPx
        if (room != null) {
            val roomDp = with(density) { room.toDp() }
            EdgeWave(centerDp = leftDp - roomDp / 2, gapDp = roomDp, color = color)
        }
    }

    val showOuterEnd = draggingSlot == "outer-end" ||
        (selected && endRoom.canGrow && (endRoom.roomPx == null || endRoom.roomPx >= outerPx))
    if (showOuterEnd) {
        EdgeHandle(
            key = EdgeHandleKey(itemId, pxPerMs, "outer-end"),
            modifier = Modifier.offset(x = leftDp + widthDp).width(OUTER_HANDLE_WIDTH),
            color = color,
            shape = OuterEndShape,
            drag = endDrag,
            grip = true,
            onDragStateChange = { active ->
                if (active) draggingSlot = "outer-end" else if (draggingSlot == "outer-end") draggingSlot = null
            },
        )
    } else if (selected && endRoom.canGrow) {
        val room = endRoom.roomPx
        if (room != null) {
            val roomDp = with(density) { room.toDp() }
            EdgeWave(centerDp = leftDp + widthDp + roomDp / 2, gapDp = roomDp, color = color)
        }
    }
}

@Composable
private fun EdgeHandle(
    key: EdgeHandleKey,
    modifier: Modifier,
    color: Color,
    shape: Shape,
    drag: EdgeDrag,
    grip: Boolean,
    onDragStateChange: (Boolean) -> Unit = {},
) {
    // The gesture outlives this composition: it calls the newest lambdas (the item moved meanwhile).
    val current by rememberUpdatedState(drag)
    val currentOnDragStateChange by rememberUpdatedState(onDragStateChange)
    Box(
        modifier = modifier
            .fillMaxHeight()
            .zIndex(10f)
            .background(color, shape)
            .pointerInput(key) {
                var dragActive = false
                try {
                    detectHorizontalDragGestures(
                        onDragStart = {
                            dragActive = true
                            currentOnDragStateChange(true)
                            current.onStart()
                        },
                        onDragEnd = {
                            if (dragActive) {
                                dragActive = false
                                current.onEnd()
                                currentOnDragStateChange(false)
                            }
                        },
                        onDragCancel = {
                            if (dragActive) {
                                dragActive = false
                                current.onEnd()
                                currentOnDragStateChange(false)
                            }
                        },
                    ) { change, dragAmount ->
                        change.consume()
                        current.onDrag(dragAmount)
                    }
                } finally {
                    if (dragActive) {
                        dragActive = false
                        current.onEnd()
                        currentOnDragStateChange(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (grip) {
            Box(
                modifier = Modifier
                    .size(2.5.dp, 14.dp)
                    .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f), RoundedCornerShape(1.5.dp)),
            )
        }
    }
}

/** No room for a handle between two items: a vertical wave (like a loading indicator) in the gap. */
@Composable
private fun EdgeWave(centerDp: Dp, gapDp: Dp, color: Color) {
    if (LocalLightMode.current) {
        // Light mode: drawn once, standing still.
        EdgeWaveCanvas(centerDp, gapDp, color) { 0f }
        return
    }
    val transition = rememberInfiniteTransition(label = "edgeWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
        label = "edgeWavePhase",
    )
    EdgeWaveCanvas(centerDp, gapDp, color) { phase }
}

/** [phase] is read while drawing, so only the drawing follows the animation. */
@Composable
private fun EdgeWaveCanvas(centerDp: Dp, gapDp: Dp, color: Color, phase: () -> Float) {
    val density = LocalDensity.current
    val width = maxOf(gapDp, WAVE_MIN_WIDTH)
    val path = androidx.compose.runtime.remember { Path() }
    val waveStroke = androidx.compose.runtime.remember(density) { with(density) { Stroke(width = 2.dp.toPx()) } }
    Canvas(
        modifier = Modifier
            .offset(x = centerDp - width / 2)
            .width(width)
            .fillMaxHeight()
            .zIndex(11f),
    ) {
        val amplitude = size.width * 0.3f
        val cx = size.width / 2f
        val steps = 24
        val shift = phase()
        path.rewind()
        for (i in 0..steps) {
            val y = size.height * i / steps
            val x = cx + amplitude * sin(shift + (y / size.height) * 4f * PI.toFloat())
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = waveStroke)
    }
}

/** Free space (px) left of [edgeMs] before another item ([others]: start to end) ends; null: none there. */
internal fun roomBefore(edgeMs: Long, others: List<Pair<Long, Long>>, pxPerMs: Float): Float? {
    var found = false
    var maxEnd = Long.MIN_VALUE
    for (i in others.indices) {
        val pair = others[i]
        if (pair.first < edgeMs) {
            val end = pair.second
            if (!found || end > maxEnd) {
                found = true
                maxEnd = end
            }
        }
    }
    return if (found) ((edgeMs - maxEnd) * pxPerMs).coerceAtLeast(0f) else null
}

/** Free space (px) right of [edgeMs] before another item ([others]: start to end) starts; null: none there. */
internal fun roomAfter(edgeMs: Long, others: List<Pair<Long, Long>>, pxPerMs: Float): Float? {
    var found = false
    var minStart = Long.MAX_VALUE
    for (i in others.indices) {
        val pair = others[i]
        if (pair.second > edgeMs) {
            val start = pair.first
            if (!found || start < minStart) {
                found = true
                minStart = start
            }
        }
    }
    return if (found) ((minStart - edgeMs) * pxPerMs).coerceAtLeast(0f) else null
}

/** Zero-allocation track scan for free space (px) left of [edgeMs] before any other item ends. */
internal inline fun <T> roomBeforeItems(
    edgeMs: Long,
    selfId: String,
    items: List<T>,
    pxPerMs: Float,
    idOf: (T) -> String,
    startOf: (T) -> Long,
    endOf: (T) -> Long,
): Float? {
    var found = false
    var maxEnd = Long.MIN_VALUE
    for (i in items.indices) {
        val item = items[i]
        if (idOf(item) == selfId) continue
        if (startOf(item) < edgeMs) {
            val end = endOf(item)
            if (!found || end > maxEnd) {
                found = true
                maxEnd = end
            }
        }
    }
    return if (found) ((edgeMs - maxEnd) * pxPerMs).coerceAtLeast(0f) else null
}

/** Zero-allocation track scan for free space (px) right of [edgeMs] before any other item starts. */
internal inline fun <T> roomAfterItems(
    edgeMs: Long,
    selfId: String,
    items: List<T>,
    pxPerMs: Float,
    idOf: (T) -> String,
    startOf: (T) -> Long,
    endOf: (T) -> Long,
): Float? {
    var found = false
    var minStart = Long.MAX_VALUE
    for (i in items.indices) {
        val item = items[i]
        if (idOf(item) == selfId) continue
        if (endOf(item) > edgeMs) {
            val start = startOf(item)
            if (!found || start < minStart) {
                found = true
                minStart = start
            }
        }
    }
    return if (found) ((minStart - edgeMs) * pxPerMs).coerceAtLeast(0f) else null
}
