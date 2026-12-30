/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.player.rememberIsMotionReduced
import kotlin.random.Random

/**
 * Northern lights that drift slowly. The graphics chip draws them, on Android 13 and newer. Older
 * phones get a still picture in the same colours.
 *
 * @param isMoving false keeps the lights where they are
 * @param isCard a wider view, for the theme's card in Settings
 * @param isOnBlack leaves out the blue of the sky
 */
@Composable
fun AuroraLights(
    isMoving: Boolean,
    modifier: Modifier = Modifier,
    isCard: Boolean = false,
    isOnBlack: Boolean = false,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Spacer(modifier.stillAurora(isOnBlack))
        return
    }

    var seconds by rememberSaveable { mutableFloatStateOf(START_SECONDS) }
    val runs = isMoving && rememberWhyAuroraRests() == null
    var downscale by remember { mutableFloatStateOf(DOWNSCALE) }
    LaunchedEffect(runs) {
        if (!runs) return@LaunchedEffect
        var drawnAt = withFrameNanos { it }
        var last = drawnAt
        var usualGap = 0f
        var frames = 0
        while (true) {
            withFrameNanos { now ->
                // A phone that can't keep up gets a smaller picture instead of a slow app.
                usualGap += ((now - last).coerceAtMost(MAX_GAP_NANOS) - usualGap) * 0.05f
                last = now
                if (++frames > FRAMES_TO_JUDGE && usualGap > SLOW_GAP_NANOS && downscale < MAX_DOWNSCALE) {
                    downscale += 1f
                    usualGap = 0f
                    frames = 0
                }
                // Sixty pictures a second are smooth. A 120 Hz screen would only cost more battery.
                if (now - drawnAt >= FRAME_NANOS) {
                    val passed = ((now - drawnAt) / 1e9f).coerceAtMost(0.1f)
                    seconds = (seconds + passed * SPEED) % LOOP_SECONDS
                    drawnAt = now
                }
            }
        }
    }
    // A layer of its own, so that a new picture of the lights doesn't make the page over it draw again.
    MovingAurora({ seconds }, { downscale }, isCard, isOnBlack, modifier.graphicsLayer())
}

/** Why this phone keeps the lights still, as a text for the user, or null when they can move. */
@Composable
@StringRes
fun rememberWhyAuroraRests(): Int? {
    val isSavingPower by rememberIsSavingPower()
    return when {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> R.string.aurora_rests_old_android
        isSavingPower -> R.string.aurora_rests_battery_saver
        rememberIsMotionReduced() -> R.string.aurora_rests_animations_off
        else -> null
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun MovingAurora(
    seconds: () -> Float,
    downscale: () -> Float,
    isCard: Boolean,
    isOnBlack: Boolean,
    modifier: Modifier,
) {
    val shader = remember { RuntimeShader(AURORA_SHADER) }
    val small = rememberGraphicsLayer()
    // Without this the layer is only a list of drawing steps, and the shader runs at full size.
    small.compositingStrategy = CompositingStrategy.Offscreen
    // Drawn at a third of the size and stretched. The lights have no hard edges, so it looks the same,
    // and the graphics chip has a ninth of the pixels to work out.
    Spacer(
        modifier
            .drawBehind {
                val shrink = downscale()
                val pixel = size / shrink
                shader.setFloatUniform("R", pixel.width, pixel.height)
                shader.setFloatUniform("T", seconds())
                shader.setFloatUniform("K", if (isCard) 1f else 0f)
                shader.setFloatUniform("D", if (isOnBlack) 1f else 0f)
                val brush = ShaderBrush(shader)
                drawDownscaled(small, shrink) {
                    // Undoes the shrinking, because the shader counts in the small picture's own pixels.
                    // One more pixel each way covers the rounded up edge.
                    scale(shrink, pivot = Offset.Zero) {
                        drawRect(brush, size = Size(pixel.width + 1f, pixel.height + 1f))
                    }
                }
            }
            .stars(if (isCard) CARD_STARS else SKY_STARS),
    )
}

/** Drawn at full size, because a small picture would make them blurry. They fade out further down. */
private fun Modifier.stars(count: Int): Modifier =
    drawWithCache {
        val random = Random(7)
        val stars =
            List(count) {
                val y = random.nextFloat()
                val alpha = (0.15f + 0.45f * random.nextFloat()) * (1f - y)
                Triple(
                    Offset(random.nextFloat() * size.width, y * size.height * 0.6f),
                    (0.4f + 0.5f * random.nextFloat()).dp.toPx(),
                    Color.White.copy(alpha = alpha),
                )
            }
        onDrawBehind { stars.forEach { (at, radius, color) -> drawCircle(color, radius, at) } }
    }

private const val SKY_STARS = 38
private const val CARD_STARS = 16
private const val DOWNSCALE = 3f
private const val MAX_DOWNSCALE = 6f
private const val SPEED = 1.5f
private const val START_SECONDS = 40f

// The waves lose precision when the time gets very large. This is well over an hour.
private const val LOOP_SECONDS = 7200f
private const val FRAME_NANOS = 15_000_000L

// Below about 45 frames a second for a second or two, the lights get smaller.
private const val SLOW_GAP_NANOS = 22_000_000f
private const val MAX_GAP_NANOS = 100_000_000L
private const val FRAMES_TO_JUDGE = 90

@Composable
private fun rememberIsSavingPower(): State<Boolean> {
    val context = LocalContext.current
    val power = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    val isSaving = remember { mutableStateOf(power?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    isSaving.value = power?.isPowerSaveMode == true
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
    return isSaving
}

private fun Modifier.stillAurora(isOnBlack: Boolean): Modifier =
    drawWithCache {
        fun glow(
            color: Color,
            x: Float,
            y: Float,
            radius: Float,
        ) = Brush.radialGradient(
            0f to color,
            0.5f to color.copy(alpha = color.alpha * 0.4f),
            1f to color.copy(alpha = 0f),
            center = Offset(size.width * x, size.height * y),
            radius = size.maxDimension * radius,
        )
        val sky =
            if (isOnBlack) {
                Brush.verticalGradient(listOf(Color.Black, Color.Black))
            } else {
                Brush.verticalGradient(listOf(Color(0xFF03060F), Color(0xFF041116)))
            }
        val lights =
            listOf(
                glow(Color(0xFF6B35C9).copy(alpha = 0.4f), 0.2f, 0.02f, 0.3f),
                glow(Color(0xFF1FBF7A).copy(alpha = 0.5f), 0.75f, 0.18f, 0.32f),
                glow(Color(0xFF0E8A8F).copy(alpha = 0.42f), 0.15f, 0.5f, 0.34f),
                glow(Color(0xFF14A468).copy(alpha = 0.3f), 0.9f, 0.85f, 0.3f),
            )
        onDrawBehind {
            drawRect(sky)
            lights.forEach { drawRect(it) }
        }
    }

// One curtain of light across the whole height. Separate ones above each other look like a stack of
// pictures. It has four soft noises for each pixel, so keep it that cheap.
private const val AURORA_SHADER = """
uniform float2 R;
uniform float T;
uniform float K;
uniform float D;
float h1(float2 p) { p = fract(p * float2(.1031, .1130)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }
float n2(float2 p) { float2 i = floor(p), f = fract(p); f = f * f * f * (f * (f * 6. - 15.) + 10.); return mix(mix(h1(i), h1(i + float2(1., 0.)), f.x), mix(h1(i + float2(0., 1.)), h1(i + 1.), f.x), f.y); }
half4 main(float2 at) {
  float2 uv = at / R;
  float t = T;
  float2 p = K > .5 ? float2(uv.x * 1.9, uv.y * .62 + .12) : uv;
  float far = n2(float2(p.x * 1.3 + 3. - t * .05, p.y * 1.7 + t * .07));
  float bend = .20 * sin(p.x * 3.3 + t * .22 + 2. * far) + .06 * sin(p.x * 7.9 - t * .33) + .55 * (far - .5);
  float s = p.y + (p.x - .5) * .62 + bend;
  float up = .80 - s;
  float veil = smoothstep(-.20, .16, up) * exp(-max(up, 0.) * 1.15);
  float fold = .5 + .5 * sin(s * 7.4 + 1.4 * sin(p.x * 2.6 - t * .2) + far * 3. - t * .16);
  float body = veil * (.50 + .75 * fold * fold) + .16;
  float across = p.x + .13 * (p.x - .5) * (1. - p.y) * 2. + .12 * bend;
  float ray = n2(float2(across * 11., p.y * 1.1 - t * .2));
  float fine = n2(float2(across * 34., p.y * 1.3 + t * .32));
  float glow = smoothstep(.12, .85, n2(float2(p.x * 1.6 - t * .08 + 9., p.y * 2.3 - t * .08)));
  float I = body * (.38 + .72 * ray + .4 * fine * ray) * (.22 + 1.05 * glow) + .10 * glow;
  float m = clamp(.62 - p.y * .85 + .75 * (far - .4) + .25 * fold, 0., 1.);
  float3 c = mix(float3(.03, 1., .46), float3(.05, .66, .80), smoothstep(.05, .5, m));
  c = mix(c, float3(.55, .26, 1.), smoothstep(.42, .95, m));
  float3 lit = 1. - exp(-c * I * (K > .5 ? 1.9 : 1.55));
  float3 base = mix(float3(.010, .022, .060), float3(.016, .066, .088), uv.y) * (1. - D);
  float3 col = base + lit * (K > .5 ? float3(.72, .86, .80) : float3(.50, .54, .56));
  col += (fract(52.9829189 * fract(dot(at, float2(.06711056, .00583715)))) - .5) / 255.;
  return half4(half3(col), 1.);
}
"""
