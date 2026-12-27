/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pradeep.auralis.R

/** A lightweight progress indicator with a softly blinking Auralis favicon. */
@Composable
fun AuralisLoader(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    color: Color? = null,
) {
    val accentColor = color ?: MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition()
    val logoAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450),
            repeatMode = RepeatMode.Reverse,
        ),
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(size),
            color = accentColor,
            strokeWidth = (size.value * 0.08f).coerceIn(1.5f, 3f).dp,
        )
        Image(
            painter = painterResource(R.drawable.auralis_favicon),
            contentDescription = null,
            modifier = Modifier
                .size(size * 0.54f)
                .alpha(logoAlpha),
        )
    }
}
