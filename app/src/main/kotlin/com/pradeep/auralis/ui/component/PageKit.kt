/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import androidx.compose.ui.graphics.luminance
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pradeep.auralis.R

private val PanelCorner = 26.dp

/** The large name at the top of a tab, with its own buttons at the end. */
@Composable
fun PageTitle(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .heightIn(min = 60.dp),
    ) {
        Text(
            text = title,
            fontSize = 25.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
        )
        actions()
    }
}

/**
 * One row of a glass panel in a lazy list. Every row paints its own slice, so a panel can hold
 * thousands of songs while only the rows on screen exist.
 */
@Composable
fun Modifier.panelRow(
    isFirst: Boolean,
    isLast: Boolean,
): Modifier {
    val base = MaterialTheme.colorScheme.onSurface
    val shape =
        RoundedCornerShape(
            topStart = if (isFirst) PanelCorner else 0.dp,
            topEnd = if (isFirst) PanelCorner else 0.dp,
            bottomStart = if (isLast) PanelCorner else 0.dp,
            bottomEnd = if (isLast) PanelCorner else 0.dp,
        )
    return fillMaxWidth()
        .padding(horizontal = 16.dp)
        .clip(shape)
        .background(glassFill())
        .drawWithCache {
            val radius = PanelCorner.toPx()
            val line = 0.8.dp.toPx()
            // The outline of the whole panel; the parts that belong to other rows fall outside this one.
            val top = if (isFirst) line / 2 else -radius * 2
            val bottom = if (isLast) size.height - line / 2 else size.height + radius * 2
            val color = base.copy(alpha = if (base.luminance() < 0.5f) 0.09f else 0.14f)
            onDrawWithContent {
                drawContent()
                clipRect {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(line / 2, top),
                        size = Size(size.width - line, bottom - top),
                        cornerRadius = CornerRadius(radius - line / 2),
                        style = Stroke(line),
                    )
                }
            }
        }.padding(top = if (isFirst) 6.dp else 0.dp, bottom = if (isLast) 6.dp else 0.dp)
}

/** The name of a group of rows, above its panel. */
@Composable
fun PanelTitle(
    title: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onClick != null) {
            Icon(painterResource(R.drawable.navigate_next), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A wide rounded button: filled with the theme colour, or glass. */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val color =
        (if (filled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
            .copy(alpha = if (enabled) 1f else 0.4f)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .pressScale(interactionSource)
            .height(48.dp)
            .then(
                if (filled) {
                    Modifier.clip(CircleShape).background(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.4f),
                    )
                } else {
                    Modifier.glassPanel(CircleShape)
                },
            ).clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ).padding(horizontal = 18.dp),
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = text,
            color = color,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
