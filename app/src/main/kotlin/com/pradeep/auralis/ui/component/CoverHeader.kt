/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.offline.Download
import coil3.compose.AsyncImage
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.shimmer.ShimmerHost
import com.pradeep.auralis.ui.component.shimmer.TextPlaceholder
import com.pradeep.auralis.ui.utils.resize

private val MaxCoverHeight = 440.dp

/** Lets the cover fade out into whatever lies behind the page, so moving lights stay visible. */
private fun Modifier.fadeOutBottom(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.92f),
                    0.42f to Color.Black.copy(alpha = 0.82f),
                    0.72f to Color.Black.copy(alpha = 0.32f),
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }

/** Shades the top of a bright cover, where the clock and the back button lie. */
@Composable
private fun TopShade() {
    val color = MaterialTheme.colorScheme.background
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(110.dp)
            .background(Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0f)))),
    )
}

/**
 * The top of a playlist, album or artist page: the cover from edge to edge under the status bar,
 * melting into the page, with the name and the buttons over it.
 *
 * @param side round buttons next to the name
 * @param buttons the row of main buttons
 */
@Composable
fun CoverHeader(
    title: String,
    coverUrl: String?,
    modifier: Modifier = Modifier,
    text: String? = null,
    @DrawableRes placeholderIcon: Int = R.drawable.queue_music,
    byline: (@Composable () -> Unit)? = null,
    side: @Composable RowScope.() -> Unit = {},
    buttons: @Composable RowScope.() -> Unit,
) {
    Box(modifier.fillMaxWidth()) {
        if (coverUrl != null) {
            AsyncImage(
                model = coverUrl.resize(1080, 1080),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val height = constraints.maxWidth.coerceAtMost(MaxCoverHeight.roundToPx())
                        val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .fadeOutBottom(),
            )
            TopShade()
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().height(300.dp),
            ) {
                Icon(
                    painter = painterResource(placeholderIcon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    modifier = Modifier.size(96.dp),
                )
            }
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                // A long description pushes the page down instead of climbing over the back button.
                .padding(top = if (coverUrl != null) 236.dp else 216.dp)
                .padding(horizontal = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        text = title,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    byline?.invoke()
                    if (!text.isNullOrEmpty()) {
                        Text(
                            text = text,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                side()
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
                content = buttons,
            )
        }
    }
}

/** Stands in for a [CoverHeader] while the page loads. */
@Composable
fun CoverHeaderPlaceholder() {
    ShimmerHost {
        Box(
            Modifier
                .fillMaxWidth()
                .height(300.dp)
                .fadeOutBottom()
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)),
        )
        TextPlaceholder(height = 30.dp, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(0.6f))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            repeat(2) {
                Spacer(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurface),
                )
            }
        }
    }
}

/** Room for the bars around a page. A page with a cover starts at the very top of the screen. */
@Composable
fun coverPagePadding(
    hasCover: Boolean,
    insets: WindowInsets = LocalPlayerAwareWindowInsets.current,
): PaddingValues =
    if (hasCover) {
        insets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).asPaddingValues()
    } else {
        insets.asPaddingValues()
    }

/** Whether the name on the cover has scrolled away, so the bar at the top has to show it. */
@Composable
fun LazyListState.isPastCover(): State<Boolean> {
    val distance = with(LocalDensity.current) { 230.dp.toPx() }
    return remember(this, distance) {
        derivedStateOf { firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > distance }
    }
}

/** Keeps a round button readable on top of any cover. */
@Composable
fun Modifier.onCover(): Modifier =
    padding(horizontal = 4.dp)
        .glassPanel(CircleShape, tint = MaterialTheme.colorScheme.background.copy(alpha = 0.38f))

/** The round download button of a playlist or album; it shows the progress and can stop it. */
@Composable
fun DownloadButton(
    state: Int,
    onClick: () -> Unit,
    size: Dp = 48.dp,
) {
    val label =
        stringResource(
            when (state) {
                Download.STATE_COMPLETED -> R.string.remove_download
                Download.STATE_DOWNLOADING -> R.string.cancel_download
                else -> R.string.action_download
            },
        )
    Box(contentAlignment = Alignment.Center) {
        val isDownloading = state == Download.STATE_DOWNLOADING
        GlassIconButton(
            icon = if (state == Download.STATE_COMPLETED) R.drawable.offline else R.drawable.download,
            contentDescription = label,
            onClick = onClick,
            size = size,
            tint =
                when {
                    isDownloading -> Color.Transparent
                    state == Download.STATE_COMPLETED -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
        )
        if (isDownloading) AuralisLoader(size = 24.dp)
    }
}
