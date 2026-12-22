package com.pradeep.auralis.ui.component

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

/** Content recorded by [recordBackdrop] so that glass drawn on top of it can show it blurred. */
class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/** Draws the content as usual and keeps it available to [backdrop]. */
fun Modifier.recordBackdrop(backdrop: GlassBackdrop): Modifier =
    this
        .onPlaced { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }

/**
 * Draws the part of [backdrop] behind this element, blurred and bent at the edges.
 *
 * The blur runs on a copy a sixth of the size in each direction. That also keeps the blur radius in
 * the range the GPU handles in two passes; a wider one costs extra passes to shrink and stretch.
 * It runs again on every frame of a scroll, and at full size it can use up the whole frame.
 */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
internal fun Modifier.drawBlurredBackdrop(
    backdrop: GlassBackdrop,
    blurRadius: Dp,
    refractionHeight: Dp,
    refractionAmount: Dp,
): Modifier {
    val small = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            small.renderEffect =
                glassEffect(
                    size = size / GLASS_DOWNSCALE,
                    blur = blurRadius.toPx() / GLASS_DOWNSCALE,
                    refractionHeight = refractionHeight.toPx() / GLASS_DOWNSCALE,
                    refractionAmount = refractionAmount.toPx() / GLASS_DOWNSCALE,
                ).asComposeRenderEffect()
            onDrawBehind {
                drawDownscaled(small, GLASS_DOWNSCALE) {
                    val offset = backdrop.origin - origin
                    translate(offset.x, offset.y) { drawLayer(backdrop.layer) }
                }
            }
        }
}

/** Records [block] into [layer] at 1/[downscale] of its size, then draws it stretched back out. */
internal fun DrawScope.drawDownscaled(
    layer: GraphicsLayer,
    downscale: Float,
    block: DrawScope.() -> Unit,
) {
    val smallSize =
        IntSize(
            ceil(size.width / downscale).toInt().coerceAtLeast(1),
            ceil(size.height / downscale).toInt().coerceAtLeast(1),
        )
    layer.record(size = smallSize) {
        scale(1f / downscale, pivot = Offset.Zero, block = block)
    }
    scale(downscale, pivot = Offset.Zero) { drawLayer(layer) }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun glassEffect(
    size: Size,
    blur: Float,
    refractionHeight: Float,
    refractionAmount: Float,
): RenderEffect {
    val saturation = ColorMatrix().apply { setSaturation(1.5f) }
    val frosted =
        RenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(saturation),
            RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP),
        )
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return frosted

    val lens =
        RuntimeShader(LENS_SHADER).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("depth", refractionHeight)
            setFloatUniform("amount", refractionAmount)
        }
    return RenderEffect.createChainEffect(
        RenderEffect.createRuntimeShaderEffect(lens, "content"),
        frosted,
    )
}

private const val GLASS_DOWNSCALE = 6f

/** Bends the content inwards near the edge of a pill, the way thick curved glass does. */
private const val LENS_SHADER = """
uniform shader content;
uniform float2 size;
uniform float depth;
uniform float amount;

half4 main(float2 p) {
    float radius = min(size.x, size.y) * 0.5;
    float2 fromCenter = p - size * 0.5;
    float2 q = abs(fromCenter) - (size * 0.5 - radius);
    float2 corner = max(q, 0.0);
    float inside = radius - length(corner) - min(max(q.x, q.y), 0.0);
    if (inside >= depth) return content.eval(p);

    float2 normal = length(corner) > 0.001
        ? normalize(corner)
        : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    normal *= sign(fromCenter);
    float t = 1.0 - clamp(inside / depth, 0.0, 1.0);
    float bend = (1.0 - sqrt(1.0 - t * t)) * amount;
    return content.eval(clamp(p - normal * bend, float2(0.5), size - 0.5));
}
"""
