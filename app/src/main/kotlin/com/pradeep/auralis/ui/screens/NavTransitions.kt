package com.pradeep.auralis.ui.screens

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset

/**
 * Screen transitions: a short glide with a quick cross-fade. The outgoing screen clears before the
 * incoming one is fully visible, so their text never overlaps for long.
 */
object NavTransitions {
    private val glide =
        spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 420f,
            visibilityThreshold = IntOffset.VisibilityThreshold,
        )

    val fadeInSpec = tween<Float>(durationMillis = 200, delayMillis = 50)
    val fadeOutSpec = tween<Float>(durationMillis = 110)

    /** @param direction 1 when moving forward (or to a tab on the right), -1 when moving back */
    fun enter(direction: Int): EnterTransition =
        fadeIn(fadeInSpec) +
            slideInHorizontally(glide) { width -> direction * width / 6 }

    fun exit(direction: Int): ExitTransition =
        fadeOut(fadeOutSpec) +
            slideOutHorizontally(glide) { width -> -direction * width / 10 }
}
