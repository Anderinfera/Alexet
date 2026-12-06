package dev.ander.alexet.ui.gallery

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.ander.alexet.data.AppBackgroundConfig
import dev.ander.alexet.data.BackgroundTarget
import dev.ander.alexet.data.PaneBackground
import dev.ander.alexet.ui.components.LocalLightMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The background of the gallery's layer: the folders' picture or the files' one, faded into each
 * other when a folder opens or closes. Nothing when [target]'s picture is not set (the plain color).
 */
@Composable
internal fun GalleryBackdrop(target: BackgroundTarget, config: AppBackgroundConfig, modifier: Modifier = Modifier) {
    if (!config.folders.isSet && !config.content.isSet) return
    val light = LocalLightMode.current
    Crossfade(
        targetState = target,
        animationSpec = if (light) snap() else tween(220),
        modifier = modifier,
        label = "galleryBackdrop",
    ) { shown ->
        PaneBackdrop(config[shown], Modifier.fillMaxSize())
    }
}

/**
 * [background]'s picture cropped to fill, darkened as set. [neededPx]: how long the picture's
 * short side must be to stay sharp; by default the screen's long side, so it covers any pane.
 */
@Composable
internal fun PaneBackdrop(background: PaneBackground, modifier: Modifier = Modifier, neededPx: Int? = null) {
    val path = background.imagePath ?: return
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val needed = neededPx ?: with(density) { max(configuration.screenWidthDp, configuration.screenHeightDp).dp.roundToPx() }
    val key = BackgroundBitmaps.Key(path, background.imageVersion, background.blur, needed.coerceAtLeast(1))
    // Keeps the last picture while a new blur is being made: no flash of the plain color.
    val bitmap by produceState(BackgroundBitmaps.cached(key), key) {
        value = BackgroundBitmaps.cached(key) ?: withContext(Dispatchers.IO) { BackgroundBitmaps.load(key) } ?: value
    }
    val image = bitmap ?: return
    val dim = background.dim / 100f
    // Dim via ColorFilter in a single GPU pass instead of overdrawing a translucent black quad.
    val dimFilter = androidx.compose.runtime.remember(dim) {
        if (dim <= 0f) null
        else {
            val scale = (1f - dim).coerceIn(0f, 1f)
            androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                androidx.compose.ui.graphics.ColorMatrix(
                    floatArrayOf(
                        scale, 0f, 0f, 0f, 0f,
                        0f, scale, 0f, 0f, 0f,
                        0f, 0f, scale, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
    }
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = dimFilter,
        modifier = modifier,
    )
}

/**
 * Background pictures made ready to draw: decoded no bigger than needed and blurred once here,
 * not on every frame. Blurred ones are worked on small (the GPU stretches them smoothly), which
 * also works where Android has no blur effect (before 12).
 */
internal object BackgroundBitmaps {
    data class Key(val path: String, val version: Long, val blur: Int, val neededPx: Int)

    /** The strongest blur's radius, as a share of the picture's long side. */
    private const val BLUR_SHARE = 0.05f

    /** Radius, in px, the blur is worked at: the picture is shrunk until its blur is about this. */
    private const val WORK_RADIUS = 6f

    /** Both panes and the settings' previews, bounded by total GPU bytes too. */
    private const val MAX_ENTRIES = 4
    private const val MAX_BYTES = 48L * 1024L * 1024L

    private class CachedEntry(val image: ImageBitmap, val bytes: Long)

    private val cache = object : LinkedHashMap<Key, CachedEntry>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, CachedEntry>?): Boolean = size > MAX_ENTRIES
    }
    private var totalBytes = 0L

    @Synchronized
    fun cached(key: Key): ImageBitmap? = cache[key]?.image

    fun load(key: Key): ImageBitmap? {
        cached(key)?.let { return it }
        val bmp = runCatching { decode(key) }.getOrNull() ?: return null
        val bytes = bmp.allocationByteCount.toLong().coerceAtLeast(1L)
        val image = bmp.asImageBitmap()
        synchronized(this) {
            // Keep at most one size per (path, blur): fold/unfold replaces the previous posture.
            val staleKeys = cache.keys.filter { it != key && it.path == key.path && it.blur == key.blur }
            for (oldKey in staleKeys) {
                cache.remove(oldKey)?.let { totalBytes -= it.bytes }
            }
            cache.remove(key)?.let { totalBytes -= it.bytes }
            while (cache.isNotEmpty() && (cache.size >= MAX_ENTRIES || totalBytes + bytes > MAX_BYTES)) {
                val eldest = cache.entries.iterator().next()
                cache.remove(eldest.key)
                totalBytes -= eldest.value.bytes
            }
            cache[key] = CachedEntry(image, bytes)
            totalBytes += bytes
        }
        return image
    }

    /** Drops everything except the most recently drawn background when the UI goes hidden. */
    @Synchronized
    fun trimHidden() {
        while (cache.size > 2) {
            val eldest = cache.entries.iterator().next()
            cache.remove(eldest.key)
            totalBytes -= eldest.value.bytes
        }
    }

    @Synchronized
    fun clear() {
        cache.clear()
        totalBytes = 0L
    }

    private fun decode(key: Key): Bitmap? {
        if (!File(key.path).isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(key.path, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null
        val long = max(width, height)
        val short = min(width, height)
        // Sharp: the short side as long as needed, so a pane of any shape is covered unstretched.
        var wantedLong = long * min(1f, key.neededPx.toFloat() / short)
        val radius = key.blur / 100f * BLUR_SHARE * long
        if (radius >= 1f) wantedLong = min(wantedLong, long * WORK_RADIUS / radius)
        val targetLong = wantedLong.roundToInt().coerceIn(1, long)

        var sample = 1
        while (long / (sample * 2) >= targetLong) sample *= 2
        var bitmap = BitmapFactory.decodeFile(key.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        // Sampling halves only: the rest of the way by scaling.
        val decodedLong = max(bitmap.width, bitmap.height)
        if (decodedLong > targetLong * 1.05f) {
            val scale = targetLong.toFloat() / decodedLong
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
            if (scaled !== bitmap) bitmap.recycle()
            bitmap = scaled
        }
        if (radius >= 1f) {
            val w = bitmap.width
            val h = bitmap.height
            val r = (radius * max(w, h) / long).roundToInt().coerceIn(1, 64)
            val pixels = IntArray(w * h)
            bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
            bitmap.recycle()
            boxBlur(pixels, w, h, r)
            bitmap = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        }
        // Kept in the GPU's memory, not the app's.
        val hardware = runCatching { bitmap.copy(Bitmap.Config.HARDWARE, false) }.getOrNull()
        if (hardware != null) {
            bitmap.recycle()
            return hardware
        }
        return bitmap
    }

    /** Three box blurs both ways: close to a Gaussian blur of about [r] px. */
    private fun boxBlur(pixels: IntArray, w: Int, h: Int, r: Int) {
        val turned = IntArray(pixels.size)
        repeat(3) {
            blurRowsTurned(pixels, turned, w, h, r)
            blurRowsTurned(turned, pixels, h, w, r)
        }
    }

    /**
     * Box blur along the rows of [src] (w×h), written turned into [dst] (h×w): run twice, it
     * blurs both ways and turns the picture back. Edge pixels repeat past the edges.
     */
    private fun blurRowsTurned(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = 2 * r + 1
        val last = w - 1
        for (y in 0 until h) {
            val row = y * w
            var sa = 0
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val p = src[row + i.coerceIn(0, last)]
                sa += p ushr 24
                sr += (p shr 16) and 0xFF
                sg += (p shr 8) and 0xFF
                sb += p and 0xFF
            }
            for (x in 0 until w) {
                dst[x * h + y] = ((sa / div) shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val pIn = src[row + min(x + r + 1, last)]
                val pOut = src[row + max(x - r, 0)]
                sa += (pIn ushr 24) - (pOut ushr 24)
                sr += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                sg += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                sb += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }
}
