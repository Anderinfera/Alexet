package dev.ander.alexet.ui.editor

import dev.ander.alexet.data.BlurConfig
import dev.ander.alexet.data.BlurType
import dev.ander.alexet.data.CropRect
import dev.ander.alexet.data.ImageEditEngine
import dev.ander.alexet.data.NormPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoEditorRegressionTest {

    @Test
    fun parseExactAspectRatioRejectsNonFiniteAndExtremeRatios() {
        // 50-digit strings overflow Float to Infinity -> Infinity/Infinity = NaN
        val huge = "9".repeat(50)
        assertNull(parseExactAspectRatio(huge, huge))
        assertNull(parseExactAspectRatio(huge, "1"))
        assertNull(parseExactAspectRatio("1", huge))
        assertNull(parseExactAspectRatio("0", "9"))
        assertNull(parseExactAspectRatio("16", "0"))
        assertNull(parseExactAspectRatio("", "9"))
        // Extreme ratios outside 0.05..20 freeze crop handles
        assertNull(parseExactAspectRatio("1", "500"))
        assertNull(parseExactAspectRatio("500", "1"))

        assertEquals(16f / 9f, parseExactAspectRatio("16", "9")!!, 0.0001f)
        assertEquals(1920f / 1080f, parseExactAspectRatio("1920", "1080")!!, 0.0001f)
        assertNotNull(parseExactAspectRatio("1", "20"))
        assertNotNull(parseExactAspectRatio("20", "1"))
    }

    @Test
    fun computeAspectCropHandlesNaNAndInfinitySafely() {
        assertEquals(CropRect(0f, 0f, 1f, 1f), computeAspectCrop(1f, Float.NaN))
        assertEquals(CropRect(0f, 0f, 1f, 1f), computeAspectCrop(1f, Float.POSITIVE_INFINITY))
        assertEquals(CropRect(0f, 0f, 1f, 1f), computeAspectCrop(Float.NaN, 16f / 9f))
    }

    @Test
    fun resizeLockedAspectCropRespondsToVerticalDragAndClampsEdges() {
        val imageAspect = 1f
        val targetRatio = 16f / 9f
        val initial = computeAspectCrop(imageAspect, targetRatio)

        // Pure vertical upward drag on BOTTOM_RIGHT must shrink crop while keeping 16:9 ratio
        val shrunk = resizeLockedAspectCrop(
            c = initial,
            handle = DragHandle.BOTTOM_RIGHT,
            dNormX = 0f,
            dNormY = -0.2f,
            imageAspect = imageAspect,
            targetRatio = targetRatio,
        )
        assertTrue(shrunk.bottom < initial.bottom)
        assertTrue(shrunk.right < initial.right)
        assertEquals(targetRatio, (shrunk.right - shrunk.left) / (shrunk.bottom - shrunk.top) * imageAspect, 0.005f)

        // Fast drag past bottom edge must clamp cleanly to bottom = 1f instead of dropping the drag
        val startMid = CropRect(left = 0f, top = 0.5f, right = 0.5f, bottom = 0.5f + 0.5f / targetRatio)
        val clamped = resizeLockedAspectCrop(
            c = startMid,
            handle = DragHandle.BOTTOM_RIGHT,
            dNormX = 0f,
            dNormY = 0.8f,
            imageAspect = imageAspect,
            targetRatio = targetRatio,
        )
        assertEquals(1f, clamped.bottom, 0.001f)
        assertTrue(clamped.right <= 1f)
        assertEquals(targetRatio, (clamped.right - clamped.left) / (clamped.bottom - clamped.top) * imageAspect, 0.005f)

        // Shrinking aggressively enforces minNorm on both width and height
        val tiny = resizeLockedAspectCrop(
            c = initial,
            handle = DragHandle.BOTTOM_RIGHT,
            dNormX = -0.95f,
            dNormY = -0.95f,
            imageAspect = imageAspect,
            targetRatio = targetRatio,
            minNorm = 0.08f,
        )
        assertTrue(tiny.right - tiny.left >= 0.079f)
        assertTrue(tiny.bottom - tiny.top >= 0.079f)
    }

    @Test
    fun remapBlurForCropSkipsBlurNoneAndClampsActiveBlur() {
        val sub = CropRect(left = 0f, top = 0f, right = 0.25f, bottom = 0.25f)

        // BlurType.NONE must not be mutated by crop remapping
        val noneBlur = BlurConfig(type = BlurType.NONE, radius = 25f, focusCenter = NormPoint(0.5f, 0.5f), focusSize = 0.3f)
        assertEquals(noneBlur, remapBlurForCrop(noneBlur, sub, imageAspect = 1f))

        // Active blur must clamp radius (0..100), focusSize (BLUR_FOCUS_MIN..BLUR_FOCUS_MAX), focusCenter (0..1)
        val activeBlur = BlurConfig(type = BlurType.RADIAL, radius = 40f, focusCenter = NormPoint(0.8f, 0.8f), focusSize = 0.5f)
        val remapped = remapBlurForCrop(activeBlur, sub, imageAspect = 1f)
        assertTrue(remapped.radius in 0f..100f)
        assertTrue(remapped.focusSize in ImageEditEngine.BLUR_FOCUS_MIN..ImageEditEngine.BLUR_FOCUS_MAX)
        assertTrue(remapped.focusCenter.x in 0f..1f)
        assertTrue(remapped.focusCenter.y in 0f..1f)
    }
}
