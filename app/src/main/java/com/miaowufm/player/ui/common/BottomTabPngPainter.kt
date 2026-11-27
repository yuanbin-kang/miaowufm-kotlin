package com.miaowufm.player.ui.common

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Decodes a 512px bottom-tab master without resource density scaling, then creates the one exact
 * device-size bitmap Compose will draw. The final premultiplied-alpha Gaussian blend smooths every
 * transparent/non-transparent boundary, including cutouts and separate strokes inside an icon.
 */
@Composable
fun rememberAntialiasedBottomTabPngPainter(
    @DrawableRes iconRes: Int,
    iconSize: Dp
): Painter {
    val resources = LocalContext.current.resources
    val targetSizePx = with(LocalDensity.current) { iconSize.roundToPx().coerceAtLeast(1) }
    return remember(resources, iconRes, targetSizePx) {
        BitmapPainter(
            image = decodeAndSmoothBottomTabPng(resources, iconRes, targetSizePx).asImageBitmap(),
            filterQuality = FilterQuality.High
        )
    }
}

private fun decodeAndSmoothBottomTabPng(
    resources: Resources,
    @DrawableRes iconRes: Int,
    targetSizePx: Int
): Bitmap {
    val source = requireNotNull(
        BitmapFactory.decodeResource(
            resources,
            iconRes,
            BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        )
    ) { "Unable to decode bottom tab PNG resource=$iconRes" }
    val scaled = scaleInFilteredSteps(source, targetSizePx)
    if (scaled !== source) source.recycle()
    return smoothAllAlphaEdges(scaled)
}

private fun scaleInFilteredSteps(source: Bitmap, targetSizePx: Int): Bitmap {
    var current = source
    while (current.width != targetSizePx || current.height != targetSizePx) {
        val nextWidth = nextDimension(current.width, targetSizePx)
        val nextHeight = nextDimension(current.height, targetSizePx)
        val next = Bitmap.createScaledBitmap(current, nextWidth, nextHeight, true)
        if (current !== source) current.recycle()
        current = next
    }
    return current
}

private fun nextDimension(current: Int, target: Int): Int =
    if (current > target) max(target, (current + 1) / 2) else target

private fun smoothAllAlphaEdges(source: Bitmap): Bitmap {
    val width = source.width
    val height = source.height
    if (width < 2 || height < 2) return source

    val sourcePixels = IntArray(width * height)
    source.getPixels(sourcePixels, 0, width, 0, 0, width, height)
    val smoothedPixels = IntArray(sourcePixels.size)
    val kernel = intArrayOf(1, 2, 1, 2, 4, 2, 1, 2, 1)

    for (y in 0 until height) {
        for (x in 0 until width) {
            var blurredAlpha = 0f
            var blurredRed = 0f
            var blurredGreen = 0f
            var blurredBlue = 0f
            var kernelIndex = 0
            for (offsetY in -1..1) {
                val sampleY = y + offsetY
                for (offsetX in -1..1) {
                    val weight = kernel[kernelIndex++].toFloat()
                    val sampleX = x + offsetX
                    if (sampleX !in 0 until width || sampleY !in 0 until height) continue
                    val color = sourcePixels[sampleY * width + sampleX]
                    val alpha = (color ushr 24).toFloat()
                    blurredAlpha += alpha * weight
                    // Convert to premultiplied components before filtering. Transparent RGB cannot
                    // leak into an edge, so every independent glyph stays halo-free on dark UI.
                    blurredRed += ((color ushr 16 and 0xFF) * alpha / 255f) * weight
                    blurredGreen += ((color ushr 8 and 0xFF) * alpha / 255f) * weight
                    blurredBlue += ((color and 0xFF) * alpha / 255f) * weight
                }
            }

            val original = sourcePixels[y * width + x]
            val originalAlpha = (original ushr 24).toFloat()
            val originalRed = (original ushr 16 and 0xFF) * originalAlpha / 255f
            val originalGreen = (original ushr 8 and 0xFF) * originalAlpha / 255f
            val originalBlue = (original and 0xFF) * originalAlpha / 255f

            val finalAlpha = originalAlpha * 0.55f + (blurredAlpha / 16f) * 0.45f
            val finalRed = originalRed * 0.55f + (blurredRed / 16f) * 0.45f
            val finalGreen = originalGreen * 0.55f + (blurredGreen / 16f) * 0.45f
            val finalBlue = originalBlue * 0.55f + (blurredBlue / 16f) * 0.45f
            smoothedPixels[y * width + x] = packUnpremultiplied(finalAlpha, finalRed, finalGreen, finalBlue)
        }
    }

    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { result ->
        result.setPixels(smoothedPixels, 0, width, 0, 0, width, height)
        source.recycle()
    }
}

private fun packUnpremultiplied(alpha: Float, red: Float, green: Float, blue: Float): Int {
    val alphaInt = alpha.roundToInt().coerceIn(0, 255)
    if (alphaInt == 0) return 0
    fun channel(component: Float): Int =
        (component * 255f / alpha).roundToInt().coerceIn(0, 255)
    return (alphaInt shl 24) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
}
