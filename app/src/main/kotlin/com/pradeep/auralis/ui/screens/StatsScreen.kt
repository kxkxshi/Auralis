/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.ui.screens

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.ListThumbnailSize
import com.pradeep.auralis.constants.StatPeriod
import com.pradeep.auralis.db.entities.Artist
import com.pradeep.auralis.db.entities.SongWithStats
import com.pradeep.auralis.extensions.toMediaItem
import com.pradeep.auralis.extensions.togglePlayPause
import com.pradeep.auralis.innertube.models.WatchEndpoint
import com.pradeep.auralis.models.toMediaMetadata
import com.pradeep.auralis.playback.queues.ListQueue
import com.pradeep.auralis.playback.queues.YouTubeQueue
import com.pradeep.auralis.ui.component.ChoiceChipsRow
import com.pradeep.auralis.ui.component.GlassIconButton
import com.pradeep.auralis.ui.component.ItemThumbnail
import com.pradeep.auralis.ui.component.ListItem
import com.pradeep.auralis.ui.component.LocalAlbumsGrid
import com.pradeep.auralis.ui.component.LocalArtistsGrid
import com.pradeep.auralis.ui.component.LocalMenuState
import com.pradeep.auralis.ui.component.NavigationTitle
import com.pradeep.auralis.ui.component.PageTitle
import com.pradeep.auralis.ui.component.glassBorder
import com.pradeep.auralis.ui.component.glassPanel
import com.pradeep.auralis.ui.component.panelRow
import com.pradeep.auralis.ui.menu.AlbumMenu
import com.pradeep.auralis.ui.menu.ArtistMenu
import com.pradeep.auralis.ui.menu.SongMenu
import com.pradeep.auralis.utils.joinByBullet
import com.pradeep.auralis.utils.makeTimeString
import com.pradeep.auralis.viewmodels.StatsViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun StatsScreen(
    navController: NavController,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()
    val context = LocalContext.current

    val listeningTime by viewModel.totalListeningTime.collectAsState()
    val indexChips by viewModel.indexChips.collectAsState()
    val mostPlayedSongs by viewModel.mostPlayedSongs.collectAsState()
    val mostPlayedSongsStats by viewModel.mostPlayedSongsStats.collectAsState()
    val mostPlayedArtists by viewModel.mostPlayedArtists.collectAsState()
    val mostPlayedAlbums by viewModel.mostPlayedAlbums.collectAsState()
    val firstEvent by viewModel.firstEvent.collectAsState()
    val currentDate = LocalDateTime.now()

    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val selectedOption by viewModel.selectedOption.collectAsState()

    val weeklyDates =
        if (currentDate != null && firstEvent != null) {
            generateSequence(currentDate) { it.minusWeeks(1) }
                .takeWhile { it.isAfter(firstEvent?.event?.timestamp?.minusWeeks(1)) }
                .mapIndexed { index, date ->
                    val endDate = date.plusWeeks(1).minusDays(1).coerceAtMost(currentDate)
                    val formatter = DateTimeFormatter.ofPattern("dd MMM")

                    val startDateFormatted = formatter.format(date)
                    val endDateFormatted = formatter.format(endDate)

                    val startMonth = date.month
                    val endMonth = endDate.month
                    val startYear = date.year
                    val endYear = endDate.year

                    val text =
                        when {
                            startYear != currentDate.year -> "$startDateFormatted, $startYear - $endDateFormatted, $endYear"
                            startMonth != endMonth -> "$startDateFormatted - $endDateFormatted"
                            else -> "${date.dayOfMonth} - $endDateFormatted"
                        }
                    Pair(index, text)
                }.toList()
        } else {
            emptyList()
        }

    val monthlyDates =
        if (currentDate != null && firstEvent != null) {
            generateSequence(
                currentDate.plusMonths(1).withDayOfMonth(1).minusDays(1)
            ) { it.minusMonths(1) }
                .takeWhile {
                    it.isAfter(
                        firstEvent
                            ?.event
                            ?.timestamp
                            ?.withDayOfMonth(1),
                    )
                }.mapIndexed { index, date ->
                    val formatter = DateTimeFormatter.ofPattern("MMM")
                    val formattedDate = formatter.format(date)
                    val text =
                        if (date.year != currentDate.year) {
                            "$formattedDate ${date.year}"
                        } else {
                            formattedDate
                        }
                    Pair(index, text)
                }.toList()
        } else {
            emptyList()
        }

    val yearlyDates =
        if (currentDate != null && firstEvent != null) {
            generateSequence(
                currentDate
                    .plusYears(1)
                    .withDayOfYear(1)
                    .minusDays(1),
            ) { it.minusYears(1) }
                .takeWhile {
                    it.isAfter(
                        firstEvent
                            ?.event
                            ?.timestamp,
                    )
                }.mapIndexed { index, date ->
                    Pair(index, "${date.year}")
                }.toList()
        } else {
            emptyList()
        }


    fun play(songId: String) {
        if (songId == mediaMetadata?.id) {
            playerConnection.player.togglePlayPause()
        } else {
            playerConnection.playQueue(
                YouTubeQueue(
                    endpoint = WatchEndpoint(songId),
                    preloadItem = mostPlayedSongs.find { it.id == songId }?.toMediaMetadata(),
                ),
            )
        }
    }

    Box(modifier = Modifier
        .fillMaxSize()
    ) {
        LazyColumn(
            state = lazyListState,
            contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
            modifier = Modifier
        ) {
            item(key = "title") {
                PageTitle(stringResource(R.string.stats)) {
                    if (mostPlayedSongs.isNotEmpty()) {
                        GlassIconButton(
                            icon = R.drawable.shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            onClick = {
                                playerConnection.playQueue(
                                    ListQueue(
                                        title = context.getString(R.string.most_played_songs),
                                        items = mostPlayedSongs.map { it.toMediaMetadata().toMediaItem() }.shuffled(),
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            item(key = "period") {
                ChoiceChipsRow(
                    chips =
                    when (selectedOption) {
                        OptionStats.WEEKS -> weeklyDates
                        OptionStats.MONTHS -> monthlyDates
                        OptionStats.YEARS -> yearlyDates
                        OptionStats.CONTINUOUS -> {
                            listOf(
                                StatPeriod.WEEK_1.ordinal to pluralStringResource(
                                    R.plurals.n_week,
                                    1,
                                    1
                                ),
                                StatPeriod.MONTH_1.ordinal to pluralStringResource(
                                    R.plurals.n_month,
                                    1,
                                    1
                                ),
                                StatPeriod.MONTH_3.ordinal to pluralStringResource(
                                    R.plurals.n_month,
                                    3,
                                    3
                                ),
                                StatPeriod.MONTH_6.ordinal to pluralStringResource(
                                    R.plurals.n_month,
                                    6,
                                    6
                                ),
                                StatPeriod.YEAR_1.ordinal to pluralStringResource(
                                    R.plurals.n_year,
                                    1,
                                    1
                                ),
                                StatPeriod.ALL.ordinal to stringResource(R.string.filter_all),
                            )
                        }
                    },
                    options =
                    listOf(
                        OptionStats.CONTINUOUS to stringResource(id = R.string.continuous),
                        OptionStats.WEEKS to stringResource(R.string.weeks),
                        OptionStats.MONTHS to stringResource(R.string.months),
                        OptionStats.YEARS to stringResource(R.string.years),
                    ),
                    selectedOption = selectedOption,
                    onSelectionChange = {
                        viewModel.selectedOption.value = it
                        viewModel.indexChips.value = 0
                    },
                    currentValue = indexChips,
                    onValueUpdate = { viewModel.indexChips.value = it },
                )
            }

            if (listeningTime > 0) {
                item(key = "listeningTime") { ListeningTime(listeningTime) }
            }

            // HighLights Section
            item {
                val topSong = mostPlayedSongsStats.firstOrNull()
                if (topSong != null) {
                    TopSongCard(
                        song = topSong,
                        artists = mostPlayedSongs.find { it.id == topSong.id }?.artists?.joinToString { it.name },
                        onClick = { play(topSong.id) },
                    )
                }
            }

            item(key = "mostPlayedSongsHeader") {
                if (mostPlayedSongsStats.isNotEmpty()) {
                    NavigationTitle(
                        title = stringResource(R.string.most_played_songs),
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            itemsIndexed(
                items = mostPlayedSongsStats,
                key = { _, song -> song.id },
            ) { index, song ->
                val isActive = song.id == mediaMetadata?.id
                ListItem(
                    title = song.title,
                    subtitle = joinByBullet(
                        mostPlayedSongs.find { it.id == song.id }?.artists?.joinToString { it.name },
                        makeTimeString(song.timeListened),
                    ),
                    isActive = isActive,
                    thumbnailContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${index + 1}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier.width(30.dp).padding(end = 4.dp),
                            )
                            ItemThumbnail(
                                thumbnailUrl = song.thumbnailUrl,
                                isActive = isActive,
                                isPlaying = isPlaying,
                                shape = CircleShape,
                                modifier = Modifier.size(ListThumbnailSize),
                            )
                        }
                    },
                    trailingContent = {
                        Text(
                            text = pluralStringResource(R.plurals.n_play, song.songCountListened, song.songCountListened),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    },
                    modifier = Modifier
                        .animateItem()
                        .panelRow(isFirst = index == 0, isLast = index == mostPlayedSongsStats.lastIndex)
                        .combinedClickable(
                            onClick = { play(song.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                // This list loads on its own, so it can still be the one of another period.
                                mostPlayedSongs.find { it.id == song.id }?.let { originalSong ->
                                    menuState.show {
                                        SongMenu(
                                            originalSong = originalSong,
                                            navController = navController,
                                            onDismiss = menuState::dismiss,
                                        )
                                    }
                                }
                            },
                        ),
                )
            }

            item(key = "mostPlayedArtists") {
                if (mostPlayedArtists.isNotEmpty()) {
                    NavigationTitle(
                        title = stringResource(R.string.most_played_artists),
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            item(key = "artistPieChart") {
                if (mostPlayedArtists.isNotEmpty()) {
                    ArtistPieChart(
                        artists = mostPlayedArtists.take(5), // Top 5 artists for the chart
                        onArtistClick = { navController.navigate("artist/$it") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .animateItem(),
                    )
                }
            }

            itemsIndexed(
                items = mostPlayedArtists.chunked(2),
                key = { _, rowArtists -> rowArtists.first().id },
            ) { _, rowArtists ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowArtists.forEach { artist ->
                        LocalArtistsGrid(
                            title = artist.artist.name,
                            subtitle = joinByBullet(
                                pluralStringResource(
                                    R.plurals.n_time,
                                    artist.songCount,
                                    artist.songCount
                                ),
                                makeTimeString(artist.timeListened),
                            ),
                            thumbnailUrl = artist.artist.thumbnailUrl,
                            modifier = Modifier
                                .weight(1f)
                                .combinedClickable(
                                    onClick = {
                                        navController.navigate("artist/${artist.id}")
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        menuState.show {
                                            ArtistMenu(
                                                originalArtist = artist,
                                                coroutineScope = coroutineScope,
                                                onDismiss = menuState::dismiss,
                                            )
                                        }
                                    },
                                )
                                .animateItem(),
                        )
                    }
                    // Add spacers for incomplete rows if needed to maintain grid alignment
                    repeat(2 - rowArtists.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item(key = "mostPlayedAlbums") {
                if (mostPlayedAlbums.isNotEmpty()) {
                    NavigationTitle(
                        title = stringResource(R.string.most_played_albums),
                        modifier = Modifier.animateItem(),
                    )
                    LazyRow(
                        modifier = Modifier,
                    ) {
                        itemsIndexed(
                            items = mostPlayedAlbums,
                            key = { _, album -> album.id },
                        ) { index, album ->
                            LocalAlbumsGrid(
                                title = album.album.title,
                                subtitle =
                                joinByBullet(
                                    pluralStringResource(
                                        R.plurals.n_time,
                                        album.songCountListened!!,
                                        album.songCountListened
                                    ),
                                    makeTimeString(album.timeListened),
                                ),
                                thumbnailUrl = album.album.thumbnailUrl,
                                isActive = album.id == mediaMetadata?.album?.id,
                                isPlaying = isPlaying,
                                modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            navController.navigate("album/${album.id}")
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            menuState.show {
                                                AlbumMenu(
                                                    originalAlbum = album,
                                                    navController = navController,
                                                    onDismiss = menuState::dismiss,
                                                )
                                            }
                                        },
                                    )
                                    .animateItem(),
                            )
                        }
                    }
                }
            }


        }
    }
}

/** How the listening time is shared between the artists, as slices of their pictures. */
@Composable
private fun ArtistPieChart(
    artists: List<Artist>,
    onArtistClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalTime = artists.sumOf { it.timeListened ?: 0L }
    if (totalTime == 0L) return

    Row(
        modifier = modifier
            .glassPanel(RoundedCornerShape(26.dp))
            .clickable { onArtistClick(artists.first().id) }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        ) {
            // Shows only while the artists have no pictures.
            Icon(
                painter = painterResource(R.drawable.person),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
            var startAngle = -90f
            artists.forEach { artist ->
                val sweepAngle = ((artist.timeListened ?: 0L).toFloat() / totalTime) * 360f
                // Only draw significant slices
                if (sweepAngle > 1f) {
                    AsyncImage(
                        model = artist.artist.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(PieSliceShape(startAngle, sweepAngle)),
                    )
                    startAngle += sweepAngle
                }
            }
        }

        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.your_top_artist),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = artists.first().artist.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = joinByBullet(
                    pluralStringResource(R.plurals.n_play, artists.first().songCount, artists.first().songCount),
                    makeTimeString(artists.first().timeListened),
                ),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun PieSliceShape(startAngle: Float, sweepAngle: Float): GenericShape {
    return GenericShape { size, _ ->
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.width / 2
        
        moveTo(center.x, center.y)
        
        // Arc start
        val startRad = Math.toRadians(startAngle.toDouble())
        val endRad = Math.toRadians((startAngle + sweepAngle).toDouble())
        
        lineTo(
            (center.x + radius * cos(startRad)).toFloat(),
            (center.y + radius * sin(startRad)).toFloat()
        )
        
        // Add arc
        arcTo(
            rect = androidx.compose.ui.geometry.Rect(
                center = center,
                radius = radius
            ),
            startAngleDegrees = startAngle,
            sweepAngleDegrees = sweepAngle,
            forceMoveTo = false
        )
        
        lineTo(center.x, center.y)
        close()
    }
}

/** The song of the period, with its cover rolling out of the card. */
@Composable
private fun TopSongCard(
    song: SongWithStats,
    artists: String?,
    onClick: () -> Unit,
) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .padding(vertical = 10.dp)
            .height(172.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(146.dp)
                .glassPanel(RoundedCornerShape(26.dp))
                .clickable(onClick = onClick)
                .padding(start = 18.dp, end = 154.dp),
        ) {
            Text(
                text = stringResource(R.string.your_top_song),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = song.title,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!artists.isNullOrEmpty()) {
                Text(
                    text = artists,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = joinByBullet(
                    pluralStringResource(R.plurals.n_play, song.songCountListened, song.songCountListened),
                    makeTimeString(song.timeListened),
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 14.dp)
                .size(172.dp)
                .border(glassBorder(), CircleShape)
                .padding(5.dp)
                .clip(CircleShape),
        )
    }
}

enum class OptionStats { WEEKS, MONTHS, YEARS, CONTINUOUS }

/** All the listening in the chosen period, not only that of the songs and artists shown below it. */
@Composable
private fun ListeningTime(millis: Long) {
    val locale = LocalConfiguration.current.locales[0]
    val text =
        remember(millis, locale) {
            val minutes = (millis / 60_000).coerceAtLeast(1)
            val parts =
                buildList {
                    if (minutes >= 60) add(Measure(minutes / 60, MeasureUnit.HOUR))
                    if (minutes % 60 > 0) add(Measure(minutes % 60, MeasureUnit.MINUTE))
                }
            MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT).formatMeasures(*parts.toTypedArray())
        }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.padding(top = 12.dp).panelRow(isFirst = true, isLast = true).padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            text = stringResource(R.string.total_listening_time),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
    }
}
