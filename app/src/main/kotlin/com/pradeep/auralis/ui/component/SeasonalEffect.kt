package com.pradeep.auralis.ui.component

import android.animation.ValueAnimator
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
 * It rests while the app isn't on screen, and is hidden in battery saver mode and when animations
 * are turned off on the phone.
 */
@Composable
fun SeasonalEffect(type: SeasonalEffectType, modifier: Modifier = Modifier) {
    if (isPowerSaveMode() || !ValueAnimator.areAnimatorsEnabled()) return

    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = withFrameNanos { it }
            while (true) {
                withFrameNanos { now ->
                    if (now - last >= MIN_FRAME_NANOS) {
                        elapsedNanos += now - last
                        last = now
                    }
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val painter = remember(type, isDark) {
        when (type) {
            SeasonalEffectType.Snow -> SnowPainter(isDark)
            SeasonalEffectType.Sparkles -> SparklePainter(isDark)
            SeasonalEffectType.Fireworks -> FireworkPainter(isDark)
        }
    }
    // The time is only read while drawing, and in its own layer, so nothing else is redone per frame.
    Spacer(
        modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawBehind {
                val seconds = elapsedNanos / 1e9
                drawIntoCanvas { painter.draw(it.nativeCanvas, size.width, size.height, density, seconds) }
            },
    )
}

@Composable
private fun isPowerSaveMode(): Boolean {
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

/**
 * Draws a moment of an effect. Everything is worked out from the time, so an effect can run forever
 * without keeping track of anything. Dots of one kind are drawn together in a single call.
 */
internal interface EffectPainter {
    fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double)
}

private const val TWO_PI = 2 * PI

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
internal class SnowPainter(isDark: Boolean) : EffectPainter {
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

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double) {
        depths.forEachIndexed { i, depth ->
            val dots = points[i]
            flakes[i].forEachIndexed { j, flake ->
                dots[2 * j] = xOf(flake, width, depth.swayDp * density, seconds)
                dots[2 * j + 1] = yOf(flake, height, depth.sizeDp * density, depth.fallSeconds, seconds)
            }
            paint.strokeWidth = depth.sizeDp * density
            paint.setOpacity(depth.opacity)
            canvas.drawPoints(dots, paint)
        }

        paint.strokeWidth = 1.1f * density
        paint.setOpacity(0.75f)
        crystals.forEachIndexed { i, crystal ->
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

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double) {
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
            canvas.drawPoints(points, paint)
        }
    }
}

/** Fireworks that open one after another in the upper part of the screen. */
internal class FireworkPainter(isDark: Boolean) : EffectPainter {
    private val launchers = 3
    private val rings = 2
    private val sparks = 22
    private val points = FloatArray(sparks * 2)
    private val colors =
        if (isDark) {
            intArrayOf(0xFFFFD98A.toInt(), 0xFFFF8FA3.toInt(), 0xFF9CC9FF.toInt(), 0xFFB9F6CA.toInt())
        } else {
            intArrayOf(0xFFB97F0E.toInt(), 0xFFC2344D.toInt(), 0xFF2F6FB5.toInt(), 0xFF2E8B57.toInt())
        }
    private val paint = roundPaint(colors[0])

    override fun draw(canvas: Canvas, width: Float, height: Float, density: Float, seconds: Double) {
        repeat(launchers) { launcher ->
            val turns = seconds / PERIOD_SECONDS + launcher.toDouble() / launchers
            val progress = fraction(turns) * PERIOD_SECONDS / BURST_SECONDS
            if (progress >= 1f) return@repeat
            val random = Random(floor(turns).toInt() * launchers + launcher)
            val centerX = (0.15f + 0.7f * random.nextFloat()) * width
            val centerY = (0.1f + 0.35f * random.nextFloat()) * height
            val reach = (70f + 50f * random.nextFloat()) * density
            val spread = 1f - (1f - progress).pow(3)
            paint.color = colors[random.nextInt(colors.size)]
            paint.setOpacity(0.9f * (1f - progress).pow(1.4f))
            repeat(rings) { ring ->
                val radius = reach * spread * (1f - 0.42f * ring)
                repeat(sparks) { i ->
                    val angle = TWO_PI * (i + 0.5 * ring) / sparks
                    points[2 * i] = centerX + radius * cos(angle).toFloat()
                    points[2 * i + 1] = centerY + radius * sin(angle).toFloat() + 34f * density * progress * progress
                }
                paint.strokeWidth = (3.2f - 0.8f * ring) * density * (1f - 0.5f * progress)
                canvas.drawPoints(points, paint)
            }
        }
    }

    private companion object {
        const val PERIOD_SECONDS = 4.5f
        const val BURST_SECONDS = 2.2f
    }
}
