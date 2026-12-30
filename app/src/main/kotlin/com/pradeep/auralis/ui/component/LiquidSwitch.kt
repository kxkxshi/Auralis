/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * A switch whose knob flows across: its front edge runs ahead and the back edge catches up.
 *
 * @param onCheckedChange null when the row around it handles the tap
 */
@Composable
fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val target = if (checked) 1f else 0f
    val fast = spring<Float>(dampingRatio = 0.72f, stiffness = 620f)
    val slow = spring<Float>(dampingRatio = 0.72f, stiffness = 260f)
    val left by animateFloatAsState(target, if (checked) slow else fast, label = "knobLeft")
    val right by animateFloatAsState(target, if (checked) fast else slow, label = "knobRight")

    val colors = MaterialTheme.colorScheme
    val track by animateColorAsState(
        if (checked) colors.primary else colors.onSurface.copy(alpha = 0.06f),
        label = "switchTrack",
    )
    val knob by animateColorAsState(
        if (checked) colors.onPrimary else colors.onSurfaceVariant,
        label = "switchKnob",
    )
    val edge = colors.onSurface.copy(alpha = 0.32f)

    Canvas(
        modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(
                            value = checked,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled,
                            role = Role.Switch,
                            onValueChange = onCheckedChange,
                        )
                } else {
                    Modifier
                },
            ).size(width = 52.dp, height = 32.dp)
            .alpha(if (enabled) 1f else 0.45f),
    ) {
        val corner = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = corner)
        if (!checked) {
            val line = 1.dp.toPx()
            drawRoundRect(
                edge,
                topLeft = Offset(line / 2, line / 2),
                size = Size(size.width - line, size.height - line),
                cornerRadius = corner,
                style = Stroke(line),
            )
        }

        val radius = 11.dp.toPx()
        val inset = 5.dp.toPx()
        val travel = size.width - inset * 2 - radius * 2
        val start = inset + travel * minOf(left, right)
        val end = inset + travel * maxOf(left, right) + radius * 2
        // A stretched knob gets thinner, like a drop that is pulled.
        val stretch = ((end - start - radius * 2) / travel).coerceIn(0f, 1f)
        val height = lerp(radius * 2, radius * 1.55f, stretch)
        drawRoundRect(
            knob,
            topLeft =
                Offset(
                    if (layoutDirection == LayoutDirection.Rtl) size.width - end else start,
                    (size.height - height) / 2,
                ),
            size = Size(end - start, height),
            cornerRadius = CornerRadius(height / 2),
        )
    }
}
