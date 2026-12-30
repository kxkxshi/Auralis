/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage

/**
 * A setting that the search can find.
 *
 * @param route the page it is on, after "settings/"
 * @param oldName what older versions called it, for people who still look for that
 */
internal data class SettingEntry(
    @StringRes val title: Int,
    val route: String,
    val oldName: String = "",
    val isPage: Boolean = false,
)

/** The entries with every word of [query] in the title, the old name or the name of their page. */
internal fun findSettings(
    query: String,
    entries: List<SettingEntry>,
    text: (Int) -> String,
): List<SettingEntry> {
    val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    val pageTitles = entries.filter { it.isPage }.associate { it.route to text(it.title) }
    return entries
        .mapNotNull { entry ->
            val title = text(entry.title).lowercase()
            val all = "$title ${entry.oldName} ${pageTitles[entry.route].orEmpty()}".lowercase()
            val rank =
                when {
                    !words.all { it in all } -> return@mapNotNull null
                    title.startsWith(words.first()) -> 0
                    words.all { it in title } -> 1
                    words.all { it in entry.oldName.lowercase() } -> 2
                    else -> 3
                }
            rank to entry
        }.sortedBy { it.first }
        .map { it.second }
}

@Composable
fun SettingsSearch(navController: NavController) {
    val resources = LocalResources.current
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query, resources) { findSettings(query, AllSettings, resources::getString) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }

    SettingsPage(title = stringResource(R.string.search_settings), navController = navController, hasSearch = false) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.search_settings)) },
            leadingIcon = { Icon(painterResource(R.drawable.search), contentDescription = null) },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp)
                .fillMaxWidth()
                .focusRequester(focus),
        )
        if (found.isNotEmpty()) {
            SettingsGroup {
                found.forEach { entry ->
                    val page = AllSettings.first { it.isPage && it.route == entry.route }
                    SettingsLink(
                        title = stringResource(entry.title),
                        description = if (entry.isPage) null else stringResource(page.title),
                        onClick = { navController.navigate("settings/${entry.route}") },
                    )
                }
            }
        } else if (query.isNotBlank()) {
            Text(
                text = stringResource(R.string.no_settings_found),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}

internal val AllSettings: List<SettingEntry> =
    listOf(
        // Theme
        SettingEntry(R.string.theme, "appearance", "Appearance", isPage = true),
        SettingEntry(R.string.moving_lights, "appearance"),
        SettingEntry(R.string.enable_dynamic_theme, "appearance", "Enable dynamic theme"),
        SettingEntry(R.string.random_theme_on_startup, "appearance", "Random theme on startup"),
        SettingEntry(R.string.color_palette, "appearance", "Color Palette"),
        SettingEntry(R.string.theme_creator_title, "appearance", "Theme Creator"),
        SettingEntry(R.string.dark_theme, "appearance"),
        SettingEntry(R.string.pure_black, "appearance"),
        SettingEntry(R.string.special_themes, "appearance"),
        SettingEntry(R.string.liquid_glass, "appearance"),
        SettingEntry(R.string.disable_blur, "appearance", "Disable blur effects"),
        SettingEntry(R.string.use_system_font, "appearance", "Use system font"),
        SettingEntry(R.string.look_aurora, "appearance"),
        // Player look
        SettingEntry(R.string.player_look, "player_look", isPage = true),
        SettingEntry(R.string.player_design_style, "player_look", "Player design style"),
        SettingEntry(R.string.player_buttons_style, "player_look", "Player button colors"),
        SettingEntry(R.string.player_background_style, "player_look", "Player background style"),
        SettingEntry(R.string.customized_background, "player_look", "Customized background"),
        SettingEntry(R.string.new_mini_player_design, "player_look", "New mini player design"),
        SettingEntry(R.string.auralis_canvas, "player_look", "Auralis Canvas"),
        SettingEntry(R.string.hide_player_thumbnail, "player_look", "Hide Player Thumbnail"),
        SettingEntry(R.string.crop_thumbnail_to_square, "player_look", "Crop thumbnails to 1:1"),
        SettingEntry(R.string.round_corners, "player_look"),
        SettingEntry(R.string.enable_swipe_thumbnail, "player_look", "Enable swipe to change song"),
        SettingEntry(R.string.swipe_sensitivity, "player_look", "Mini player swipe sensitivity"),
        // Song bar
        SettingEntry(R.string.song_bar, "song_bar", "Player slider style", isPage = true),
        // Home and library
        SettingEntry(R.string.home_and_library, "home_library", isPage = true),
        SettingEntry(R.string.greeting_on_home, "home_library"),
        SettingEntry(R.string.your_name, "home_library"),
        SettingEntry(R.string.default_open_tab, "home_library", "Default open tab"),
        SettingEntry(R.string.show_home_category_chips, "home_library", "Show home category chips"),
        SettingEntry(R.string.set_quick_picks, "home_library", "Set quick picks"),
        SettingEntry(R.string.slim_navbar, "home_library", "Slim bottom navigation bar"),
        SettingEntry(R.string.default_lib_chips, "home_library", "Change default library chip"),
        SettingEntry(R.string.show_tags_in_library, "home_library"),
        SettingEntry(R.string.grid_cell_size, "home_library", "Grid cell size"),
        SettingEntry(R.string.swipe_songs, "home_library"),
        SettingEntry(R.string.new_library_design, "home_library"),
        SettingEntry(R.string.manage_playlist_tags, "home_library", "Playlist Tags"),
        SettingEntry(R.string.show_liked_playlist, "home_library", "Show Liked playlist"),
        SettingEntry(R.string.show_downloaded_playlist, "home_library", "Show Downloaded playlist"),
        SettingEntry(R.string.show_top_playlist, "home_library", "Show Top playlist"),
        SettingEntry(R.string.top_length, "home_library", "My Top list length"),
        SettingEntry(R.string.show_cached_playlist, "home_library", "Show Cached playlist"),
        // Player and audio
        SettingEntry(R.string.player_and_audio, "player", isPage = true),
        SettingEntry(R.string.audio_quality, "player"),
        SettingEntry(R.string.equalizer, "player"),
        SettingEntry(R.string.audio_crossfade_title, "player"),
        SettingEntry(R.string.skip_silence, "player"),
        SettingEntry(R.string.audio_normalization, "player", "Audio normalization"),
        SettingEntry(R.string.network_metered_title, "player", "Treat network as metered"),
        SettingEntry(R.string.persistent_queue, "player"),
        SettingEntry(R.string.permanent_shuffle, "player", "Permanent shuffle mode"),
        SettingEntry(R.string.auto_download_on_like, "player", "Auto download on like"),
        SettingEntry(R.string.auto_skip_next_on_error, "player", "Auto skip to next song when error occurs"),
        SettingEntry(R.string.seek_seconds_addup, "player", "Progressive seek"),
        SettingEntry(R.string.history_duration, "player", "History duration"),
        SettingEntry(R.string.artist_separators, "player", "Symbols to split artists"),
        SettingEntry(R.string.auto_start_on_bluetooth, "player", "Auto-start on Bluetooth connect"),
        SettingEntry(R.string.pause_on_device_mute, "player", "Pause when device volume is 0"),
        SettingEntry(R.string.stop_music_on_task_clear, "player", "Stop music on task clear"),
        // Lyrics
        SettingEntry(R.string.lyrics, "lyrics", isPage = true),
        SettingEntry(R.string.lyrics_text_size, "lyrics", "Lyrics text size"),
        SettingEntry(R.string.lyrics_line_spacing, "lyrics", "Lyrics line spacing"),
        SettingEntry(R.string.lyrics_text_position, "lyrics", "Lyrics text position"),
        SettingEntry(R.string.lyrics_animation_style, "lyrics", "Lyrics animation style"),
        SettingEntry(R.string.lyrics_click_change, "lyrics", "Change lyrics on click"),
        SettingEntry(R.string.lyrics_auto_scroll, "lyrics", "Auto scroll lyrics"),
        SettingEntry(R.string.lyrics_engine, "lyrics"),
        SettingEntry(R.string.lyrics_romanize_japanese, "lyrics", "Romanize japanese lyrics"),
        SettingEntry(R.string.lyrics_romanize_korean, "lyrics", "Romanize korean lyrics"),
        SettingEntry(R.string.set_first_lyrics_provider, "lyrics", "Preferred lyrics provider"),
        SettingEntry(R.string.enable_lrclib, "lyrics", "Enable LrcLib lyrics provider"),
        SettingEntry(R.string.enable_kugou, "lyrics", "Enable KuGou lyrics provider"),
        SettingEntry(R.string.enable_betterlyrics, "lyrics", "Enable BetterLyrics"),
        SettingEntry(R.string.enable_simpmusic_lyrics, "lyrics", "Enable SimpMusic lyrics"),
        SettingEntry(R.string.preload_queue_lyrics, "lyrics", "Preload queue lyrics"),
        SettingEntry(R.string.queue_lyrics_preload_count, "lyrics", "Number of songs to preload"),
        // Content
        SettingEntry(R.string.content, "content", isPage = true),
        SettingEntry(R.string.app_language, "content"),
        SettingEntry(R.string.content_language, "content", "Default content language"),
        SettingEntry(R.string.content_country, "content", "Default content country"),
        SettingEntry(R.string.hide_explicit, "content"),
        SettingEntry(R.string.hide_video, "content"),
        // Account
        SettingEntry(R.string.account, "account", isPage = true),
        SettingEntry(R.string.log_out, "account"),
        SettingEntry(R.string.select_playlist_to_sync, "account"),
        SettingEntry(R.string.login_with_token, "account"),
        SettingEntry(R.string.log_in, "account"),
        // Integration
        SettingEntry(R.string.integration, "integration", isPage = true),
        SettingEntry(R.string.listenbrainz_scrobbling, "integration"),
        SettingEntry(R.string.set_listenbrainz_token, "integration"),
        // Last.fm Integration
        SettingEntry(R.string.lastfm_integration, "lastfm", isPage = true),
        SettingEntry(R.string.enable_scrobbling, "lastfm"),
        SettingEntry(R.string.lastfm_now_playing, "lastfm"),
        SettingEntry(R.string.scrobble_min_track_duration, "lastfm"),
        SettingEntry(R.string.scrobble_delay_percent, "lastfm"),
        SettingEntry(R.string.scrobble_delay_minutes, "lastfm"),
        // Privacy
        SettingEntry(R.string.privacy, "privacy", isPage = true),
        SettingEntry(R.string.pause_listen_history, "privacy"),
        SettingEntry(R.string.clear_listen_history, "privacy"),
        SettingEntry(R.string.pause_search_history, "privacy"),
        SettingEntry(R.string.clear_search_history, "privacy"),
        SettingEntry(R.string.disable_screenshot, "privacy", "Disable screenshot"),
        // Storage
        SettingEntry(R.string.storage, "storage", isPage = true),
        SettingEntry(R.string.smart_trimmer, "storage"),
        SettingEntry(R.string.max_cache_size, "storage"),
        SettingEntry(R.string.song_cache, "storage"),
        SettingEntry(R.string.image_cache, "storage"),
        SettingEntry(R.string.canvas_cache, "storage"),
        SettingEntry(R.string.downloaded_songs, "storage"),
        // Backup and restore
        SettingEntry(R.string.backup_restore, "backup_restore", isPage = true),
        SettingEntry(R.string.action_backup, "backup_restore"),
        SettingEntry(R.string.action_restore, "backup_restore"),
        SettingEntry(R.string.spotify_import, "backup_restore"),
        SettingEntry(R.string.import_m3u, "backup_restore"),
        SettingEntry(R.string.import_csv, "backup_restore"),
        // Send feedback
        SettingEntry(R.string.feedback, "feedback", isPage = true),
        // About
        SettingEntry(R.string.about, "about", isPage = true),
        // Advanced
        SettingEntry(R.string.advanced, "advanced", "Misc", isPage = true),
        SettingEntry(R.string.audio_offload, "advanced", "Audio offload"),
        SettingEntry(R.string.enable_proxy, "advanced", "Enable proxy"),
        SettingEntry(R.string.proxy_type, "advanced"),
        SettingEntry(R.string.proxy_url, "advanced"),
        SettingEntry(R.string.stream_bypass_proxy, "advanced", "Bypass proxy for streams"),
        SettingEntry(R.string.debug_logs, "advanced", "Debug Logs"),
        SettingEntry(R.string.share_logs, "advanced"),
        SettingEntry(R.string.show_nerd_stats, "advanced", "Show nerd stats"),
        SettingEntry(R.string.display_codec_on_player, "advanced", "Display Codec on Player"),
        SettingEntry(R.string.player_stream_client, "advanced", "Playback client"),
        // PO tokens
        SettingEntry(R.string.po_token_generation, "po_token", "PO Token Generation", isPage = true),
        SettingEntry(R.string.web_client_po_token, "po_token"),
        SettingEntry(R.string.use_visitor_data, "po_token"),
    )
