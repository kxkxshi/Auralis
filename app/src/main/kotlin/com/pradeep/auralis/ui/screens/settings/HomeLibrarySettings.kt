/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.pradeep.auralis.LocalDatabase
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.ChipSortTypeKey
import com.pradeep.auralis.constants.DefaultOpenTabKey
import com.pradeep.auralis.constants.GridItemSize
import com.pradeep.auralis.constants.GridItemsSizeKey
import com.pradeep.auralis.constants.LibraryFilter
import com.pradeep.auralis.constants.QuickPicks
import com.pradeep.auralis.constants.QuickPicksKey
import com.pradeep.auralis.constants.ShowCachedPlaylistKey
import com.pradeep.auralis.constants.ShowDownloadedPlaylistKey
import com.pradeep.auralis.constants.ShowGreetingKey
import com.pradeep.auralis.constants.ShowHomeCategoryChipsKey
import com.pradeep.auralis.constants.ShowLikedPlaylistKey
import com.pradeep.auralis.constants.ShowTagsInLibraryKey
import com.pradeep.auralis.constants.ShowTopPlaylistKey
import com.pradeep.auralis.constants.SlimNavBarKey
import com.pradeep.auralis.constants.SwipeToSongKey
import com.pradeep.auralis.constants.TopSize
import com.pradeep.auralis.constants.UseNewLibraryDesignKey
import com.pradeep.auralis.constants.UserNameKey
import com.pradeep.auralis.ui.component.EditTextPreference
import com.pradeep.auralis.ui.component.EnumListPreference
import com.pradeep.auralis.ui.component.ListPreference
import com.pradeep.auralis.ui.component.RowWhen
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.ui.component.TagsManagementDialog
import com.pradeep.auralis.utils.cleanUserName
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference

@Composable
fun HomeLibrarySettings(navController: NavController) {
    val (greeting, onGreetingChange) = rememberPreference(ShowGreetingKey, defaultValue = true)
    val (userName, onUserNameChange) = rememberPreference(UserNameKey, defaultValue = "")
    val (openTab, onOpenTabChange) = rememberEnumPreference(DefaultOpenTabKey, NavigationTab.HOME)
    val (moodChips, onMoodChipsChange) = rememberPreference(ShowHomeCategoryChipsKey, defaultValue = true)
    val (quickPicks, onQuickPicksChange) = rememberEnumPreference(QuickPicksKey, QuickPicks.QUICK_PICKS)
    val (slimNav, onSlimNavChange) = rememberPreference(SlimNavBarKey, defaultValue = false)
    val (libraryChip, onLibraryChipChange) = rememberEnumPreference(ChipSortTypeKey, LibraryFilter.LIBRARY)
    val (tags, onTagsChange) = rememberPreference(ShowTagsInLibraryKey, defaultValue = true)
    val (coverSize, onCoverSizeChange) = rememberEnumPreference(GridItemsSizeKey, GridItemSize.SMALL)
    val (swipeSongs, onSwipeSongsChange) = rememberPreference(SwipeToSongKey, defaultValue = false)
    val (newLibrary, onNewLibraryChange) = rememberPreference(UseNewLibraryDesignKey, defaultValue = false)
    val (liked, onLikedChange) = rememberPreference(ShowLikedPlaylistKey, defaultValue = true)
    val (downloaded, onDownloadedChange) = rememberPreference(ShowDownloadedPlaylistKey, defaultValue = true)
    val (top, onTopChange) = rememberPreference(ShowTopPlaylistKey, defaultValue = true)
    val (topSize, onTopSizeChange) = rememberPreference(TopSize, defaultValue = "50")
    val (cached, onCachedChange) = rememberPreference(ShowCachedPlaylistKey, defaultValue = true)

    val database = LocalDatabase.current
    var isTagsDialogOpen by remember { mutableStateOf(false) }
    if (isTagsDialogOpen) {
        TagsManagementDialog(database = database, onDismiss = { isTagsDialogOpen = false })
    }

    SettingsPage(title = stringResource(R.string.home_and_library), navController = navController) {
        SettingsGroup(stringResource(R.string.greeting)) {
            SwitchRow(
                title = stringResource(R.string.greeting_on_home),
                description = stringResource(R.string.greeting_on_home_desc),
                checked = greeting,
                onCheckedChange = onGreetingChange,
            )
            // Friends in Listen Together see the name too, so it stays when the greeting is off.
            EditTextPreference(
                title = stringResource(R.string.your_name),
                description = stringResource(R.string.your_name_desc),
                value = userName,
                onValueChange = { onUserNameChange(cleanUserName(it)) },
                isInputValid = { true },
            )
        }

        SettingsGroup(stringResource(R.string.home)) {
            EnumListPreference(
                title = stringResource(R.string.default_open_tab),
                selectedValue = openTab,
                onValueSelected = onOpenTabChange,
                valueText = {
                    when (it) {
                        NavigationTab.HOME -> stringResource(R.string.home)
                        NavigationTab.SEARCH -> stringResource(R.string.search)
                        NavigationTab.LIBRARY -> stringResource(R.string.filter_library)
                    }
                },
            )
            SwitchRow(
                title = stringResource(R.string.show_home_category_chips),
                description = stringResource(R.string.show_home_category_chips_desc),
                checked = moodChips,
                onCheckedChange = onMoodChipsChange,
            )
            ListPreference(
                title = stringResource(R.string.set_quick_picks),
                selectedValue = quickPicks,
                values = listOf(QuickPicks.QUICK_PICKS, QuickPicks.LAST_LISTEN),
                onValueSelected = onQuickPicksChange,
                valueText = {
                    when (it) {
                        QuickPicks.QUICK_PICKS -> stringResource(R.string.quick_picks)
                        QuickPicks.LAST_LISTEN -> stringResource(R.string.last_song_listened)
                    }
                },
            )
            SwitchRow(
                title = stringResource(R.string.slim_navbar),
                checked = slimNav,
                onCheckedChange = onSlimNavChange,
            )
        }

        SettingsGroup(stringResource(R.string.filter_library)) {
            ListPreference(
                title = stringResource(R.string.default_lib_chips),
                selectedValue = libraryChip,
                values = listOf(
                    LibraryFilter.LIBRARY,
                    LibraryFilter.PLAYLISTS,
                    LibraryFilter.SONGS,
                    LibraryFilter.ALBUMS,
                    LibraryFilter.ARTISTS,
                ),
                onValueSelected = onLibraryChipChange,
                valueText = {
                    when (it) {
                        LibraryFilter.SONGS -> stringResource(R.string.songs)
                        LibraryFilter.ARTISTS -> stringResource(R.string.artists)
                        LibraryFilter.ALBUMS -> stringResource(R.string.albums)
                        LibraryFilter.PLAYLISTS -> stringResource(R.string.playlists)
                        LibraryFilter.LIBRARY -> stringResource(R.string.filter_library)
                    }
                },
            )
            SwitchRow(
                title = stringResource(R.string.show_tags_in_library),
                description = stringResource(R.string.show_tags_in_library_desc),
                checked = tags,
                onCheckedChange = onTagsChange,
            )
            EnumListPreference(
                title = stringResource(R.string.grid_cell_size),
                selectedValue = coverSize,
                onValueSelected = onCoverSizeChange,
                valueText = {
                    when (it) {
                        GridItemSize.BIG -> stringResource(R.string.big)
                        GridItemSize.SMALL -> stringResource(R.string.small)
                    }
                },
            )
            SwitchRow(
                title = stringResource(R.string.swipe_songs),
                description = stringResource(R.string.swipe_song_to_add),
                checked = swipeSongs,
                onCheckedChange = onSwipeSongsChange,
            )
            SwitchRow(
                title = stringResource(R.string.new_library_design),
                description = stringResource(R.string.new_library_design_description),
                checked = newLibrary,
                onCheckedChange = onNewLibraryChange,
            )
            SettingsLink(
                title = stringResource(R.string.manage_playlist_tags),
                description = stringResource(R.string.manage_playlist_tags_desc),
                onClick = { isTagsDialogOpen = true },
            )
        }

        SettingsGroup(stringResource(R.string.auto_playlists)) {
            SwitchRow(title = stringResource(R.string.show_liked_playlist), checked = liked, onCheckedChange = onLikedChange)
            SwitchRow(
                title = stringResource(R.string.show_downloaded_playlist),
                checked = downloaded,
                onCheckedChange = onDownloadedChange,
            )
            SwitchRow(title = stringResource(R.string.show_top_playlist), checked = top, onCheckedChange = onTopChange)
            RowWhen(top) {
                EditTextPreference(
                    title = stringResource(R.string.top_length),
                    value = topSize,
                    isInputValid = { text -> text.toIntOrNull()?.let { it > 0 } == true },
                    onValueChange = onTopSizeChange,
                )
            }
            SwitchRow(title = stringResource(R.string.show_cached_playlist), checked = cached, onCheckedChange = onCachedChange)
        }
    }
}
