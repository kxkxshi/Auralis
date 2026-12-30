/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.ui.component

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.draw.drawBehind
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.pradeep.auralis.constants.BottomSheetAnimationSpec
import com.pradeep.auralis.constants.BottomSheetSoftAnimationSpec
import com.pradeep.auralis.utils.rememberPreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/**
 * Bottom Sheet
 *
 * [keepContent] leaves [content] composed while the sheet is closed, so opening it only has to move
 * it. The content must then pause its own animations while [BottomSheetState.isContentVisible] is
 * false.
 *
 * Modified from [ViMusic](https://github.com/vfsfitvnm/ViMusic)
 */
@Composable
fun BottomSheet(
    state: BottomSheetState,
    modifier: Modifier = Modifier,
    backgroundColor: Color,
    backgroundAlpha: () -> Float = { 1f },
    onDismiss: (() -> Unit)? = null,
    keepContent: Boolean = false,
    growsFrom: SheetCard? = null,
    collapsedContent: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier =
        modifier
            .fillMaxSize()
            .offset {
                val y =
                    (state.expandedBound - state.value)
                        .roundToPx()
                        .coerceAtLeast(0)
                IntOffset(x = 0, y = y)
            }
            .bottomSheetDraggable(state, onDismiss)
            .graphicsLayer {
                when {
                    state.isExpanded -> {
                        clip = true
                        shape = RectangleShape
                    }

                    growsFrom != null -> {
                        // The closed card draws its own shadow outside its shape.
                        clip = state.isOpen
                        shape = growsFrom.shapeAt(state.progress.coerceIn(0f, 1f))
                    }

                    else -> {
                        clip = true
                        shape = SheetShape
                    }
                }
            }.drawBehind {
                // Read here rather than while composing, so dragging the sheet only redraws it.
                if (backgroundColor.isSpecified) {
                    drawRect(
                        color = backgroundColor,
                        alpha = state.progress.coerceIn(0f, 1f) * backgroundAlpha().coerceIn(0f, 1f),
                    )
                }
            },
    ) {
        SheetBackHandler(state)

        val composeContent by remember(state, keepContent) { derivedStateOf { keepContent || state.isOpen } }
        if (composeContent) {
            BoxWithConstraints(
                modifier =
                Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            if (state.isContentVisible) placeable.place(0, 0)
                        }
                    }
                    .graphicsLayer {
                        alpha =
                            if (growsFrom != null) {
                                ((state.progress - 0.1f) * 4).coerceIn(0f, 1f)
                            } else {
                                ((state.progress - 0.25f) * 4).coerceIn(0f, 1f)
                            }
                        // Fade what is drawn directly, without a full-screen buffer in between.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
                content = content,
            )
        }

        val composeCollapsedContent by remember(state, keepContent, onDismiss == null) {
            derivedStateOf { (keepContent || !state.isExpanded) && (onDismiss == null || !state.isDismissed) }
        }
        if (composeCollapsedContent) {
            Box(
                modifier =
                Modifier
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            if (state.isCollapsedContentVisible) placeable.place(0, 0)
                        }
                    }
                    .graphicsLayer {
                        alpha = 1f - (state.progress * 4).coerceAtMost(1f)
                    }.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = state::expandSoft,
                    ).fillMaxWidth()
                    .height(state.collapsedBound),
                content = collapsedContent,
            )
        }
    }
}

/**
 * The closed card at the top of a sheet. While the sheet opens, its outline grows from this card to
 * the whole screen, so that the card itself seems to become the content.
 */
data class SheetCard(
    val margin: Dp,
    val height: Dp,
) {
    internal fun shapeAt(progress: Float): Shape = GrowingShape(this, progress)
}

/** One evenly rounded rectangle, which the GPU can clip to by itself. */
private data class GrowingShape(
    val card: SheetCard,
    val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline =
        with(density) {
            // The sides arrive first and the bottom follows the finger.
            val widened = 1f - (1f - progress) * (1f - progress)
            val margin = card.margin.toPx() * (1f - widened)
            val height = lerp(card.height.toPx(), size.height, progress)
            val radius = lerp(card.height.toPx() / 2, 30.dp.toPx(), widened)
            Outline.Rounded(RoundRect(margin, 0f, size.width - margin, height, CornerRadius(radius)))
        }
}

/**
 * Rounded at the top only, for anything that reaches the bottom of the screen.
 *
 * It is an evenly rounded rectangle whose lower corners lie below the edge. The GPU can clip to that
 * by itself, while a shape with two different kinds of corner is drawn as a mask by the CPU and
 * uploaded again on every frame.
 */
object SheetShape : Shape {
    private val radius = 32.dp

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val radiusPx = with(density) { radius.toPx() }
        return Outline.Rounded(
            RoundRect(0f, 0f, size.width, size.height + radiusPx, CornerRadius(radiusPx)),
        )
    }
}

/** In its own function so that opening and closing the sheet doesn't recompose the sheet. */
@Composable
private fun SheetBackHandler(state: BottomSheetState) {
    if (!state.isCollapsed && !state.isDismissed) {
        BackHandler(onBack = state::collapseSoft)
    }
}

@Stable
class BottomSheetState(
    draggableState: DraggableState,
    private val coroutineScope: CoroutineScope,
    private val animatable: Animatable<Dp, AnimationVector1D>,
    private val onAnchorChanged: (Int) -> Unit,
    collapsedBound: Dp,
) : DraggableState by draggableState {
    var collapsedBound by mutableStateOf(collapsedBound)
        internal set

    val dismissedBound: Dp
        get() = animatable.lowerBound!!

    val expandedBound: Dp
        get() = animatable.upperBound!!

    val value by animatable.asState()

    val isDismissed by derivedStateOf {
        value == animatable.lowerBound!!
    }

    val isCollapsed by derivedStateOf {
        value == this.collapsedBound
    }

    /** True from the moment the sheet starts to open until it is closed again. */
    val isOpen by derivedStateOf {
        value > this.collapsedBound
    }

    /**
     * True once the sheet has opened far enough for its content to fade in. The margin also keeps the
     * content idle when the closed sheet itself moves, such as when the navigation bar slides away.
     */
    val isContentVisible by derivedStateOf {
        value > this.collapsedBound + 100.dp
    }

    /** False once the closed bar has faded out, so that its glass isn't blurred for nothing. */
    val isCollapsedContentVisible by derivedStateOf {
        progress < 0.25f
    }

    val isExpanded by derivedStateOf {
        value == animatable.upperBound
    }

    val progress by derivedStateOf {
        1f - (animatable.upperBound!! - animatable.value) / (animatable.upperBound!! - this.collapsedBound)
    }

    fun collapse(animationSpec: AnimationSpec<Dp>) {
        onAnchorChanged(COLLAPSED_ANCHOR)
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            animatable.animateTo(collapsedBound, animationSpec)
        }
    }

    fun expand(animationSpec: AnimationSpec<Dp>) {
        onAnchorChanged(EXPANDED_ANCHOR)
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            animatable.animateTo(animatable.upperBound!!, animationSpec)
        }
    }

    private fun collapse() {
        collapse(BottomSheetAnimationSpec)
    }

    private fun expand() {
        expand(BottomSheetAnimationSpec)
    }

    fun collapseSoft() {
        collapse(BottomSheetSoftAnimationSpec)
    }

    fun expandSoft() {
        expand(BottomSheetSoftAnimationSpec)
    }

    fun dismiss() {
        onAnchorChanged(DISMISSED_ANCHOR)
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            animatable.animateTo(animatable.lowerBound!!)
        }
    }

    fun snapTo(value: Dp) {
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            animatable.snapTo(value)
        }
    }

    fun performFling(
        velocity: Float,
        onDismiss: (() -> Unit)?,
    ) {
        if (velocity > 250) {
            expand()
        } else if (velocity < -250) {
            if (value < collapsedBound && onDismiss != null) {
                dismiss()
                onDismiss.invoke()
            } else {
                collapse()
            }
        } else {
            val l0 = dismissedBound
            val l1 = (collapsedBound - dismissedBound) / 2
            val l2 = (expandedBound - collapsedBound) / 2
            val l3 = expandedBound

            when (value) {
                in l0..l1 -> {
                    if (onDismiss != null) {
                        dismiss()
                        onDismiss.invoke()
                    } else {
                        collapse()
                    }
                }

                in l1..l2 -> collapse()
                in l2..l3 -> expand()
                else -> Unit
            }
        }
    }

    val preUpPostDownNestedScrollConnection
        get() =
            object : NestedScrollConnection {
                var isTopReached = false

                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (isExpanded && available.y < 0) {
                        isTopReached = false
                    }

                    return if (isTopReached && available.y < 0 && source == NestedScrollSource.UserInput) {
                        dispatchRawDelta(available.y)
                        available
                    } else {
                        Offset.Zero
                    }
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (!isTopReached) {
                        isTopReached = consumed.y == 0f && available.y > 0
                    }

                    return if (isTopReached && source == NestedScrollSource.UserInput) {
                        dispatchRawDelta(available.y)
                        available
                    } else {
                        Offset.Zero
                    }
                }

                override suspend fun onPreFling(available: Velocity): Velocity =
                    if (isTopReached) {
                        val velocity = -available.y
                        performFling(velocity, null)

                        available
                    } else {
                        Velocity.Zero
                    }

                override suspend fun onPostFling(
                    consumed: Velocity,
                    available: Velocity,
                ): Velocity {
                    isTopReached = false
                    return Velocity.Zero
                }
            }
}

const val EXPANDED_ANCHOR = 2
const val COLLAPSED_ANCHOR = 1
const val DISMISSED_ANCHOR = 0

@Composable
fun rememberBottomSheetState(
    dismissedBound: Dp,
    expandedBound: Dp,
    collapsedBound: Dp = dismissedBound,
    initialAnchor: Int = DISMISSED_ANCHOR,
): BottomSheetState {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    var previousAnchor by rememberSaveable {
        mutableIntStateOf(initialAnchor)
    }
    val animatable =
        remember {
            Animatable(0.dp, Dp.VectorConverter)
        }

    val state = remember(dismissedBound, expandedBound, coroutineScope) {
        val initialValue =
            when (previousAnchor) {
                EXPANDED_ANCHOR -> expandedBound
                COLLAPSED_ANCHOR -> collapsedBound
                DISMISSED_ANCHOR -> dismissedBound
                else -> error("Unknown BottomSheet anchor")
            }

        animatable.updateBounds(dismissedBound.coerceAtMost(expandedBound), expandedBound)
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            animatable.animateTo(initialValue, BottomSheetAnimationSpec)
        }

        BottomSheetState(
            draggableState =
            DraggableState { delta ->
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    animatable.snapTo(animatable.value - with(density) { delta.toDp() })
                }
            },
            onAnchorChanged = { previousAnchor = it },
            coroutineScope = coroutineScope,
            animatable = animatable,
            collapsedBound = collapsedBound,
        )
    }

    // Moving the closed position keeps the same state, so whatever holds it isn't rebuilt.
    if (state.collapsedBound != collapsedBound) {
        state.collapsedBound = collapsedBound
        if (previousAnchor == COLLAPSED_ANCHOR) {
            coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                animatable.animateTo(collapsedBound, BottomSheetAnimationSpec)
            }
        }
    }
    return state
}

@Composable
fun Modifier.bottomSheetDraggable(
    state: BottomSheetState,
    onDismiss: (() -> Unit)? = null,
): Modifier {
    return this.pointerInput(state) {
        val velocityTracker = VelocityTracker()

        detectVerticalDragGestures(
            onVerticalDrag = { change, dragAmount ->
                velocityTracker.addPointerInputChange(change)
                state.dispatchRawDelta(dragAmount)
            },
            onDragCancel = {
                velocityTracker.resetTracking()
                state.snapTo(state.collapsedBound)
            },
            onDragEnd = {
                val velocity = -velocityTracker.calculateVelocity().y
                velocityTracker.resetTracking()
                state.performFling(velocity, onDismiss)
            },
        )
    }
}
