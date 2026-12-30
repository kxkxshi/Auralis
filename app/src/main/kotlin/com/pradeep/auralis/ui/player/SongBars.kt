package com.pradeep.auralis.ui.player

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.glassPanel
import com.pradeep.auralis.utils.makeTimeString
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** Where the song is, for everything that shows or moves it. All reads are safe while drawing. */
class SongProgress(
    private val position: () -> Long,
    private val dragged: () -> Long?,
    val duration: Long,
    private val onDrag: (Long) -> Unit,
    private val onDragEnd: () -> Unit,
) {
    val hasDuration: Boolean get() = duration > 0

    val shown: Long
        get() = (dragged() ?: position()).coerceIn(0L, duration.coerceAtLeast(0L))

    val fraction: Float
        get() = if (hasDuration) (shown.toFloat() / duration).coerceIn(0f, 1f) else 0f

    fun dragTo(positionMs: Long) {
        if (hasDuration) onDrag(positionMs.coerceIn(0L, duration))
    }

    fun endDrag() = onDragEnd()
}

/** True when the phone is set to remove animations. */
@Composable
internal fun rememberIsMotionReduced(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Moves the song by dragging sideways, starting from where it is, so that it never jumps to the
 * finger. Vertical drags are left to the sheet.
 *
 * @param msPerPx how far one pixel moves the song, given the width that can be dragged over
 */
internal fun Modifier.songDrag(
    progress: SongProgress,
    msPerPx: Density.(widthPx: Int) -> Float,
): Modifier =
    composed {
        val current by rememberUpdatedState(progress)
        val direction = LocalLayoutDirection.current
        pointerInput(direction) {
            var start = 0L
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = {
                    start = current.shown
                    moved = 0f
                },
                onDragCancel = { current.endDrag() },
                onDragEnd = { current.endDrag() },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    moved += if (direction == LayoutDirection.Rtl) -amount else amount
                    current.dragTo(start + (moved * msPerPx(size.width)).toLong())
                },
            )
        }
    }

/** Lets screen readers read and move the song. */
@Composable
internal fun Modifier.songSemantics(progress: SongProgress): Modifier {
    val label = stringResource(R.string.song_position)
    val current by rememberUpdatedState(progress)
    // Once a second is enough for a screen reader.
    val seconds by remember { derivedStateOf { current.shown / 1000 } }
    val end = progress.duration.coerceAtLeast(1L).toFloat()
    return semantics {
        contentDescription = label
        stateDescription = makeTimeString(seconds * 1000)
        progressBarRangeInfo = ProgressBarRangeInfo((seconds * 1000f).coerceIn(0f, end), 0f..end)
        setProgress { target ->
            current.dragTo(target.toLong())
            current.endDrag()
            true
        }
    }
}

/** The line that crosses the cover where the song is, with a soft glow. */
internal fun DrawScope.drawCoverLine(x: Float) {
    val glow = 16.dp.toPx()
    drawRect(
        brush = Brush.horizontalGradient(
            0f to Color.White.copy(alpha = 0f),
            0.5f to Color.White.copy(alpha = 0.34f),
            1f to Color.White.copy(alpha = 0f),
            startX = x - glow,
            endX = x + glow,
        ),
        topLeft = Offset(x - glow, 0f),
        size = Size(glow * 2, size.height),
    )
    val width = 2.dp.toPx()
    drawRect(Color.White, Offset(x - width / 2, 0f), Size(width, size.height))
}

/** "0:53 of 2:48" on glass. It follows the line and stops at the edges of the screen. */
@Composable
internal fun CoverTimePill(
    progress: SongProgress,
    modifier: Modifier = Modifier,
) {
    val time by remember(progress) { derivedStateOf { makeTimeString(progress.shown) } }
    Box(modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints.copy(minWidth = 0))
                    layout(constraints.maxWidth, placeable.height) {
                        val margin = 14.dp.roundToPx()
                        val line = (progress.fraction * (constraints.maxWidth + margin * 2)).roundToInt() - margin
                        val x = (line - placeable.width / 2).coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                        placeable.placeRelative(x, 0)
                    }
                }
                .drawBehind {
                    drawRoundRect(PillShade, cornerRadius = CornerRadius(size.height / 2))
                }
                .glassPanel(RoundedCornerShape(50), base = Color.White)
                .padding(horizontal = 18.dp, vertical = 10.dp),
        ) {
            Text(
                text = time,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = Color.White,
            )
            Text(
                text = " " + stringResource(R.string.of_duration, makeTimeString(progress.duration.coerceAtLeast(0))),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

private val PillShade = Color(0xFF0B1114).copy(alpha = 0.5f)

/**
 * The part of the song that has played, as liquid that fills the glass panel from the left. Its edge
 * waves gently while music plays.
 */
@Composable
internal fun LiquidFill(
    progress: SongProgress,
    color: Color,
    isMoving: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = rememberWavePhase(isMoving)
    val calm = remember { Animatable(if (isMoving) 1f else 0.45f) }
    LaunchedEffect(isMoving) { calm.animateTo(if (isMoving) 1f else 0.45f, spring(stiffness = 60f)) }
    val front = remember { Path() }
    val back = remember { Path() }
    Box(
        modifier
            .fillMaxSize()
            .clipToBounds()
            .drawBehind {
                val x = mirrored(progress.fraction * size.width)
                val swell = 6.dp.toPx() * calm.value
                back.wave(this, x, swell * 0.9f, waves = 1.7f, phase = -phase.floatValue * 0.7f + 1.4f, shift = 5.dp.toPx())
                drawPath(back, color.copy(alpha = 0.42f))
                front.wave(this, x, swell, waves = 1.35f, phase = phase.floatValue, shift = 0f)
                drawPath(front, color)
                drawPath(front, Color.White.copy(alpha = 0.42f), style = Stroke(1.5.dp.toPx()))
                drawRect(LiquidDepth)
            },
    )
}

private val LiquidDepth =
    Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.10f),
        0.3f to Color.Black.copy(alpha = 0.06f),
        1f to Color.Black.copy(alpha = 0.36f),
    )

private fun DrawScope.mirrored(x: Float): Float =
    if (layoutDirection == LayoutDirection.Rtl) size.width - x else x

private fun Path.wave(scope: DrawScope, x: Float, swell: Float, waves: Float, phase: Float, shift: Float) {
    val size = scope.size
    val isRtl = scope.layoutDirection == LayoutDirection.Rtl
    // Just outside the panel, so that the outline of the far side is never seen.
    val far = if (isRtl) size.width + 20f else -20f
    val step = size.height / 40
    rewind()
    moveTo(far, -20f)
    for (i in -1..41) {
        val y = i * step
        val offset = swell * sin(y / size.height * waves * 2 * PI.toFloat() + phase)
        lineTo(x + offset + if (isRtl) -shift else shift, y)
    }
    lineTo(far, size.height + 20f)
    close()
}

/** Runs only while something moves, because it asks for every frame. */
@Composable
private fun rememberWavePhase(isMoving: Boolean): FloatState {
    val phase = remember { mutableFloatStateOf(0f) }
    val isReduced = rememberIsMotionReduced()
    LaunchedEffect(isMoving, isReduced) {
        if (!isMoving || isReduced) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val seconds = ((now - last) / 1e9f).coerceAtMost(0.1f)
                last = now
                phase.floatValue = (phase.floatValue + seconds * 1.7f) % (20 * PI.toFloat())
            }
        }
    }
    return phase
}

/** The handle on the liquid's edge, with the times below it. */
@Composable
internal fun LiquidGrip(
    progress: SongProgress,
    panelPadding: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(76.dp)
            .songSemantics(progress)
            .songDrag(progress) { width -> progress.duration / width.toFloat() }
            .drawBehind {
                val inset = panelPadding.toPx()
                val x = mirrored(progress.fraction * (size.width + inset * 2) - inset)
                val grip = Size(13.dp.toPx(), 40.dp.toPx())
                val left = (x - grip.width / 2).coerceIn(0f, size.width - grip.width)
                drawRoundRect(
                    Color.Black.copy(alpha = 0.18f),
                    Offset(left - 1.dp.toPx(), 9.dp.toPx()),
                    Size(grip.width + 2.dp.toPx(), grip.height + 3.dp.toPx()),
                    CornerRadius(8.dp.toPx()),
                )
                drawRoundRect(Color.White, Offset(left, 8.dp.toPx()), grip, CornerRadius(grip.width / 2))
            },
    ) {
        SongTimes(progress, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
internal fun SongTimes(progress: SongProgress, modifier: Modifier = Modifier) {
    val time by remember(progress) { derivedStateOf { makeTimeString(progress.shown) } }
    val style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
    Row(modifier.fillMaxWidth()) {
        Text(time, style = style, color = Color.White, modifier = Modifier.weight(1f))
        Text(makeTimeString(progress.duration.coerceAtLeast(0)), style = style, color = Color.White.copy(alpha = 0.85f))
    }
}

/** How far the dial moves for each second of the song. */
private val DialPerSecond = 4.dp

/** The song as a dial that slides under a fixed glass lens. The lens shows the time. */
@Composable
internal fun LensDial(
    progress: SongProgress,
    base: Color,
    modifier: Modifier = Modifier,
) {
    val time by remember(progress) { derivedStateOf { makeTimeString(progress.shown) } }
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val labelStyle = MaterialTheme.typography.labelMedium.copy(color = Color.White.copy(alpha = 0.8f))
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .fillMaxWidth()
            .height(94.dp)
            .clipToBounds()
            .songSemantics(progress)
            // Pulling the dial to the left goes forward, as with a real one.
            .songDrag(progress) { -1000f / (DialPerSecond.value * density) }
            .drawWithCache {
                val perSecond = DialPerSecond.toPx()
                val middle = size.width / 2
                val dialHeight = 60.dp.toPx()
                onDrawBehind {
                    val now = progress.shown / 1000f
                    val end = progress.duration / 1000f
                    val reach = middle / perSecond
                    val first = ceil(((now - reach).coerceAtLeast(0f)) / 2).toInt()
                    val last = floor((now + reach).coerceAtMost(end) / 2).toInt()
                    val sign = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
                    for (i in first..last) {
                        val second = i * 2
                        val x = middle + sign * (second - now) * perSecond
                        val isLong = second % 10 == 0
                        // Shorter and fainter towards the sides, as if the dial was round.
                        val edge = 1f - (abs(x - middle) / middle).coerceIn(0f, 1f)
                        val height = (if (isLong) 46.dp else 30.dp).toPx() * (0.62f + 0.38f * edge)
                        val hasPlayed = second <= now
                        drawLine(
                            color = Color.White.copy(alpha = (if (hasPlayed) 1f else 0.45f) * (0.25f + 0.75f * edge).coerceAtMost(1f)),
                            start = Offset(x, (dialHeight - height) / 2),
                            end = Offset(x, (dialHeight + height) / 2),
                            strokeWidth = (if (isLong) 2.dp else 1.4.dp).toPx(),
                        )
                        if (second % 20 == 0) {
                            val label = measurer.measure(makeTimeString(second * 1000L), labelStyle)
                            drawText(label, topLeft = Offset(x - label.size.width / 2, dialHeight + 8.dp.toPx()), alpha = edge.coerceIn(0f, 1f))
                        }
                    }
                }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(width = 112.dp, height = 56.dp)
                .drawBehind { drawRoundRect(base.copy(alpha = 0.82f), cornerRadius = CornerRadius(size.height / 2)) }
                .glassPanel(RoundedCornerShape(50), base = Color.White),
        ) {
            Text(
                text = time,
                style = TextStyle(
                    fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
                    fontSize = 23.sp,
                    fontFeatureSettings = "tnum",
                    color = Color.White,
                ),
            )
        }
    }
}

/**
 * The song's position on every frame, for bars that slide. Elsewhere [coarse], which moves ten times
 * a second, is smooth enough and costs less.
 */
@Composable
internal fun rememberSmoothPosition(
    isRunning: Boolean,
    coarse: () -> Long,
    exact: () -> Long,
): () -> Long {
    var smooth by remember { mutableLongStateOf(coarse()) }
    var isSmooth by remember { mutableStateOf(false) }
    val currentExact by rememberUpdatedState(exact)
    LaunchedEffect(isRunning) {
        isSmooth = false
        if (!isRunning) return@LaunchedEffect
        smooth = currentExact()
        isSmooth = true
        while (true) withFrameNanos { smooth = currentExact() }
    }
    val currentCoarse by rememberUpdatedState(coarse)
    return remember { { if (isSmooth) smooth else currentCoarse() } }
}
