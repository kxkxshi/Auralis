/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pradeep.auralis.R
import kotlin.math.roundToInt

/** Where the screen was last touched, so that a menu can grow out of the button that opened it. */
object LastTouch {
    private var position = Offset.Zero
    private var time = 0L

    fun onTouch(event: MotionEvent) {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_UP) {
            position = Offset(event.x, event.y)
            time = SystemClock.uptimeMillis()
        }
    }

    /** Null when the menu was opened another way, such as by a screen reader or a keyboard. */
    fun recent(): Offset? = position.takeIf { SystemClock.uptimeMillis() - time < RECENT_MS }

    private const val RECENT_MS = 1500L
}

/**
 * A floating card that grows out of the button that was tapped, like a drop of liquid, and flows back
 * into it when it closes. Pulling it down also closes it.
 */
@Composable
internal fun GrowingMenu(
    isVisible: Boolean,
    onDismiss: () -> Unit,
    background: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    val grown = remember { Animatable(0f) }
    var isShown by remember { mutableStateOf(isVisible) }
    if (isVisible) isShown = true

    LaunchedEffect(isVisible) {
        if (isVisible) {
            grown.animateTo(1f, spring(dampingRatio = 0.74f, stiffness = 340f))
        } else {
            grown.animateTo(0f, spring(stiffness = 700f, visibilityThreshold = 0.01f))
            isShown = false
        }
    }
    if (!isShown) return

    if (isVisible) BackHandler(onBack = onDismiss)

    val pull = remember { PullToClose() }
    // Asked for once per opening: a tap inside the open menu must not move it.
    val opened = remember { mutableStateOf(LastTouch.recent()) }
    LaunchedEffect(isVisible) { if (isVisible) pull.reset() }

    var area by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Unspecified) }

    val scrim = MaterialTheme.colorScheme.scrim
    val menuTitle = stringResource(R.string.options)
    val closeLabel = stringResource(R.string.close)
    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                drawRect(scrim, alpha = 0.34f * grown.value.coerceIn(0f, 1f))
                drawContent()
            }
            .pointerInput(onDismiss) { detectTapGestures { onDismiss() } }
            .semantics { onClick(closeLabel) { onDismiss(); true } }
            .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
            .padding(14.dp)
            .onPlaced { area = it.positionInWindow() },
    ) {
        val border = glassBorder()
        val shape = remember { DropShape { grown.value.coerceIn(0f, 1f) to origin } }
        Column(
            Modifier
                .layout { measurable, constraints ->
                    val width = minOf(constraints.maxWidth, 420.dp.roundToPx())
                    val placeable =
                        measurable.measure(
                            Constraints(width, width, 0, (constraints.maxHeight * MAX_HEIGHT).roundToInt()),
                        )
                    val free = constraints.maxHeight - placeable.height
                    val from =
                        (opened.value?.minus(area))
                            ?: Offset(constraints.maxWidth / 2f, constraints.maxHeight.toFloat())
                    // The same share of the card lies above the finger as of the screen, so the card
                    // always fits and always touches the button.
                    val share = (from.y / constraints.maxHeight).coerceIn(0f, 1f)
                    val y = (from.y - placeable.height * share).roundToInt().coerceIn(0, free)
                    val x =
                        (from.x - width * (from.x / constraints.maxWidth).coerceIn(0f, 1f))
                            .roundToInt()
                            .coerceIn(0, constraints.maxWidth - width)
                    origin = Offset(from.x - x, from.y - y)
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(x, y) }
                }.graphicsLayer {
                    val over = (grown.value - 1f).coerceAtLeast(0f)
                    transformOrigin =
                        if (size.width > 0f && origin != Offset.Unspecified) {
                            TransformOrigin(origin.x / size.width, origin.y / size.height)
                        } else {
                            TransformOrigin.Center
                        }
                    scaleX = 1f + over * 0.35f
                    scaleY = 1f + over * 0.7f
                    translationY = pull.offset
                    clip = true
                    this.shape = shape
                }.background(background)
                .drawWithContent {
                    drawContent()
                    drawOutline(
                        outline = shape.createOutline(size, layoutDirection, this),
                        brush = border.brush,
                        style = Stroke(border.width.toPx() * 2),
                    )
                }
                // Taps between the rows must not reach the scrim.
                .pointerInput(Unit) { detectTapGestures { } }
                .nestedScroll(remember(onDismiss) { pull.connection(onDismiss) })
                .draggable(
                    state = rememberDraggableState { pull.drag(it) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { if (pull.shouldClose(it)) onDismiss() else pull.settle() },
                ).semantics { paneTitle = menuTitle }
                .graphicsLayer {
                    // The rows arrive once there is room for them.
                    alpha = ((grown.value - 0.3f) / 0.5f).coerceIn(0f, 1f)
                    val scale = lerp(0.9f, 1f, grown.value.coerceIn(0f, 1f))
                    scaleX = scale
                    scaleY = scale
                }.padding(14.dp)
                .fillMaxWidth(),
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                GlassSheetTheme { content() }
            }
        }
    }
}

private const val MAX_HEIGHT = 0.8f

/** A rounded rectangle that swells from a small drop at the button to the whole card. */
private class DropShape(
    private val state: () -> Pair<Float, Offset>,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val (progress, from) = state()
        val radius = with(density) { 30.dp.toPx() }
        if (progress >= 1f || from == Offset.Unspecified) {
            return Outline.Rounded(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius)))
        }
        val drop = with(density) { 20.dp.toPx() }
        val x = from.x.coerceIn(drop, size.width - drop)
        val y = from.y.coerceIn(minOf(drop, size.height / 2), maxOf(size.height - drop, size.height / 2))
        // It widens a little before it gets taller, the way a drop spreads.
        val wide = 1f - (1f - progress) * (1f - progress)
        val left = lerp(x - drop, 0f, wide)
        val right = lerp(x + drop, size.width, wide)
        val top = lerp(y - drop, 0f, progress)
        val bottom = lerp(y + drop, size.height, progress)
        val corner = minOf(lerp(drop * 1.6f, radius, progress), (bottom - top) / 2, (right - left) / 2)
        return Outline.Rounded(RoundRect(left, top, right, bottom, CornerRadius(corner)))
    }
}

/** Lets a card follow the finger down, whether the finger is on the card or on a list inside it. */
private class PullToClose {
    var offset by mutableFloatStateOf(0f)
        private set

    fun reset() {
        offset = 0f
    }

    fun drag(delta: Float) {
        offset = (offset + delta).coerceAtLeast(0f)
    }

    fun shouldClose(velocity: Float) = offset > CLOSE_DISTANCE || (offset > 0f && velocity > CLOSE_VELOCITY)

    suspend fun settle() {
        Animatable(offset).animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) {
            offset = value
        }
    }

    fun connection(onDismiss: () -> Unit) =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (offset == 0f || available.y >= 0f) return Offset.Zero
                val before = offset
                drag(available.y)
                return Offset(0f, offset - before)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                drag(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset == 0f) return Velocity.Zero
                if (shouldClose(available.y)) onDismiss() else settle()
                return available
            }
        }

    private companion object {
        const val CLOSE_DISTANCE = 240f
        const val CLOSE_VELOCITY = 1200f
    }
}
