package com.pradeep.auralis.ui.component

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Scale
import coil3.size.Size
import coil3.transform.Transformation

/**
 * Artwork that is blurred once, on a tiny copy, when it loads. A live blur over the full picture has
 * to run again on every frame that the picture moves.
 *
 * @param radius how far to blur, as a fraction of the picture's width
 */
@Composable
fun rememberBlurredArtwork(
    data: Any?,
    radius: Float,
): ImageRequest {
    val context = LocalContext.current
    return remember(context, data, radius) {
        ImageRequest
            .Builder(context)
            .data(data)
            .size(BLURRED_SIZE)
            .scale(Scale.FILL)
            .allowHardware(false)
            .transformations(SmallBlur((radius * BLURRED_SIZE).toInt().coerceAtLeast(1)))
            .build()
    }
}

private const val BLURRED_SIZE = 96

private class SmallBlur(private val radius: Int) : Transformation() {
    override val cacheKey = "smallBlur-$BLURRED_SIZE-$radius"

    override suspend fun transform(
        input: Bitmap,
        size: Size,
    ): Bitmap {
        val ratio = BLURRED_SIZE / maxOf(input.width, input.height).toFloat()
        val width = (input.width * ratio).toInt().coerceAtLeast(1)
        val height = (input.height * ratio).toInt().coerceAtLeast(1)
        val small = input.scale(width, height)
        var pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        // Three box blurs are close to a gaussian one.
        val boxRadius = (radius / 2).coerceAtLeast(1)
        repeat(3) {
            pixels = boxBlurAndTranspose(pixels, width, height, boxRadius)
            pixels = boxBlurAndTranspose(pixels, height, width, boxRadius)
        }
        return createBitmap(width, height).apply { setPixels(pixels, 0, width, 0, 0, width, height) }
    }
}

/** Blurs each row and returns the picture with rows and columns swapped, ready for the other direction. */
internal fun boxBlurAndTranspose(
    source: IntArray,
    width: Int,
    height: Int,
    radius: Int,
): IntArray {
    val result = IntArray(source.size)
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val row = y * width
        for (x in 0 until width) {
            var a = 0
            var r = 0
            var g = 0
            var b = 0
            for (offset in -radius..radius) {
                val color = source[row + (x + offset).coerceIn(0, width - 1)]
                a += color ushr 24
                r += color shr 16 and 0xFF
                g += color shr 8 and 0xFF
                b += color and 0xFF
            }
            result[x * height + y] =
                (a / window shl 24) or (r / window shl 16) or (g / window shl 8) or (b / window)
        }
    }
    return result
}
