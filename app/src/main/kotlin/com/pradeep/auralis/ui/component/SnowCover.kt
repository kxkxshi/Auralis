package com.pradeep.auralis.ui.component

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** The snow lying on the floating bars, or null while it isn't snowing. */
val LocalSnowCover = staticCompositionLocalOf<SnowCover?> { null }

/** Keeps the time for the snow on every [snowPile] and draws what is shaken off. */
@Stable
class SnowCover {
    /** Moves on every couple of seconds. The piles only redraw then, not on every frame. */
    internal var step by mutableIntStateOf(0)
        private set
    internal var seconds = 0.0
        private set
    private val puffs = ArrayDeque<SnowPuff>()

    fun advanceTo(seconds: Double) {
        this.seconds = seconds
        step = (seconds / STEP_SECONDS).toInt()
    }

    internal fun add(puff: SnowPuff) {
        if (puffs.size == MAX_PUFFS) puffs.removeFirst()
        puffs += puff
    }

    /** Draws over the whole screen, in the same coordinates as the root of the app. */
    fun drawPuffs(canvas: Canvas, density: Float, paint: Paint) {
        while (puffs.isNotEmpty() && seconds - puffs.first().startSeconds > PUFF_SECONDS) puffs.removeFirst()
        for (puff in puffs) {
            puff.draw(canvas, density, ((seconds - puff.startSeconds) / PUFF_SECONDS).toFloat(), paint)
        }
    }

    private companion object {
        const val STEP_SECONDS = 1.5
        const val MAX_PUFFS = 6
    }
}

private const val PUFF_SECONDS = 0.9f
private const val BITS_PER_PUFF = 26

/** Bits of snow that jump up from [origins], a list of x and y, and fall. */
internal class SnowPuff(val startSeconds: Double, private val origins: FloatArray) {
    private val random = Random(startSeconds.toBits())
    private val speeds = FloatArray(origins.size) { i ->
        if (i % 2 == 0) (random.nextFloat() - 0.5f) * 110f else -(25f + 75f * random.nextFloat())
    }
    private val points = FloatArray(origins.size)

    fun draw(canvas: Canvas, density: Float, progress: Float, paint: Paint) {
        val time = progress.coerceIn(0f, 1f) * PUFF_SECONDS
        for (i in points.indices step 2) {
            points[i] = origins[i] + speeds[i] * density * time
            points[i + 1] = origins[i + 1] + (speeds[i + 1] * time + 170f * time * time) * density
        }
        paint.alpha = ((1f - progress.coerceIn(0f, 1f)) * 235).toInt()
        // The first half as larger bits, the rest as powder.
        val half = points.size / 4 * 2
        paint.strokeWidth = 4.5f * density
        canvas.drawPoints(points, 0, half, paint)
        paint.strokeWidth = 2.2f * density
        canvas.drawPoints(points, half, points.size - half, paint)
    }
}

/**
 * How high the snow lies along the top of a pill of [width] by [height] pixels. It is thin at first,
 * and grows for about a minute and a half from the last time that it was shaken off.
 */
internal class SnowPileShape(val width: Float, height: Float, density: Float) {
    private val radius = height / 2
    private val columns = ceil(width / (3 * density)).toInt().coerceAtLeast(2)
    private val spacing = width / columns
    private val start = radius * EDGE
    private val fullHeights = FloatArray(columns + 1) { i ->
        val x = i * spacing
        // The snow gets thinner towards the ends, where the pill is too steep for it to stay.
        val fromEnd = ((minOf(x, width - x) - start) / (radius * 0.9f)).coerceIn(0f, 1f)
        val taper = fromEnd * fromEnd * (3 - 2 * fromEnd)
        val dp = x / density
        val bumps = 0.68f + 0.2f * sin(dp / 21f + 1.3f) + 0.12f * sin(dp / 8.7f)
        taper * bumps * MAX_HEIGHT_DP * density
    }
    private val clearedAt = DoubleArray(columns + 1) { -START_AGE_SECONDS }

    fun startAt(seconds: Double) = clearedAt.fill(seconds - START_AGE_SECONDS)

    private fun heightAt(i: Int, seconds: Double): Float {
        val age = ((seconds - clearedAt[i]) / GROW_SECONDS).toFloat().coerceIn(0f, 1f)
        return fullHeights[i] * age * (2 - age)
    }

    /** The top edge of the pill itself at column [i]. */
    private fun edgeAt(i: Int): Float {
        val x = i * spacing
        val beyond = radius - minOf(x, width - x)
        return if (beyond <= 0) 0f else radius - sqrt((radius * radius - beyond * beyond).coerceAtLeast(0f))
    }

    fun addTo(path: Path, seconds: Double) {
        var isStarted = false
        for (i in 0..columns) {
            if (fullHeights[i] == 0f) continue
            val y = edgeAt(i) - heightAt(i, seconds)
            if (isStarted) path.lineTo(i * spacing, y) else path.moveTo(i * spacing, y)
            isStarted = true
        }
        // Back along the pill, reaching over its edge a little.
        for (i in columns downTo 0) {
            if (fullHeights[i] != 0f) path.lineTo(i * spacing, edgeAt(i) + 0.22f * heightAt(i, seconds))
        }
        if (isStarted) path.close()
    }

    /** Clears the snow within [reach] of [x], and returns points on what fell off, or null if there was hardly any. */
    fun shake(x: Float, reach: Float, seconds: Double, minHeight: Float): FloatArray? {
        val fallen = mutableListOf<Pair<Float, Float>>()
        for (i in 0..columns) {
            val distance = abs(i * spacing - x) / reach
            if (distance >= 1f) continue
            val height = heightAt(i, seconds)
            if (height >= minHeight && distance < 0.85f) fallen += i * spacing to edgeAt(i) - height * 0.6f
            // Some stays towards the sides, so that the gap has soft edges.
            val kept = ((distance - 0.7f) / 0.3f).coerceIn(0f, 1f)
            val age = (seconds - clearedAt[i]).coerceAtMost(GROW_SECONDS)
            clearedAt[i] = seconds - age * kept
        }
        if (fallen.isEmpty()) return null
        return FloatArray(BITS_PER_PUFF * 2) { i ->
            val (column, top) = fallen[(i / 2 * 7 + i / 2 / fallen.size) % fallen.size]
            if (i % 2 == 0) column else top
        }
    }

    companion object {
        const val MAX_HEIGHT_DP = 11f
        const val GROW_SECONDS = 90.0
        private const val START_AGE_SECONDS = 14.0

        /** The share of the rounded end that stays bare. */
        private const val EDGE = 0.22f
    }
}

/**
 * Lets snow settle on top of a pill-shaped surface while it is snowing, and shakes it off around
 * each touch. Put it before the clip, because the snow lies above the edge.
 */
@Composable
fun Modifier.snowPile(): Modifier {
    val cover = LocalSnowCover.current ?: return this
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pile = remember(cover) { SnowPile(cover) }
    return this
        .onPlaced { pile.coordinates = it }
        .pointerInput(pile) {
            // Only watches, so that the surface still gets its taps and swipes.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pile.shake(down.position.x, reach = 64.dp.toPx(), minHeight = 1.dp.toPx())
            }
        }
        .drawWithContent {
            drawContent()
            val path = pile.pathFor(size.width, size.height, density)
            val brush = Brush.verticalGradient(
                0f to Color.White,
                1f to if (isDark) Color(0xFFC9DBEA) else Color(0xFF9FB9CE),
                startY = -SnowPileShape.MAX_HEIGHT_DP.dp.toPx(),
                endY = 5.dp.toPx(),
            )
            drawPath(path, brush)
        }
}

private class SnowPile(private val cover: SnowCover) {
    var coordinates: LayoutCoordinates? = null
    private var shape: SnowPileShape? = null
    private val path = Path()

    // Read while drawing, so that a shake shows at once.
    private var shakes by mutableIntStateOf(0)

    fun pathFor(width: Float, height: Float, density: Float): Path {
        cover.step
        shakes
        val current = shape?.takeIf { it.width == width }
            ?: SnowPileShape(width, height, density).also {
                it.startAt(cover.seconds)
                shape = it
            }
        path.rewind()
        current.addTo(path, cover.seconds)
        return path
    }

    fun shake(x: Float, reach: Float, minHeight: Float) {
        val origin = coordinates?.takeIf { it.isAttached }?.positionInRoot() ?: Offset.Zero
        val fallen = shape?.shake(x, reach, cover.seconds, minHeight) ?: return
        for (i in fallen.indices) fallen[i] += if (i % 2 == 0) origin.x else origin.y
        cover.add(SnowPuff(cover.seconds, fallen))
        shakes++
    }
}
