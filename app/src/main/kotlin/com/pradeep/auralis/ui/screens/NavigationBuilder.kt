/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.ui.screens

import com.pradeep.auralis.ui.component.MainTabsState
import com.pradeep.auralis.ui.component.MainTabSlot
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.DarkModeKey
import com.pradeep.auralis.constants.PureBlackKey
import com.pradeep.auralis.ui.component.BottomSheet
import com.pradeep.auralis.ui.component.BottomSheetMenu
import com.pradeep.auralis.ui.component.LocalMenuState
import com.pradeep.auralis.ui.component.rememberBottomSheetState
import com.pradeep.auralis.ui.screens.BrowseScreen
import com.pradeep.auralis.ui.screens.artist.ArtistAlbumsScreen
import com.pradeep.auralis.ui.screens.artist.ArtistItemsScreen
import com.pradeep.auralis.ui.screens.artist.ArtistScreen
import com.pradeep.auralis.ui.screens.artist.ArtistSongsScreen
import com.pradeep.auralis.ui.screens.library.LibraryScreen
import com.pradeep.auralis.ui.screens.playlist.AutoPlaylistScreen
import com.pradeep.auralis.ui.screens.playlist.LocalPlaylistScreen
import com.pradeep.auralis.ui.screens.playlist.OnlinePlaylistScreen
import com.pradeep.auralis.ui.screens.playlist.TopPlaylistScreen
import com.pradeep.auralis.ui.screens.playlist.CachePlaylistScreen
import com.pradeep.auralis.ui.screens.search.OnlineSearchResult
import com.pradeep.auralis.ui.screens.settings.AboutScreen
import com.pradeep.auralis.ui.screens.settings.AdvancedSettings
import com.pradeep.auralis.ui.screens.settings.AuralisAccountSettingsScreen
import com.pradeep.auralis.ui.screens.settings.BackupAndRestore
import com.pradeep.auralis.ui.screens.settings.ChangelogScreen
import com.pradeep.auralis.ui.screens.settings.ContentSettings
import com.pradeep.auralis.ui.screens.settings.CustomizeBackground
import com.pradeep.auralis.ui.screens.settings.FeedbackScreen
import com.pradeep.auralis.ui.screens.settings.HomeLibrarySettings
import com.pradeep.auralis.ui.screens.settings.IntegrationScreen
import com.pradeep.auralis.ui.screens.settings.LastFMSettings
import com.pradeep.auralis.ui.screens.settings.LyricsSettings
import com.pradeep.auralis.ui.screens.settings.MusicTogetherScreen
import com.pradeep.auralis.ui.screens.settings.PalettePickerScreen
import com.pradeep.auralis.ui.screens.settings.PlayerLookSettings
import com.pradeep.auralis.ui.screens.settings.PlayerSettings
import com.pradeep.auralis.ui.screens.settings.PoTokenScreen
import com.pradeep.auralis.ui.screens.settings.PrivacySettings
import com.pradeep.auralis.ui.screens.settings.SettingsScreen
import com.pradeep.auralis.ui.screens.settings.SettingsSearch
import com.pradeep.auralis.ui.screens.settings.SongBarSettings
import com.pradeep.auralis.ui.screens.settings.SpotifyImportScreen
import com.pradeep.auralis.ui.screens.settings.StorageSettings
import com.pradeep.auralis.ui.screens.settings.ThemeCreatorScreen
import com.pradeep.auralis.ui.screens.settings.ThemeSettings
import com.pradeep.auralis.ui.utils.ShowMediaInfo
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference

/** Opens a main tab from anywhere, the same way as the bar does. */
fun NavController.navigateToTab(screen: Screens) {
    navigate(screen.route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** The screen behind each main tab. The nav graph only holds a slot for it, see [MainTabsState]. */
@Composable
fun MainTabScreen(
    route: String,
    navController: NavHostController,
) {
    when (route) {
        Screens.Home.route -> HomeScreen(navController)
        Screens.Together.route -> MusicTogetherScreen(navController)
        Screens.Stats.route -> StatsScreen(navController)
        Screens.History.route -> HistoryScreen(navController)
        Screens.Library.route -> LibraryScreen(navController)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun NavGraphBuilder.navigationBuilder(
    navController: NavHostController,
    scrollBehavior: TopAppBarScrollBehavior,
    mainTabs: MainTabsState,
) {
    mainTabs.tabs.forEach { tab ->
        composable(tab.route!!) { MainTabSlot(mainTabs, tab) }
    }
    composable("year_in_music") {
        YearInMusicScreen(navController)
    }
    composable("mood_and_genres") {
        MoodAndGenresScreen(navController, scrollBehavior)
    }

    composable("new_release") {
        NewReleaseScreen(navController, scrollBehavior)
    }
    composable("charts_screen") {
       ChartsScreen(navController)
    }
    composable(
        route = "browse/{browseId}",
        arguments = listOf(
            navArgument("browseId") {
                type = NavType.StringType
            }
        )
    ) {
        BrowseScreen(
            navController,
            scrollBehavior,
            it.arguments?.getString("browseId")
        )
    }
    composable(
        route = "search/{query}",
        arguments =
        listOf(
            navArgument("query") {
                type = NavType.StringType
            },
        ),
        enterTransition = {
            fadeIn(tween(250))
        },
        exitTransition = {
            if (targetState.destination.route?.startsWith("search/") == true) {
                fadeOut(tween(200))
            } else {
                fadeOut(tween(200)) + slideOutHorizontally { -it / 2 }
            }
        },
        popEnterTransition = {
            if (initialState.destination.route?.startsWith("search/") == true) {
                fadeIn(tween(250))
            } else {
                fadeIn(tween(250)) + slideInHorizontally { -it / 2 }
            }
        },
        popExitTransition = {
            fadeOut(tween(200))
        },
    ) {
        OnlineSearchResult(navController)
    }
    composable(
        route = "album/{albumId}",
        arguments =
        listOf(
            navArgument("albumId") {
                type = NavType.StringType
            },
        ),
    ) {
        AlbumScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}",
        arguments =
        listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
        ),
    ) {
        ArtistScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}/songs",
        arguments =
        listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
        ),
    ) {
        ArtistSongsScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}/albums",
        arguments = listOf(
            navArgument("artistId") {
                type = NavType.StringType
            }
        )
    ) {
        ArtistAlbumsScreen(navController, scrollBehavior)
    }
    composable(
        route = "artist/{artistId}/items?browseId={browseId}&params={params}",
        arguments =
        listOf(
            navArgument("artistId") {
                type = NavType.StringType
            },
            navArgument("browseId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("params") {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) {
        ArtistItemsScreen(navController, scrollBehavior)
    }
    composable(
        route = "online_playlist/{playlistId}",
        arguments =
        listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            },
        ),
    ) {
        OnlinePlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "local_playlist/{playlistId}",
        arguments =
        listOf(
            navArgument("playlistId") {
                type = NavType.StringType
            },
        ),
    ) {
        LocalPlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "auto_playlist/{playlist}",
        arguments =
        listOf(
            navArgument("playlist") {
                type = NavType.StringType
            },
        ),
    ) {
        AutoPlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "cache_playlist/{playlist}",
        arguments =
            listOf(
                navArgument("playlist") {
                    type = NavType.StringType
            },
        ),
    ) {
        CachePlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "top_playlist/{top}",
        arguments =
        listOf(
            navArgument("top") {
                type = NavType.StringType
            },
        ),
    ) {
        TopPlaylistScreen(navController, scrollBehavior)
    }
    composable(
        route = "youtube_browse/{browseId}?params={params}",
        arguments =
        listOf(
            navArgument("browseId") {
                type = NavType.StringType
                nullable = true
            },
            navArgument("params") {
                type = NavType.StringType
                nullable = true
            },
        ),
    ) {
        YouTubeBrowseScreen(navController)
    }
    composable("settings") {
        SettingsScreen(navController)
    }
    composable("settings/search") {
        SettingsSearch(navController)
    }
    composable("settings/account") {
        AuralisAccountSettingsScreen(navController)
    }
    composable("settings/appearance") {
        ThemeSettings(navController)
    }
    composable("settings/appearance/palette_picker") {
        PalettePickerScreen(navController)
    }
    composable("settings/appearance/theme_creator") {
        ThemeCreatorScreen(navController)
    }
    composable("settings/player_look") {
        PlayerLookSettings(navController)
    }
    composable("settings/song_bar") {
        SongBarSettings(navController)
    }
    composable("settings/home_library") {
        HomeLibrarySettings(navController)
    }
    composable("settings/lyrics") {
        LyricsSettings(navController)
    }
    composable("settings/content") {
        ContentSettings(navController)
    }
    composable("settings/player") {
        PlayerSettings(navController)
    }
    composable("settings/storage") {
        StorageSettings(navController)
    }
    composable("settings/privacy") {
        PrivacySettings(navController)
    }
    composable("settings/backup_restore") {
        BackupAndRestore(navController)
    }
    composable("settings/spotify_import") {
        SpotifyImportScreen(navController)
    }
    composable("settings/feedback") {
        FeedbackScreen(navController)
    }
    composable("settings/integration") {
        IntegrationScreen(navController)
    }
    composable("settings/lastfm") {
        LastFMSettings(navController)
    }
    composable("settings/advanced") {
        AdvancedSettings(navController)
    }
    composable("settings/changelog") {
        ChangelogScreen(navController)
    }
    composable("settings/about") {
        AboutScreen(navController)
    }
    composable("settings/po_token") {
        PoTokenScreen(navController)
    }
    composable("customize_background") {
        CustomizeBackground(navController)
    }
    composable("login") {
        LoginScreen(navController)
    }
}
