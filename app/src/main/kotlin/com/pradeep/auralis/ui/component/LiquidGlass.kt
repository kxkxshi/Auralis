package com.pradeep.auralis.ui.component

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/**
 * The recorded screen content that [liquidGlass] refracts.
 *
 * Only provide this to composables drawn on top of the recorded content. A glass surface inside
 * the content it samples would draw itself recursively, so content uses [glassPanel] instead.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<GlassBackdrop?> { null }

/** Whether the user has the liquid glass look turned on. */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }

/** Real-time blur needs RenderEffect, which arrived in Android 12. */
val supportsGlassBlur: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

private val ColorScheme.isDark: Boolean
    get() = background.luminance() < 0.5f

/**
 * Floating glass: blurs and bends whatever scrolls behind it. Meant for the few surfaces that float
 * above the content (navigation bar, mini player, top bar buttons), not for list items.
 *
 * [fill] replaces the theme's own tint, and must let what is behind it through.
 *
 * Falls back to a solid surface on Android 11 and older, or when the effect is turned off.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    blurRadius: Dp = 10.dp,
    refractionHeight: Dp = 16.dp,
    refractionAmount: Dp = 32.dp,
    fill: Brush? = null,
): Modifier {
    val colorScheme = MaterialTheme.colorScheme
    val backdrop = LocalGlassBackdrop.current

    if (!LocalLiquidGlassEnabled.current || backdrop == null || !supportsGlassBlur) {
        return this
            .clip(shape)
            .background(colorScheme.surfaceContainer)
            .border(glassBorder(), shape)
    }

    val tint =
        fill ?: remember(colorScheme.background, colorScheme.primaryContainer) {
            if (colorScheme.isDark) {
                Brush.verticalGradient(
                    listOf(
                        lerp(colorScheme.background, colorScheme.primaryContainer, 0.65f).copy(alpha = 0.66f),
                        lerp(colorScheme.background, colorScheme.primaryContainer, 0.2f).copy(alpha = 0.76f),
                    ),
                )
            } else {
                SolidColor(Color.White.copy(alpha = 0.6f))
            }
        }
    return this
        .dropShadow(shape, FloatingShadow)
        .clip(shape)
        .drawBlurredBackdrop(backdrop, blurRadius, refractionHeight, refractionAmount)
        .drawBehind {
            drawRect(tint)
            drawRect(GlassSheen)
        }
        .border(glassBorder(), shape)
}

private val FloatingShadow = Shadow(radius = 20.dp, color = Color.Black.copy(alpha = 0.22f))

private val GlassSheen =
    Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.10f),
        0.5f to Color.White.copy(alpha = 0.02f),
        1f to Color.White.copy(alpha = 0.05f),
    )

/**
 * Glass look for surfaces inside scrolling content: a translucent fill with a lit edge and no blur,
 * so any number of them can scroll without costing frames.
 *
 * @param base the light that tints the glass; pass the text colour when sitting on artwork
 * @param tint colour mixed under the glass, for selected or accented surfaces
 */
@Composable
fun Modifier.glassPanel(
    shape: Shape,
    base: Color = MaterialTheme.colorScheme.onSurface,
    tint: Color = Color.Unspecified,
): Modifier {
    val fill =
        remember(base) {
            if (base.luminance() < 0.5f) {
                // A light app: dark glass would only look dirty on it, so the glass is milky white.
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.82f), Color.White.copy(alpha = 0.58f)))
            } else {
                Brush.verticalGradient(listOf(base.copy(alpha = 0.13f), base.copy(alpha = 0.05f)))
            }
        }
    return this
        .clip(shape)
        .then(if (tint.isSpecified) Modifier.background(tint) else Modifier)
        .background(fill)
        .border(glassBorder(base), shape)
}

/** The even fill of glass where many pieces must match, such as the rows of one panel. */
@Composable
fun glassFill(): Color {
    val base = MaterialTheme.colorScheme.onSurface
    return if (base.luminance() < 0.5f) Color.White.copy(alpha = 0.7f) else base.copy(alpha = 0.085f)
}

/** The lit edge of a glass surface: bright at the top left, fading, then catching light again. */
@Composable
fun glassBorder(base: Color = MaterialTheme.colorScheme.onSurface): BorderStroke =
    remember(base) {
        val strength = if (base.luminance() < 0.5f) 0.5f else 1f
        BorderStroke(
            width = 0.8.dp,
            brush =
                Brush.linearGradient(
                    0f to base.copy(alpha = 0.30f * strength),
                    0.45f to base.copy(alpha = 0.06f * strength),
                    1f to base.copy(alpha = 0.16f * strength),
                ),
        )
    }

/** Soft pools of theme colour behind every screen, giving the glass something to pick up. */
@Composable
fun Modifier.ambientBackground(pureBlack: Boolean): Modifier {
    if (pureBlack) return background(Color.Black)

    val colorScheme = MaterialTheme.colorScheme
    val base = colorScheme.background
    if (!LocalLiquidGlassEnabled.current) return background(base)

    // The theme changes with each song's artwork, so fade these in the draw phase, off recomposition.
    val fade = spring<Color>(stiffness = Spring.StiffnessLow)
    val isDark = colorScheme.isDark
    val baseColor = animateColorAsState(base, fade, label = "ambientBase")
    val top =
        animateColorAsState(
            if (isDark) colorScheme.primaryContainer.copy(alpha = 0.95f) else colorScheme.secondary.copy(alpha = 0.16f),
            fade,
            label = "ambientTop",
        )
    val side =
        animateColorAsState(
            if (isDark) colorScheme.primaryContainer.copy(alpha = 0.6f) else colorScheme.primary.copy(alpha = 0.07f),
            fade,
            label = "ambientSide",
        )
    val bottom =
        animateColorAsState(
            if (isDark) Color.Transparent else colorScheme.tertiary.copy(alpha = 0.14f),
            fade,
            label = "ambientBottom",
        )

    // Three full-screen gradients are slow to repaint on every frame of a scroll, so paint them once
    // on a tiny image and stretch it. Half-float colours keep the stretched gradient free of bands.
    return drawWithCache {
        val smallSize =
            Size(
                ceil(size.width / AMBIENT_DOWNSCALE).coerceAtLeast(1f),
                ceil(size.height / AMBIENT_DOWNSCALE).coerceAtLeast(1f),
            )
        val image = ImageBitmap(smallSize.width.toInt(), smallSize.height.toInt(), ImageBitmapConfig.F16)

        fun DrawScope.drawPool(color: Color, x: Float, y: Float, radius: Float) =
            drawRect(
                Brush.radialGradient(
                    0f to color,
                    0.5f to color.copy(alpha = color.alpha * 0.42f),
                    1f to color.copy(alpha = 0f),
                    center = Offset(size.width * x, size.height * y),
                    radius = size.maxDimension * radius,
                ),
            )

        CanvasDrawScope().draw(this, layoutDirection, Canvas(image), smallSize) {
            drawRect(baseColor.value)
            drawPool(top.value, 1f, 0f, 0.46f)
            drawPool(side.value, 0f, 0.62f, 0.44f)
            drawPool(bottom.value, 0.35f, 1.05f, 0.5f)
        }
        val fullSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
        onDrawBehind {
            drawImage(image, dstSize = fullSize, filterQuality = FilterQuality.Low)
        }
    }
}

private const val AMBIENT_DOWNSCALE = 16f

/**
 * Holds the app and frosts it while a menu or sheet is open on top.
 *
 * [overlayVisible] is read in here, so opening a menu doesn't recompose [content].
 */
@Composable
fun FrostedWhileCovered(
    overlayVisible: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val canFrost = LocalLiquidGlassEnabled.current && supportsGlassBlur
    val progress =
        animateFloatAsState(
            targetValue = if (canFrost && overlayVisible()) 1f else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "overlayFrost",
        )
    val sharp = rememberGraphicsLayer()
    val frosted = rememberGraphicsLayer()
    Box(
        modifier = Modifier
            .fillMaxSize()
            // A screen reader must not wander behind an open menu.
            .then(if (overlayVisible()) Modifier.clearAndSetSemantics { } else Modifier)
            .drawWithCache {
                val radius = 24.dp.toPx() / FROST_DOWNSCALE
                frosted.renderEffect = if (canFrost) BlurEffect(radius, radius, TileMode.Clamp) else null
                onDrawWithContent {
                    val amount = progress.value.coerceIn(0f, 1f)
                    if (amount == 0f) {
                        drawContent()
                    } else {
                        sharp.record { this@onDrawWithContent.drawContent() }
                        if (amount < 1f) drawLayer(sharp)
                        frosted.alpha = amount
                        drawDownscaled(frosted, FROST_DOWNSCALE) { drawLayer(sharp) }
                    }
                }
            },
    ) {
        content()
    }
}

/** The frost fades in at a fixed strength on a small copy; growing a full-screen blur drops frames. */
private const val FROST_DOWNSCALE = 8f

/** Container colour for sheets that sit over an app frosted by [FrostedWhileCovered]. */
@Composable
fun glassSheetColor(): Color {
    val colorScheme = MaterialTheme.colorScheme
    if (!LocalLiquidGlassEnabled.current || !supportsGlassBlur) return colorScheme.surface
    return if (colorScheme.isDark) {
        Color.White.copy(alpha = 0.05f).compositeOver(colorScheme.surface).copy(alpha = 0.72f)
    } else {
        colorScheme.surface.copy(alpha = 0.78f)
    }
}

/**
 * Makes the rows and cards inside a glass sheet translucent, so they don't paint solid blocks over
 * it. Dialog and dropdown colours are left alone because those open in windows of their own.
 */
@Composable
fun GlassSheetTheme(content: @Composable () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val onGlass = colorScheme.onSurface
    MaterialTheme(
        colorScheme =
            colorScheme.copy(
                surface = Color.Transparent,
                surfaceVariant = if (colorScheme.isDark) onGlass.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.6f),
                surfaceContainerLow = if (colorScheme.isDark) onGlass.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.6f),
            ),
        content = content,
    )
}

/** Blurs whatever is behind the current dialog window, on devices that support it. */
@Composable
fun FrostBehindDialog() {
    if (!LocalLiquidGlassEnabled.current || !supportsGlassBlur) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    LaunchedEffect(window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 48 }
        }
    }
}

/** Covers the whole page with frosted glass, for something that opens on top of it. */
@Composable
fun Modifier.frostedPage(pureBlack: Boolean): Modifier {
    if (pureBlack) return background(Color.Black)
    val backdrop = LocalGlassBackdrop.current
    if (!LocalLiquidGlassEnabled.current || backdrop == null || !supportsGlassBlur) return ambientBackground(false)
    return this
        .drawBlurredBackdrop(backdrop, blurRadius = 28.dp, refractionHeight = 0.dp, refractionAmount = 0.dp)
        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
}

/** Clears a top app bar's own fill. Pair with [topBarScrim], which keeps the title readable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopAppBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
    )

/** Fades content out as it scrolls under a top app bar, instead of cutting it off at a hard edge. */
@Composable
fun Modifier.topBarScrim(): Modifier {
    val color = MaterialTheme.colorScheme.background
    return background(
        Brush.verticalGradient(
            0f to color.copy(alpha = 0.96f),
            0.6f to color.copy(alpha = 0.88f),
            1f to color.copy(alpha = 0f),
        ),
    )
}

/** Shrinks slightly while pressed and springs back, without recomposing the caller. */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.92f,
): Modifier {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(interactionSource, pressedScale) {
        interactionSource.interactions
            .filterIsInstance<PressInteraction>()
            .collectLatest { interaction ->
                val squeeze = spring<Float>(stiffness = Spring.StiffnessHigh)
                if (interaction is PressInteraction.Press) {
                    scale.animateTo(pressedScale, squeeze)
                } else {
                    // A quick tap releases before the squeeze is visible, so finish it first.
                    if (interaction is PressInteraction.Release) scale.animateTo(pressedScale, squeeze)
                    scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                }
            }
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** A clickable that answers with a springy squeeze instead of a ripple. Put it before the fill. */
@Composable
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.9f,
    role: Role? = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    return this
        .pressScale(interactionSource, pressedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
        )
}
