package com.pradeep.auralis.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.pradeep.auralis.R
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.toHighResThumbnail
import com.pradeep.auralis.ui.component.ItemThumbnail
import com.pradeep.auralis.ui.component.glassPanel
import com.pradeep.auralis.ui.component.pressScale

/** Tells people that a problem is known, while it is being fixed. */
@Composable
fun MaintenanceBanner(text: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(painterResource(R.drawable.info), contentDescription = null)
            Column {
                Text(stringResource(R.string.maintenance_title), style = MaterialTheme.typography.titleMedium)
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Gold on every theme: today's song is meant to stand out. */
private val SongOfDayGold = Color(0xFFE3C07F)

/** The song that was chosen for everyone today. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongOfDayCard(
    song: SongItem,
    note: String,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .heightIn(min = 214.dp)
            .clip(shape)
            .background(Color(0xFF141210))
            .combinedClickable(
                onClick = onPlay,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onMenu()
                },
            )
            .border(1.dp, SongOfDayGold.copy(alpha = 0.55f), shape),
    ) {
        AsyncImage(
            // A video's largest picture doesn't always exist.
            model = song.thumbnail.let { if ("ytimg.com" in it) it else it.toHighResThumbnail() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.25f to Color.Black.copy(alpha = 0f),
                        0.62f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.86f),
                    ),
                ),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 18.dp, top = 84.dp, end = 18.dp, bottom = 16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.song_of_day),
                    style = MaterialTheme.typography.labelLarge,
                    color = SongOfDayGold,
                )
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artists.joinToString { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (note.isNotEmpty()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            val playSource = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .pressScale(playSource)
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(SongOfDayGold)
                    .clickable(interactionSource = playSource, indication = null, role = Role.Button, onClick = onPlay),
            ) {
                val playing = isActive && isPlaying
                Icon(
                    painter = painterResource(if (playing) R.drawable.pause else R.drawable.play),
                    contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
                    tint = Color(0xFF241A08),
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

/** The playlist from the admin page: two columns of pills, with the rest to the side. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PicksGrid(
    picks: List<SongItem>,
    activeId: String?,
    isPlaying: Boolean,
    onPlay: (index: Int) -> Unit,
    onMenu: (SongItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val rows = if (picks.size <= 2) 1 else 2
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val tileHeight = 58.dp * fontScale
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val tileWidth = ((maxWidth - 28.dp - 10.dp) / 2).coerceIn(150.dp, 260.dp)
        LazyHorizontalGrid(
            rows = GridCells.Fixed(rows),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().height(tileHeight * rows + 10.dp * (rows - 1)),
        ) {
            itemsIndexed(picks, key = { _, song -> song.id }) { index, song ->
                val isActive = song.id == activeId
                val shape = RoundedCornerShape(50)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .width(tileWidth)
                        .fillMaxHeight()
                        .glassPanel(
                            shape,
                            tint = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Unspecified,
                        )
                        .combinedClickable(
                            onClick = { onPlay(index) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMenu(song)
                            },
                        )
                        .padding(5.dp),
                ) {
                    ItemThumbnail(
                        thumbnailUrl = song.thumbnail,
                        isActive = isActive,
                        isPlaying = isPlaying,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                    )
                    Column(Modifier.weight(1f).padding(start = 10.dp, end = 8.dp)) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.artists.joinToString { it.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
