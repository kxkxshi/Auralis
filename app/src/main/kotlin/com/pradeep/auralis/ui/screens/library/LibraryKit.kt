/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.library

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.pradeep.auralis.LocalDatabase
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.glassPanel

private class Tile(
    @param:DrawableRes val icon: Int,
    val title: String,
    val text: String,
    val route: String,
)

/** The playlists the app makes by itself, as glass tiles in two columns. */
@Composable
internal fun LibraryTiles(
    navController: NavController,
    topSize: Any,
    showLiked: Boolean,
    showDownloaded: Boolean,
    showTop: Boolean,
    showCached: Boolean,
    modifier: Modifier = Modifier,
) {
    val database = LocalDatabase.current
    val likedCount by remember(database) { database.likedSongsCount() }.collectAsState(initial = null)
    val tiles =
        listOfNotNull(
            Tile(
                R.drawable.favorite,
                stringResource(R.string.liked),
                likedCount?.let { pluralStringResource(R.plurals.n_song, it, it) }.orEmpty(),
                "auto_playlist/liked",
            ).takeIf { showLiked },
            Tile(
                R.drawable.offline,
                stringResource(R.string.offline),
                stringResource(R.string.tile_downloaded),
                "auto_playlist/downloaded",
            ).takeIf { showDownloaded },
            Tile(
                R.drawable.trending_up,
                stringResource(R.string.my_top) + " $topSize",
                stringResource(R.string.tile_top),
                "top_playlist/$topSize",
            ).takeIf { showTop },
            Tile(
                R.drawable.cached,
                stringResource(R.string.cached_playlist),
                stringResource(R.string.tile_cached),
                "cache_playlist/cached",
            ).takeIf { showCached },
        )
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    Column(
                        Modifier
                            .weight(1f)
                            .glassPanel(RoundedCornerShape(24.dp))
                            .clickable { navController.navigate(tile.route) }
                            .padding(14.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        ) {
                            Icon(
                                painter = painterResource(tile.icon),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = tile.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = tile.text,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
