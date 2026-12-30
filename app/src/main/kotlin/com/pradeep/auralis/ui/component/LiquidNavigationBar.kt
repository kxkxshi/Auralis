package com.pradeep.auralis.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.screens.Screens
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val BarShape = RoundedCornerShape(50)

private val LeadingEdge = spring<Float>(dampingRatio = 0.86f, stiffness = 900f)
private val TrailingEdge = spring<Float>(dampingRatio = 0.72f, stiffness = 300f)

private val PillSheen =
    Brush.verticalGradient(0f to Color.White.copy(alpha = 0.28f), 0.3f to Color.White.copy(alpha = 0f))

/** How many new messages wait in a tab. Shows nothing for none. */
@Composable
fun TabBadge(count: Int?) {
    if (count == null || count == 0) return
    val description = pluralStringResource(R.plurals.together_chat_unread, count, count)
    Badge(modifier = Modifier.clearAndSetSemantics { contentDescription = description }) {
        Text(if (count > 99) "99+" else count.toString())
    }
}

/**
 * Floating glass navigation bar. The highlight stretches like a droplet as it travels between tabs,
 * and can be dragged across the bar to switch.
 */
@Composable
fun LiquidNavigationBar(
    items: List<Screens>,
    currentRoute: String?,
    showLabels: Boolean,
    onTabSelected: (Screens) -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<String, Int> = emptyMap(),
) {
    // The bar slides away on screens that aren't tabs. Stay on the last tab while it does.
    var selectedIndex by remember { mutableIntStateOf(0) }
    val routeIndex = items.indexOfFirst { it.route == currentRoute }
    if (routeIndex >= 0 && routeIndex != selectedIndex) selectedIndex = routeIndex

    // The highlight's two edges, in tabs. The front one races ahead and the back one follows, which
    // is what makes it look like a drop of liquid.
    val left = remember { Animatable(selectedIndex.toFloat()) }
    val right = remember { Animatable(selectedIndex + 1f) }
    var isDragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val layoutDirection = LocalLayoutDirection.current
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            val target = selectedIndex.toFloat()
            val movesRight = target > left.value
            launch { left.animateTo(target, if (movesRight) TrailingEdge else LeadingEdge) }
            launch { right.animateTo(target + 1f, if (movesRight) LeadingEdge else TrailingEdge) }
        }
    }

    val pillColor = MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        modifier = modifier
            .snowPile()
            .liquidGlass(BarShape)
            .padding(6.dp),
    ) {
        val tabWidth = maxWidth / items.size
        val tabWidthPx = with(LocalDensity.current) { tabWidth.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val start = left.value * tabWidthPx
                    val end = right.value * tabWidthPx
                    // Gets flatter as it gets longer, as if its volume stayed the same.
                    val stretch = (right.value - left.value - 1f).coerceIn(0f, 1.5f)
                    val height = size.height * (1f - stretch * 0.16f)
                    val topLeft = Offset(
                        x = if (layoutDirection == LayoutDirection.Rtl) size.width - end else start,
                        y = (size.height - height) / 2,
                    )
                    val pill = Size((end - start).coerceAtLeast(height * 0.6f), height)
                    val radius = CornerRadius(pill.minDimension / 2)
                    drawRoundRect(pillColor, topLeft, pill, radius)
                    drawRoundRect(PillSheen, topLeft, pill, radius)
                },
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
                .pointerInput(items.size, tabWidthPx, layoutDirection) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragCancel = { isDragging = false },
                        onDragEnd = {
                            val target = left.value.roundToInt().coerceIn(items.indices)
                            isDragging = false
                            if (target != selectedIndex) currentOnTabSelected(items[target])
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                val towardsEnd = if (layoutDirection == LayoutDirection.Rtl) -dragAmount else dragAmount
                                val position = (left.value + towardsEnd / tabWidthPx)
                                    .coerceIn(0f, items.lastIndex.toFloat())
                                left.snapTo(position)
                                right.snapTo(position + 1f)
                            }
                        },
                    )
                },
        ) {
            items.forEachIndexed { index, screen ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                val color by animateColorAsState(
                    targetValue =
                        if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                        },
                    label = "tabColor",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = selected,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onTabSelected(screen) },
                        )
                        .pressScale(interactionSource, pressedScale = 0.86f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BadgedBox(badge = { TabBadge(badges[screen.route]) }) {
                        Icon(
                            painter = painterResource(
                                if (selected) screen.iconIdActive else screen.iconIdInactive,
                            ),
                            contentDescription = if (showLabels) null else stringResource(screen.titleId),
                            tint = color,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    if (showLabels) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(screen.titleId),
                            color = color,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
