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
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.kyant.backdrop.BackdropEffectScope
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

/**
 * The recorded screen content that [liquidGlass] refracts.
 *
 * Only provide this to composables drawn on top of the recorded content. A glass surface inside
 * the content it samples would draw itself recursively, so content uses [glassPanel] instead.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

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
 * Falls back to a solid surface on Android 11 and older, or when the effect is turned off.
 */
@Composable
fun Modifier.liquidGlass(
    shape: CornerBasedShape,
    blurRadius: Dp = 10.dp,
    refractionHeight: Dp = 16.dp,
    refractionAmount: Dp = 32.dp,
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
        if (colorScheme.isDark) {
            colorScheme.background.copy(alpha = 0.55f)
        } else {
            Color.White.copy(alpha = 0.6f)
        }
    val shapeProvider = remember(shape) { { shape } }
    val effects: BackdropEffectScope.() -> Unit =
        remember(blurRadius, refractionHeight, refractionAmount) {
            {
                vibrancy()
                blur(blurRadius.toPx())
                // Does nothing below Android 13, where runtime shaders are unavailable.
                lens(refractionHeight.toPx(), refractionAmount.toPx())
            }
        }

    return this.drawBackdrop(
        backdrop = backdrop,
        shape = shapeProvider,
        effects = effects,
        shadow = FloatingShadow,
        onDrawSurface = {
            drawRect(tint)
            drawRect(GlassSheen)
        },
    )
}

private val FloatingShadow = { Shadow(radius = 20.dp, color = Color.Black.copy(alpha = 0.22f)) }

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
            Brush.verticalGradient(listOf(base.copy(alpha = 0.10f), base.copy(alpha = 0.05f)))
        }
    return this
        .clip(shape)
        .then(if (tint.isSpecified) Modifier.background(tint) else Modifier)
        .background(fill)
        .border(glassBorder(base), shape)
}

/** The lit edge of a glass surface: bright at the top left, fading, then catching light again. */
@Composable
fun glassBorder(base: Color = MaterialTheme.colorScheme.onSurface): BorderStroke =
    remember(base) {
        BorderStroke(
            width = 0.8.dp,
            brush =
                Brush.linearGradient(
                    0f to base.copy(alpha = 0.30f),
                    0.45f to base.copy(alpha = 0.06f),
                    1f to base.copy(alpha = 0.16f),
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
            if (isDark) colorScheme.primaryContainer.copy(alpha = 0.6f) else colorScheme.secondary.copy(alpha = 0.16f),
            fade,
            label = "ambientTop",
        )
    val side =
        animateColorAsState(
            colorScheme.primary.copy(alpha = if (isDark) 0.15f else 0.07f),
            fade,
            label = "ambientSide",
        )
    val bottom =
        animateColorAsState(
            if (isDark) colorScheme.primaryContainer.copy(alpha = 0.45f) else colorScheme.tertiary.copy(alpha = 0.14f),
            fade,
            label = "ambientBottom",
        )

    return drawWithCache {
        fun pool(color: Color, x: Float, y: Float, radius: Float) =
            Brush.radialGradient(
                0f to color,
                0.5f to color.copy(alpha = color.alpha * 0.35f),
                1f to color.copy(alpha = 0f),
                center = Offset(size.width * x, size.height * y),
                radius = size.maxDimension * radius,
            )

        val pools =
            listOf(
                pool(top.value, 0.05f, 0.0f, 0.55f),
                pool(side.value, 1.05f, 0.28f, 0.42f),
                pool(bottom.value, 0.35f, 1.05f, 0.5f),
            )
        onDrawBehind {
            drawRect(baseColor.value)
            pools.forEach { drawRect(it) }
        }
    }
}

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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val radius = progress.value * 24.dp.toPx()
                renderEffect = if (radius >= 1f) BlurEffect(radius, radius, TileMode.Clamp) else null
            },
    ) {
        content()
    }
}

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
                surfaceVariant = onGlass.copy(alpha = 0.09f),
                surfaceContainerLow = onGlass.copy(alpha = 0.07f),
            ),
        content = content,
    )
}

/** Blurs whatever is behind the current dialog window, on devices that support it. */
@Composable
fun FrostBehindDialog() {
    if (!LocalLiquidGlassEnabled.current || !supportsGlassBlur) return
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 48 }
        }
    }
}

/** Clears a top app bar's own fill. Pair with [topBarScrim], which keeps the title readable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopAppBarColors(): TopAppBarColors =
    TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        scrolledContainerColor = Color.Transparent,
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
