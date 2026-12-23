package com.pradeep.auralis.ui.component

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.os.PowerManager
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** The moving effects a special theme can have. The ids are shared with the server's `config.js`. */
enum class SeasonalEffectType(val id: String) {
    Snow("snow"),
    Sparkles("sparkles"),
    Fireworks("fireworks"),
    Party("party"),
    ;

    companion object {
        fun of(id: String): SeasonalEffectType? = entries.find { it.id == id }
    }
}

/** Updating at most 60 times a second leaves the rest of a fast screen's time to scrolling. */
private const val MIN_FRAME_NANOS = 15_000_000L

/**
 * Plays [type] over the whole screen for as long as it is shown. Taps go through to the app.
 *
 * It rests while the app isn't on screen, and shows fewer things on a phone that can't keep up.
 * [snowCover] gets the time for the snow on the bars.
 */
@Composable
fun SeasonalEffect(type: SeasonalEffectType, snowCover: SnowCover?, modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedNanos by remember { mutableLongStateOf(0L) }
    val pace = remember { EffectPace() }
    LaunchedEffect(lifecycleOwner, snowCover) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = withFrameNanos { it }
            pace.restart()
            while (true) {
                withFrameNanos { now ->
                    if (now - last >= MIN_FRAME_NANOS) {
                        elapsedNanos += now - last
                        pace.onFrame(now - last)
                        snowCover?.advanceTo(elapsedNanos / 1e9)
                        last = now
                    }
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val painter = remember(type, isDark, snowCover) {
        when (type) {
            SeasonalEffectType.Snow -> SnowPainter(isDark, snowCover)
            SeasonalEffectType.Sparkles -> SparklePainter(isDark)
            SeasonalEffectType.Fireworks -> FireworkPainter(isDark)
            SeasonalEffectType.Party -> PartyPainter(isDark)
        }
    }
    // The time is only read while drawing, and in its own layer, so nothing else is redone per frame.
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawBehind {
                val seconds = elapsedNanos / 1e9
                drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height, density, seconds, pace.amount) }
            },
    )
}

@Composable
internal fun isPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val powerManager = remember { context.getSystemService<PowerManager>() }
    var isOn by remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                isOn = powerManager?.isPowerSaveMode == true
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { context.unregisterReceiver(receiver) }
    }
    return isOn
}

/** Watches how smoothly frames follow each other, and lowers the [amount] of an effect when they don't. */
internal class EffectPace {
    /** The share of flakes, sparkles or confetti to draw. It never goes up again, so that it can't flicker. */
    var amount = 1f
        private set
    private var frames = 0
    private var totalNanos = 0L

    /** Skips the first frames, because opening the app is slow on every phone. */
    fun restart() {
        frames = -WINDOW
        totalNanos = 0
    }

    fun onFrame(nanos: Long) {
        frames++
        if (frames <= 0) return
        totalNanos += nanos
        if (frames < WINDOW) return
        if (totalNanos / frames > SLOW_FRAME_NANOS) amount = (amount * 0.7f).coerceAtLeast(MIN_AMOUNT)
        frames = 0
        totalNanos = 0
    }

    private companion object {
        const val WINDOW = 120
        const val SLOW_FRAME_NANOS = 21_000_000L
        const val MIN_AMOUNT = 0.35f
    }
}

/**
 * Draws a moment of an effect. Everything is worked out from the time, so an effect can run forever
 * without keeping track of anything. Dots of one kind are drawn together in a single call.
 * [draw] shows only a part of them when its amount is below 1.
 */
internal interface EffectPainter {
    fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double, amount: Float)
}

private const val TWO_PI = 2 * PI

private fun countOf(all: Int, amount: Float): Int = ceil(all * amount).toInt()

/** The part after the decimal point, also for negative numbers. */
private fun fraction(value: Double): Float = (value - floor(value)).toFloat()

private fun roundPaint(color: Int) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }

private fun Paint.setOpacity(opacity: Float) {
    alpha = (opacity.coerceIn(0f, 1f) * 255).toInt()
}

/** Soft snow in three depths, with a few snow crystals turning among it. */
internal class SnowPainter(isDark: Boolean, private val cover: SnowCover?) : EffectPainter {
    private class Depth(val count: Int, val sizeDp: Float, val fallSeconds: Float, val swayDp: Float, val opacity: Float)

    private class Flake(random: Random) {
        val x = random.nextFloat()
        val start = random.nextFloat()
        val speed = 0.8f + 0.4f * random.nextFloat()
        val phase = random.nextFloat()
    }

    private val depths = listOf(
        Depth(count = 34, sizeDp = 2f, fallSeconds = 19f, swayDp = 8f, opacity = 0.45f),
        Depth(count = 22, sizeDp = 3.5f, fallSeconds = 13f, swayDp = 14f, opacity = 0.65f),
        Depth(count = 9, sizeDp = 5.5f, fallSeconds = 9.5f, swayDp = 20f, opacity = 0.8f),
    )
    private val random = Random(24)
    private val flakes = depths.map { depth -> List(depth.count) { Flake(random) } }
    private val points = depths.map { FloatArray(it.count * 2) }
    private val crystals = List(7) { Flake(random) }

    // White snow can't be seen on a light screen.
    private val paint = roundPaint(if (isDark) 0xFFFFFFFF.toInt() else 0xFF8FA9BF.toInt())

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double, amount: Float) {
        depths.forEachIndexed { i, depth ->
            val dots = points[i]
            flakes[i].forEachIndexed { j, flake ->
                dots[2 * j] = xOf(flake, width, depth.swayDp * density, seconds)
                dots[2 * j + 1] = yOf(flake, height, depth.sizeDp * density, depth.fallSeconds, seconds)
            }
            paint.strokeWidth = depth.sizeDp * density
            paint.setOpacity(depth.opacity)
            canvas.drawPoints(dots, 0, countOf(depth.count, amount) * 2, paint)
        }

        paint.strokeWidth = 1.1f * density
        paint.setOpacity(0.75f)
        crystals.take(countOf(crystals.size, amount)).forEachIndexed { i, crystal ->
            val radius = (5.5f + 1.2f * (i % 3)) * density
            canvas.save()
            canvas.translate(
                xOf(crystal, width, 18f * density, seconds),
                yOf(crystal, height, radius * 2, 15f, seconds),
            )
            canvas.rotate(360f * fraction(seconds / 14 * crystal.speed + crystal.phase))
            canvas.scale(radius, radius)
            paint.strokeWidth = 1.1f * density / radius
            canvas.drawLines(CRYSTAL, paint)
            canvas.restore()
        }
        cover?.drawPuffs(canvas, density, paint)
    }

    private fun xOf(flake: Flake, width: Float, sway: Float, seconds: Double): Float =
        flake.x * width + sway * sin(TWO_PI * fraction(seconds / 7 * flake.speed + flake.phase)).toFloat()

    private fun yOf(flake: Flake, height: Float, margin: Float, fallSeconds: Float, seconds: Double): Float =
        fraction(flake.start + seconds * flake.speed / fallSeconds) * (height + 2 * margin) - margin

    private companion object {
        /** Six arms with two small branches each, one unit long. */
        val CRYSTAL: FloatArray = buildList {
            repeat(6) { arm ->
                val angle = TWO_PI * arm / 6
                val x = cos(angle).toFloat()
                val y = sin(angle).toFloat()
                addAll(listOf(0f, 0f, x, y))
                for (side in listOf(-1, 1)) {
                    val branch = angle + side * PI / 4
                    addAll(
                        listOf(
                            x * 0.55f,
                            y * 0.55f,
                            x * 0.55f + 0.32f * cos(branch).toFloat(),
                            y * 0.55f + 0.32f * sin(branch).toFloat(),
                        ),
                    )
                }
            }
        }.toFloatArray()
    }
}

/** Golden dust that rises slowly and glitters. */
internal class SparklePainter(isDark: Boolean) : EffectPainter {
    private val groups = 6
    private val perGroup = 9
    private val random = Random(7)
    private val seeds = FloatArray(groups * perGroup * 3) { random.nextFloat() }
    private val points = FloatArray(perGroup * 2)
    private val paint = roundPaint(if (isDark) 0xFFFFD98A.toInt() else 0xFFC08A1E.toInt())

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double, amount: Float) {
        repeat(groups) { group ->
            repeat(perGroup) { i ->
                val seed = (group * perGroup + i) * 3
                val sway = sin(TWO_PI * fraction(seconds / 9 + seeds[seed + 2])).toFloat()
                points[2 * i] = seeds[seed] * width + sway * 10f * density
                points[2 * i + 1] =
                    (1f - fraction(seeds[seed + 1] + seconds * (0.7 + 0.6 * seeds[seed + 2]) / 26)) * height
            }
            val glitter = (0.5 + 0.5 * sin(TWO_PI * fraction(seconds / (2.2 + 0.35 * group) + group / 6.0))).toFloat()
            paint.strokeWidth = (1.8f + 0.5f * (group % 3)) * density
            paint.setOpacity(0.12f + 0.75f * glitter)
            canvas.drawPoints(points, 0, countOf(perGroup, amount) * 2, paint)
        }
    }
}

/** Fireworks that open one after another in the upper part of the screen. */
internal class FireworkPainter(isDark: Boolean) : EffectPainter {
    private val launchers = 3
    private val sparks = 46
    private val trails = FloatArray(sparks * 4)
    private val tips = FloatArray(sparks * 2)
    private val colors =
        if (isDark) {
            intArrayOf(0xFFFFD98A.toInt(), 0xFFFF8FA3.toInt(), 0xFF9CC9FF.toInt(), 0xFFB9F6CA.toInt())
        } else {
            intArrayOf(0xFFB97F0E.toInt(), 0xFFC2344D.toInt(), 0xFF2F6FB5.toInt(), 0xFF2E8B57.toInt())
        }
    private val paint = roundPaint(colors[0])

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double, amount: Float) {
        repeat(launchers) { launcher ->
            val turns = seconds / PERIOD_SECONDS + launcher.toDouble() / launchers
            val progress = fraction(turns) * PERIOD_SECONDS / BURST_SECONDS
            if (progress >= 1f) return@repeat
            // The same burst gets the same numbers in every frame.
            val random = Random(floor(turns).toInt() * launchers + launcher)
            val centerX = (0.15f + 0.7f * random.nextFloat()) * width
            val centerY = (0.1f + 0.35f * random.nextFloat()) * height
            val reach = (85f + 55f * random.nextFloat()) * density
            paint.color = colors[random.nextInt(colors.size)]

            val head = opening(progress)
            val tail = opening((progress - 0.14f).coerceAtLeast(0f))
            val fall = 40f * density * progress * progress
            repeat(sparks) { i ->
                val angle = TWO_PI * (i + 0.8 * random.nextFloat()) / sparks
                // More sparks far out than close by, like a ball seen from the side.
                val distance = reach * (0.35f + 0.65f * random.nextFloat().pow(0.45f))
                val x = cos(angle).toFloat() * distance
                val y = sin(angle).toFloat() * distance
                trails[4 * i] = centerX + x * tail
                trails[4 * i + 1] = centerY + y * tail + fall * 0.7f
                trails[4 * i + 2] = centerX + x * head
                trails[4 * i + 3] = centerY + y * head + fall
                tips[2 * i] = trails[4 * i + 2]
                tips[2 * i + 1] = trails[4 * i + 3]
            }
            val fade = (1f - progress).pow(0.7f)
            paint.strokeWidth = 1.3f * density
            paint.setOpacity(0.45f * fade)
            canvas.drawLines(trails, paint)
            paint.strokeWidth = 2.8f * density
            paint.setOpacity(0.95f * fade)
            canvas.drawPoints(tips, paint)
        }
    }

    /** Fast at first, then slowing down. */
    private fun opening(progress: Float): Float = 1f - (1f - progress).pow(3)

    private companion object {
        const val PERIOD_SECONDS = 4.5f
        const val BURST_SECONDS = 2.2f
    }
}

/** Paper confetti that tumbles down, and balloons that rise past it. */
internal class PartyPainter(isDark: Boolean) : EffectPainter {
    private class Item(random: Random, val color: Int) {
        val x = random.nextFloat()
        val start = random.nextFloat()
        val speed = 0.8f + 0.4f * random.nextFloat()
        val phase = random.nextFloat()
    }

    private val random = Random(26)
    private val confettiColors =
        intArrayOf(0xFFFFD166.toInt(), 0xFFB388FF.toInt(), 0xFFFF80AB.toInt(), 0xFF80DEEA.toInt(), 0xFFFFF3D6.toInt())
    private val balloonColors = intArrayOf(0xFFE9B949.toInt(), 0xFF8E5CF0.toInt(), 0xFFE8609A.toInt())
    private val confetti = List(44) { Item(random, confettiColors[it % confettiColors.size]) }
    private val balloons = List(6) { Item(random, balloonColors[it % balloonColors.size]) }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val string = roundPaint(if (isDark) 0xFFFFFFFF.toInt() else 0xFF6B5B7B.toInt())

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double, amount: Float) {
        balloons.forEachIndexed { i, balloon ->
            val radius = (15f + 3f * (i % 3)) * density
            val margin = radius * 5
            val sway = sin(TWO_PI * fraction(seconds / 6 * balloon.speed + balloon.phase)).toFloat()
            // Spread out evenly, so that they don't bunch up in front of the content.
            val x = (i + 0.25f + 0.5f * balloon.x) / balloons.size * width + sway * 12f * density
            val rise = fraction(i * 0.37 + seconds * balloon.speed / 24)
            drawBalloon(canvas, x, height + margin - rise * (height + 2 * margin), radius, sway, balloon.color, density)
        }
        confetti.take(countOf(confetti.size, amount)).forEach { piece ->
            val margin = 10f * density
            val sway = sin(TWO_PI * fraction(seconds / 4 * piece.speed + piece.phase)).toFloat()
            canvas.save()
            canvas.translate(
                piece.x * width + sway * 16f * density,
                fraction(piece.start + seconds * piece.speed / 10) * (height + 2 * margin) - margin,
            )
            canvas.rotate(360f * fraction(seconds / 3 * piece.speed + piece.phase))
            // Narrowing and widening looks like a piece of paper turning over.
            val turn = cos(TWO_PI * fraction(seconds / 1.7 * piece.speed + piece.phase)).toFloat()
            fill.color = piece.color
            fill.setOpacity(0.85f)
            canvas.drawRect(-3.5f * density, -2.2f * density * turn, 3.5f * density, 2.2f * density * turn, fill)
            canvas.restore()
        }
    }

    private fun drawBalloon(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        sway: Float,
        color: Int,
        density: Float,
    ) {
        canvas.save()
        canvas.translate(x, y)
        canvas.rotate(sway * 5f)
        string.strokeWidth = density
        string.setOpacity(0.35f)
        canvas.drawLine(0f, radius * 1.2f, -sway * radius * 0.4f, radius * 3.4f, string)
        fill.color = color
        fill.setOpacity(0.8f)
        canvas.drawOval(-radius, -radius * 1.2f, radius, radius * 1.2f, fill)
        canvas.drawCircle(0f, radius * 1.24f, radius * 0.12f, fill)
        fill.color = 0xFFFFFFFF.toInt()
        fill.setOpacity(0.35f)
        canvas.drawOval(-radius * 0.6f, -radius * 0.85f, -radius * 0.2f, -radius * 0.25f, fill)
        canvas.restore()
    }
}
