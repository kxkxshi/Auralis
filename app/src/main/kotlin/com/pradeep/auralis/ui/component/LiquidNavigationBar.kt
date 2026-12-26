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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.screens.Screens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val BarShape = RoundedCornerShape(50)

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

    val droplet = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val currentOnTabSelected by rememberUpdatedState(onTabSelected)

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            droplet.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
            )
        }
    }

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
                .width(tabWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = droplet.value * tabWidthPx
                    val stretch = (abs(droplet.velocity) * 0.02f).coerceAtMost(0.2f)
                    scaleX = 1f + stretch
                    scaleY = 1f - stretch * 0.6f
                }
                .glassPanel(
                    shape = BarShape,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
                .pointerInput(items.size, tabWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { isDragging = true },
                        onDragCancel = { isDragging = false },
                        onDragEnd = {
                            val target = droplet.value.roundToInt().coerceIn(items.indices)
                            isDragging = false
                            if (target != selectedIndex) currentOnTabSelected(items[target])
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            scope.launch {
                                droplet.snapTo(
                                    (droplet.value + dragAmount / tabWidthPx)
                                        .coerceIn(0f, items.lastIndex.toFloat()),
                                )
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
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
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
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
