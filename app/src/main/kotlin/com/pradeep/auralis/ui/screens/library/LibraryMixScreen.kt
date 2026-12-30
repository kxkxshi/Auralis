/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.ui.screens.library

import com.pradeep.auralis.ui.component.panelRow
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.pradeep.auralis.LocalDatabase
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.AlbumViewTypeKey
import com.pradeep.auralis.constants.CONTENT_TYPE_HEADER
import com.pradeep.auralis.constants.CONTENT_TYPE_PLAYLIST
import com.pradeep.auralis.constants.GridItemSize
import com.pradeep.auralis.constants.GridItemsSizeKey
import com.pradeep.auralis.constants.GridThumbnailHeight
import com.pradeep.auralis.constants.LibraryViewType
import com.pradeep.auralis.constants.MixSortDescendingKey
import com.pradeep.auralis.constants.MixSortType
import com.pradeep.auralis.constants.MixSortTypeKey
import com.pradeep.auralis.constants.PlaylistSortType
import com.pradeep.auralis.constants.PlaylistSortTypeKey
import com.pradeep.auralis.constants.PlaylistTagsFilterKey
import com.pradeep.auralis.constants.ShowCachedPlaylistKey
import com.pradeep.auralis.constants.ShowDownloadedPlaylistKey
import com.pradeep.auralis.constants.ShowLikedPlaylistKey
import com.pradeep.auralis.constants.ShowTopPlaylistKey
import com.pradeep.auralis.constants.UseNewLibraryDesignKey
import com.pradeep.auralis.constants.YtmSyncKey
import com.pradeep.auralis.db.entities.Album
import com.pradeep.auralis.db.entities.Artist
import com.pradeep.auralis.db.entities.Playlist
import com.pradeep.auralis.extensions.move
import com.pradeep.auralis.ui.component.AlbumGridItem
import com.pradeep.auralis.ui.component.AlbumListItem
import com.pradeep.auralis.ui.component.ArtistGridItem
import com.pradeep.auralis.ui.component.ArtistListItem
import com.pradeep.auralis.ui.component.LibraryPlaylistGridItem
import com.pradeep.auralis.ui.component.LibraryPlaylistListItem
import com.pradeep.auralis.ui.component.LocalMenuState
import com.pradeep.auralis.ui.component.OnTabShownEffect
import com.pradeep.auralis.ui.component.ScrollToTopEffect
import com.pradeep.auralis.ui.component.SortHeader
import com.pradeep.auralis.ui.menu.AlbumMenu
import com.pradeep.auralis.ui.menu.ArtistMenu
import com.pradeep.auralis.ui.utils.viewTypeLabel
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference
import com.pradeep.auralis.viewmodels.LibraryMixViewModel
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryMixScreen(
    navController: NavController,
    filterContent: @Composable () -> Unit,
    viewModel: LibraryMixViewModel = hiltViewModel(),
) {
    val menuState = LocalMenuState.current
    val haptic = LocalHapticFeedback.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val isPlaying by playerConnection.isPlaying.collectAsState()
    val mediaMetadata by playerConnection.mediaMetadata.collectAsState()

    var viewType by rememberEnumPreference(AlbumViewTypeKey, LibraryViewType.LIST)
    val (sortType, onSortTypeChange) = rememberEnumPreference(
        MixSortTypeKey,
        MixSortType.CREATE_DATE
    )
    val (sortDescending, onSortDescendingChange) = rememberPreference(MixSortDescendingKey, true)
    val gridItemSize by rememberEnumPreference(GridItemsSizeKey, GridItemSize.BIG)
    val (playlistSortType) = rememberEnumPreference(PlaylistSortTypeKey, PlaylistSortType.CUSTOM)

    val (ytmSync) = rememberPreference(YtmSyncKey, true)

    val (selectedTagsFilter) = rememberPreference(PlaylistTagsFilterKey, "")
    val selectedTagIds = remember(selectedTagsFilter) {
        selectedTagsFilter.split(",").filter { it.isNotBlank() }.toSet()
    }
    val database = LocalDatabase.current
    val filteredPlaylistIds by database.playlistIdsByTags(
        if (selectedTagIds.isEmpty()) emptyList() else selectedTagIds.toList()
    ).collectAsState(initial = emptyList())

    val topSize by viewModel.topValue.collectAsState(initial = 50)
    val (showLiked) = rememberPreference(ShowLikedPlaylistKey, true)
    val (showDownloaded) = rememberPreference(ShowDownloadedPlaylistKey, true)
    val (showTop) = rememberPreference(ShowTopPlaylistKey, true)
    val (showCached) = rememberPreference(ShowCachedPlaylistKey, true)
    val showTiles = showLiked || showDownloaded || showTop || showCached
    val (useNewLibraryDesign) = rememberPreference(UseNewLibraryDesignKey, false)

    val albums = viewModel.albums.collectAsState()
    val artist = viewModel.artists.collectAsState()
    val playlist = viewModel.playlists.collectAsState()

    val collator = Collator.getInstance(Locale.getDefault())
    collator.strength = Collator.PRIMARY
    val coroutineScope = rememberCoroutineScope()

    val lazyListState = rememberLazyListState()
    val lazyGridState = rememberLazyGridState()
    val visiblePlaylists =
        playlist.value.let { playlists ->
            if (selectedTagIds.isEmpty()) playlists else playlists.filter { it.id in filteredPlaylistIds }
        }
    val otherItems =
        albums.value + artist.value
    val sortedOtherItems =
        when (sortType) {
            MixSortType.CREATE_DATE ->
                otherItems.sortedBy { item ->
                    when (item) {
                        is Album -> item.album.bookmarkedAt
                        is Artist -> item.artist.bookmarkedAt
                        else -> null
                    }
                }

            MixSortType.NAME ->
                otherItems.sortedWith(
                    compareBy(collator) { item ->
                        when (item) {
                            is Album -> item.album.title
                            is Artist -> item.artist.name
                            else -> ""
                        }
                    },
                )

            MixSortType.LAST_UPDATED ->
                otherItems.sortedBy { item ->
                    when (item) {
                        is Album -> item.album.lastUpdateTime
                        is Artist -> item.artist.lastUpdateTime
                        else -> null
                    }
                }
        }.let { list ->
            if (sortDescending) list.asReversed() else list
        }

    val customPlaylistMode = playlistSortType == PlaylistSortType.CUSTOM
    val canEnterReorderMode = customPlaylistMode && selectedTagIds.isEmpty()
    var reorderEnabled by rememberSaveable { mutableStateOf(false) }
    val canReorderPlaylists = canEnterReorderMode && reorderEnabled
    val listHeaderItems =
        2 + (if (showTiles) 1 else 0)
    val mutableVisiblePlaylists = remember { mutableStateListOf<Playlist>() }
    var dragInfo by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val reorderableState = rememberReorderableLazyListState(
        lazyListState = lazyListState,
        scrollThresholdPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
    ) { from, to ->
        if (!canReorderPlaylists) return@rememberReorderableLazyListState
        if (from.index < listHeaderItems || to.index < listHeaderItems) return@rememberReorderableLazyListState

        val fromIndex = from.index - listHeaderItems
        val toIndex = to.index - listHeaderItems
        if (fromIndex !in mutableVisiblePlaylists.indices || toIndex !in mutableVisiblePlaylists.indices) return@rememberReorderableLazyListState

        val currentDragInfo = dragInfo
        dragInfo =
            if (currentDragInfo == null) {
                fromIndex to toIndex
            } else {
                currentDragInfo.first to toIndex
            }

        mutableVisiblePlaylists.move(fromIndex, toIndex)
    }

    LaunchedEffect(visiblePlaylists, canReorderPlaylists, reorderableState.isAnyItemDragging, dragInfo) {
        if (!canReorderPlaylists) {
            mutableVisiblePlaylists.clear()
            mutableVisiblePlaylists.addAll(visiblePlaylists)
            return@LaunchedEffect
        }

        if (!reorderableState.isAnyItemDragging && dragInfo == null) {
            mutableVisiblePlaylists.clear()
            mutableVisiblePlaylists.addAll(visiblePlaylists)
        }
    }

    LaunchedEffect(reorderableState.isAnyItemDragging, canReorderPlaylists) {
        if (!canReorderPlaylists || reorderableState.isAnyItemDragging) return@LaunchedEffect

        dragInfo ?: return@LaunchedEffect
        database.transaction {
            mutableVisiblePlaylists.forEachIndexed { index, playlist ->
                setPlaylistCustomOrder(playlist.id, index)
            }
        }
        dragInfo = null
    }

    LaunchedEffect(canEnterReorderMode) {
        if (!canEnterReorderMode) reorderEnabled = false
    }

    val allItems =
        if (customPlaylistMode) {
            (visiblePlaylists + sortedOtherItems).distinctBy { it.id }
        } else {
            val combinedItems = (albums.value + artist.value + visiblePlaylists).distinctBy { it.id }
            when (sortType) {
                MixSortType.CREATE_DATE ->
                    combinedItems.sortedBy { item ->
                        when (item) {
                            is Album -> item.album.bookmarkedAt
                            is Artist -> item.artist.bookmarkedAt
                            is Playlist -> item.playlist.createdAt
                            else -> null
                        }
                    }

                MixSortType.NAME ->
                    combinedItems.sortedWith(
                        compareBy(collator) { item ->
                            when (item) {
                                is Album -> item.album.title
                                is Artist -> item.artist.name
                                is Playlist -> item.playlist.name
                                else -> ""
                            }
                        },
                    )

                MixSortType.LAST_UPDATED ->
                    combinedItems.sortedBy { item ->
                        when (item) {
                            is Album -> item.album.lastUpdateTime
                            is Artist -> item.artist.lastUpdateTime
                            is Playlist -> item.playlist.lastUpdateTime
                            else -> null
                        }
                    }
            }.let { list ->
                if (sortDescending) list.asReversed() else list
            }
        }

    ScrollToTopEffect(navController) {
        when (viewType) {
            LibraryViewType.LIST -> lazyListState.animateScrollToItem(0)
            LibraryViewType.GRID -> lazyGridState.animateScrollToItem(0)
        }
    }

    OnTabShownEffect {
         if (ytmSync) {
             withContext(Dispatchers.IO) {
                 viewModel.syncAllLibrary()
             }
         }
    }

    // The older look of the list draws a picture behind every row, so it has no panel.
    val rowModifier: @Composable (Int, Int, Modifier) -> Modifier = { index, last, modifier ->
        if (useNewLibraryDesign) {
            modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        } else {
            modifier.panelRow(isFirst = index == 0, isLast = index == last)
        }
    }

    val headerContent = @Composable {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp),
        ) {
            SortHeader(
                sortType = sortType,
                sortDescending = sortDescending,
                onSortTypeChange = onSortTypeChange,
                onSortDescendingChange = onSortDescendingChange,
                sortTypeText = { sortType ->
                    when (sortType) {
                        MixSortType.CREATE_DATE -> R.string.sort_by_create_date
                        MixSortType.LAST_UPDATED -> R.string.sort_by_last_updated
                        MixSortType.NAME -> R.string.sort_by_name
                    }
                },
            )

            Spacer(Modifier.weight(1f))

            if (canEnterReorderMode) {
                IconButton(
                    onClick = { reorderEnabled = !reorderEnabled },
                    modifier = Modifier.padding(start = 6.dp),
                ) {
                    Icon(
                        painter = painterResource(if (reorderEnabled) R.drawable.lock_open else R.drawable.lock),
                        contentDescription = stringResource(if (reorderEnabled) R.string.stop_reordering else R.string.start_reordering),
                    )
                }
            }

            IconButton(
                onClick = {
                    viewType = viewType.toggle()
                },
                modifier = Modifier.padding(start = 6.dp, end = 6.dp),
            ) {
                Icon(
                    painter =
                    painterResource(
                        when (viewType) {
                            LibraryViewType.LIST -> R.drawable.list
                            LibraryViewType.GRID -> R.drawable.grid_view
                        },
                    ),
                    contentDescription = viewTypeLabel(viewType),
                )
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
    ) {
        when (viewType) {
            LibraryViewType.LIST ->
                LazyColumn(
                    state = lazyListState,
                    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                ) {
                    item(
                        key = "filter",
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        filterContent()
                    }

                    if (showTiles) {
                        item(
                            key = "tiles",
                            contentType = CONTENT_TYPE_HEADER,
                        ) {
                            LibraryTiles(
                                navController = navController,
                                topSize = topSize,
                                showLiked = showLiked,
                                showDownloaded = showDownloaded,
                                showTop = showTop,
                                showCached = showCached,
                            )
                        }
                    }

                    item(
                        key = "header",
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        headerContent()
                    }

                    if (customPlaylistMode) {
                        val otherRows = sortedOtherItems.distinctBy { it.id }
                        val lastRow = visiblePlaylists.size + otherRows.size - 1
                        if (canReorderPlaylists) {
                            itemsIndexed(
                                items = mutableVisiblePlaylists,
                                key = { _, item -> item.id },
                                contentType = { _, _ -> CONTENT_TYPE_PLAYLIST },
                            ) { index, item ->
                                ReorderableItem(
                                    state = reorderableState,
                                    key = item.id,
                                ) {
                                    LibraryPlaylistListItem(
                                        navController = navController,
                                        menuState = menuState,
                                        coroutineScope = coroutineScope,
                                        playlist = item,
                                        useNewDesign = useNewLibraryDesign,
                                        showDragHandle = true,
                                        dragHandleModifier = Modifier.draggableHandle(),
                                        modifier = rowModifier(index, lastRow, Modifier.animateItem()),
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = visiblePlaylists,
                                key = { _, item -> item.id },
                                contentType = { _, _ -> CONTENT_TYPE_PLAYLIST },
                            ) { index, item ->
                                LibraryPlaylistListItem(
                                    navController = navController,
                                    menuState = menuState,
                                    coroutineScope = coroutineScope,
                                    playlist = item,
                                    useNewDesign = useNewLibraryDesign,
                                    modifier = rowModifier(index, lastRow, Modifier.animateItem()),
                                )
                            }
                        }

                        itemsIndexed(
                            items = otherRows,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> CONTENT_TYPE_PLAYLIST },
                        ) { otherIndex, item ->
                            val index = visiblePlaylists.size + otherIndex
                            when (item) {
                                is Artist -> {
                                    ArtistListItem(
                                        artist = item,
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    menuState.show {
                                                        ArtistMenu(
                                                            originalArtist = item,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.more_vert),
                                                    contentDescription = stringResource(R.string.more_options),
                                                )
                                            }
                                        },
                                        modifier = rowModifier(index, lastRow, Modifier.animateItem())
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("artist/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        ArtistMenu(
                                                            originalArtist = item,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }

                                is Album -> {
                                    AlbumListItem(
                                        album = item,
                                        isActive = item.id == mediaMetadata?.album?.id,
                                        isPlaying = isPlaying,
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = item,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.more_vert),
                                                    contentDescription = stringResource(R.string.more_options),
                                                )
                                            }
                                        },
                                        modifier = rowModifier(index, lastRow, Modifier.animateItem())
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("album/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = item,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }

                                else -> {}
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = allItems,
                            key = { _, item -> item.id },
                            contentType = { _, _ -> CONTENT_TYPE_PLAYLIST },
                        ) { index, item ->
                            when (item) {
                                is Playlist -> {
                                    LibraryPlaylistListItem(
                                        navController = navController,
                                        menuState = menuState,
                                        coroutineScope = coroutineScope,
                                        playlist = item,
                                        useNewDesign = useNewLibraryDesign,
                                        modifier = rowModifier(index, allItems.lastIndex, Modifier.animateItem()),
                                    )
                                }

                                is Artist -> {
                                    ArtistListItem(
                                        artist = item,
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    menuState.show {
                                                        ArtistMenu(
                                                            originalArtist = item,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.more_vert),
                                                    contentDescription = stringResource(R.string.more_options),
                                                )
                                            }
                                        },
                                        modifier = rowModifier(index, allItems.lastIndex, Modifier.animateItem())
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("artist/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        ArtistMenu(
                                                            originalArtist = item,
                                                            coroutineScope = coroutineScope,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }

                                is Album -> {
                                    AlbumListItem(
                                        album = item,
                                        isActive = item.id == mediaMetadata?.album?.id,
                                        isPlaying = isPlaying,
                                        trailingContent = {
                                            IconButton(
                                                onClick = {
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = item,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    painter = painterResource(R.drawable.more_vert),
                                                    contentDescription = stringResource(R.string.more_options),
                                                )
                                            }
                                        },
                                        modifier = rowModifier(index, allItems.lastIndex, Modifier.animateItem())
                                            .combinedClickable(
                                                onClick = {
                                                    navController.navigate("album/${item.id}")
                                                },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuState.show {
                                                        AlbumMenu(
                                                            originalAlbum = item,
                                                            navController = navController,
                                                            onDismiss = menuState::dismiss,
                                                        )
                                                    }
                                                },
                                            ),
                                    )
                                }

                                else -> {}
                            }
                        }
                    }
                }

            LibraryViewType.GRID ->
                LazyVerticalGrid(
                    state = lazyGridState,
                    columns =
                    GridCells.Adaptive(
                        minSize = GridThumbnailHeight + if (gridItemSize == GridItemSize.BIG) 24.dp else (-24).dp,
                    ),
                    contentPadding = LocalPlayerAwareWindowInsets.current.asPaddingValues(),
                ) {
                    item(
                        key = "filter",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        filterContent()
                    }

                    if (showTiles) {
                        item(
                            key = "tiles",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = CONTENT_TYPE_HEADER,
                        ) {
                            LibraryTiles(
                                navController = navController,
                                topSize = topSize,
                                showLiked = showLiked,
                                showDownloaded = showDownloaded,
                                showTop = showTop,
                                showCached = showCached,
                            )
                        }
                    }

                    item(
                        key = "header",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_HEADER,
                    ) {
                        headerContent()
                    }

                    items(
                        items = allItems,
                        key = { it.id },
                        contentType = { CONTENT_TYPE_PLAYLIST },
                    ) { item ->
                        when (item) {
                            is Playlist -> {
                                LibraryPlaylistGridItem(
                                    navController = navController,
                                    menuState = menuState,
                                    coroutineScope = coroutineScope,
                                    playlist = item,
                                    modifier = Modifier.animateItem(),
                                )
                            }

                            is Artist -> {
                                ArtistGridItem(
                                    artist = item,
                                    fillMaxWidth = true,
                                    modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("artist/${item.id}")
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    ArtistMenu(
                                                        originalArtist = item,
                                                        coroutineScope = coroutineScope,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        )
                                        .animateItem(),
                                )
                            }

                            is Album -> {
                                AlbumGridItem(
                                    album = item,
                                    isActive = item.id == mediaMetadata?.album?.id,
                                    isPlaying = isPlaying,
                                    coroutineScope = coroutineScope,
                                    fillMaxWidth = true,
                                    modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                navController.navigate("album/${item.id}")
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                menuState.show {
                                                    AlbumMenu(
                                                        originalAlbum = item,
                                                        navController = navController,
                                                        onDismiss = menuState::dismiss,
                                                    )
                                                }
                                            },
                                        )
                                        .animateItem(),
                                )
                            }

                            else -> {}
                        }
                    }
                }
        }
    }
}
