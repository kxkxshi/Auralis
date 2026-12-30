/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.Preferences
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.ArtistSeparatorsKey
import com.pradeep.auralis.constants.AudioCrossfadeDurationKey
import com.pradeep.auralis.constants.AudioNormalizationKey
import com.pradeep.auralis.constants.AudioOffload
import com.pradeep.auralis.constants.AudioQualityKey
import com.pradeep.auralis.constants.AuralisCanvasKey
import com.pradeep.auralis.constants.AuroraMovesKey
import com.pradeep.auralis.constants.AutoDownloadOnLikeKey
import com.pradeep.auralis.constants.AutoSkipNextOnErrorKey
import com.pradeep.auralis.constants.AutoStartOnBluetoothKey
import com.pradeep.auralis.constants.ChipSortTypeKey
import com.pradeep.auralis.constants.CropThumbnailToSquareKey
import com.pradeep.auralis.constants.CustomThemeColorKey
import com.pradeep.auralis.constants.DarkModeKey
import com.pradeep.auralis.constants.DefaultOpenTabKey
import com.pradeep.auralis.constants.DisableBlurKey
import com.pradeep.auralis.constants.DynamicThemeKey
import com.pradeep.auralis.constants.EnableBetterLyricsKey
import com.pradeep.auralis.constants.EnableKugouKey
import com.pradeep.auralis.constants.EnableLrcLibKey
import com.pradeep.auralis.constants.EnableSimpMusicLyricsKey
import com.pradeep.auralis.constants.EqualizerBandLevelsMbKey
import com.pradeep.auralis.constants.EqualizerBassBoostEnabledKey
import com.pradeep.auralis.constants.EqualizerBassBoostStrengthKey
import com.pradeep.auralis.constants.EqualizerEnabledKey
import com.pradeep.auralis.constants.EqualizerOutputGainEnabledKey
import com.pradeep.auralis.constants.EqualizerOutputGainMbKey
import com.pradeep.auralis.constants.EqualizerSelectedProfileIdKey
import com.pradeep.auralis.constants.EqualizerVirtualizerEnabledKey
import com.pradeep.auralis.constants.EqualizerVirtualizerStrengthKey
import com.pradeep.auralis.constants.GridItemsSizeKey
import com.pradeep.auralis.constants.HideExplicitKey
import com.pradeep.auralis.constants.HidePlayerThumbnailKey
import com.pradeep.auralis.constants.HideVideoKey
import com.pradeep.auralis.constants.HistoryDuration
import com.pradeep.auralis.constants.LiquidGlassKey
import com.pradeep.auralis.constants.LyricsAnimationStyleKey
import com.pradeep.auralis.constants.LyricsClickKey
import com.pradeep.auralis.constants.LyricsLineSpacingKey
import com.pradeep.auralis.constants.LyricsRomanizeJapaneseKey
import com.pradeep.auralis.constants.LyricsRomanizeKoreanKey
import com.pradeep.auralis.constants.LyricsScrollKey
import com.pradeep.auralis.constants.LyricsTextPositionKey
import com.pradeep.auralis.constants.LyricsTextSizeKey
import com.pradeep.auralis.constants.NetworkMeteredKey
import com.pradeep.auralis.constants.PauseOnDeviceMuteKey
import com.pradeep.auralis.constants.PermanentShuffleKey
import com.pradeep.auralis.constants.PersistentQueueKey
import com.pradeep.auralis.constants.PlayerBackgroundStyleKey
import com.pradeep.auralis.constants.PlayerButtonsStyleKey
import com.pradeep.auralis.constants.PlayerDesignStyleKey
import com.pradeep.auralis.constants.PlayerStreamClientKey
import com.pradeep.auralis.constants.PreferredLyricsProviderKey
import com.pradeep.auralis.constants.PreloadQueueLyricsEnabledKey
import com.pradeep.auralis.constants.ProxyEnabledKey
import com.pradeep.auralis.constants.ProxyTypeKey
import com.pradeep.auralis.constants.ProxyUrlKey
import com.pradeep.auralis.constants.PureBlackKey
import com.pradeep.auralis.constants.QueueLyricsPreloadCountKey
import com.pradeep.auralis.constants.QuickPicksKey
import com.pradeep.auralis.constants.RandomThemeOnStartupKey
import com.pradeep.auralis.constants.SeekExtraSeconds
import com.pradeep.auralis.constants.ShowCachedPlaylistKey
import com.pradeep.auralis.constants.ShowCodecOnPlayerKey
import com.pradeep.auralis.constants.ShowDebugLogsKey
import com.pradeep.auralis.constants.ShowDownloadedPlaylistKey
import com.pradeep.auralis.constants.ShowGreetingKey
import com.pradeep.auralis.constants.ShowHomeCategoryChipsKey
import com.pradeep.auralis.constants.ShowLikedPlaylistKey
import com.pradeep.auralis.constants.ShowNerdStatsKey
import com.pradeep.auralis.constants.ShowTagsInLibraryKey
import com.pradeep.auralis.constants.ShowTopPlaylistKey
import com.pradeep.auralis.constants.SkipSilenceKey
import com.pradeep.auralis.constants.SliderStyleKey
import com.pradeep.auralis.constants.SlimNavBarKey
import com.pradeep.auralis.constants.SongBarStyleKey
import com.pradeep.auralis.constants.SpecialThemesKey
import com.pradeep.auralis.constants.StopMusicOnTaskClearKey
import com.pradeep.auralis.constants.StreamBypassProxyKey
import com.pradeep.auralis.constants.SwipeSensitivityKey
import com.pradeep.auralis.constants.SwipeThumbnailKey
import com.pradeep.auralis.constants.SwipeToSongKey
import com.pradeep.auralis.constants.ThumbnailCornerRadiusKey
import com.pradeep.auralis.constants.TopSize
import com.pradeep.auralis.constants.UseLyricsV2Key
import com.pradeep.auralis.constants.UseNewLibraryDesignKey
import com.pradeep.auralis.constants.UseNewMiniPlayerDesignKey
import com.pradeep.auralis.constants.UseSystemFontKey
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.ui.component.ConfirmDialog
import com.pradeep.auralis.utils.PreferenceStore
import com.pradeep.auralis.utils.dataStore

/**
 * What "Reset settings" clears. The account, the library, downloads, names, languages, the privacy
 * choices and the sizes in Storage stay, because putting those back would lose or show something.
 */
internal val ResettableSettings: List<Preferences.Key<*>> =
    listOf(
        // Theme
        DynamicThemeKey,
        CustomThemeColorKey,
        RandomThemeOnStartupKey,
        DarkModeKey,
        PureBlackKey,
        UseSystemFontKey,
        SpecialThemesKey,
        LiquidGlassKey,
        DisableBlurKey,
        AuroraMovesKey,
        // Player look and song bar
        SongBarStyleKey,
        SliderStyleKey,
        PlayerDesignStyleKey,
        PlayerButtonsStyleKey,
        PlayerBackgroundStyleKey,
        UseNewMiniPlayerDesignKey,
        HidePlayerThumbnailKey,
        AuralisCanvasKey,
        ThumbnailCornerRadiusKey,
        CropThumbnailToSquareKey,
        SwipeThumbnailKey,
        SwipeSensitivityKey,
        // Home and library
        ShowGreetingKey,
        DefaultOpenTabKey,
        ShowHomeCategoryChipsKey,
        QuickPicksKey,
        SlimNavBarKey,
        ChipSortTypeKey,
        ShowTagsInLibraryKey,
        GridItemsSizeKey,
        SwipeToSongKey,
        UseNewLibraryDesignKey,
        ShowLikedPlaylistKey,
        ShowDownloadedPlaylistKey,
        ShowTopPlaylistKey,
        TopSize,
        ShowCachedPlaylistKey,
        // Lyrics
        LyricsTextSizeKey,
        LyricsLineSpacingKey,
        LyricsTextPositionKey,
        LyricsAnimationStyleKey,
        LyricsClickKey,
        LyricsScrollKey,
        UseLyricsV2Key,
        LyricsRomanizeJapaneseKey,
        LyricsRomanizeKoreanKey,
        PreferredLyricsProviderKey,
        EnableLrcLibKey,
        EnableKugouKey,
        EnableBetterLyricsKey,
        EnableSimpMusicLyricsKey,
        PreloadQueueLyricsEnabledKey,
        QueueLyricsPreloadCountKey,
        // Player and audio
        AudioQualityKey,
        NetworkMeteredKey,
        AudioCrossfadeDurationKey,
        SkipSilenceKey,
        AudioNormalizationKey,
        PersistentQueueKey,
        PermanentShuffleKey,
        AutoDownloadOnLikeKey,
        AutoSkipNextOnErrorKey,
        SeekExtraSeconds,
        HistoryDuration,
        ArtistSeparatorsKey,
        AutoStartOnBluetoothKey,
        PauseOnDeviceMuteKey,
        StopMusicOnTaskClearKey,
        // Equalizer, without the profiles somebody saved
        EqualizerEnabledKey,
        EqualizerBandLevelsMbKey,
        EqualizerOutputGainEnabledKey,
        EqualizerOutputGainMbKey,
        EqualizerBassBoostEnabledKey,
        EqualizerBassBoostStrengthKey,
        EqualizerVirtualizerEnabledKey,
        EqualizerVirtualizerStrengthKey,
        EqualizerSelectedProfileIdKey,
        // Content
        HideExplicitKey,
        HideVideoKey,
        // Advanced
        PlayerStreamClientKey,
        AudioOffload,
        ProxyEnabledKey,
        ProxyTypeKey,
        ProxyUrlKey,
        StreamBypassProxyKey,
        ShowDebugLogsKey,
        ShowNerdStatsKey,
        ShowCodecOnPlayerKey,
    )

@Composable
internal fun ResetSettingsButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var isAsking by rememberSaveable { mutableStateOf(false) }

    if (isAsking) {
        ConfirmDialog(
            title = stringResource(R.string.reset_settings),
            text = stringResource(R.string.reset_settings_confirm),
            confirmText = stringResource(R.string.reset),
            onConfirm = {
                PreferenceStore.launchEdit(context.dataStore) { ResettableSettings.forEach { remove(it) } }
                YouTube.streamBypassProxy = false
                Toast.makeText(context, R.string.settings_were_reset, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { isAsking = false },
        )
    }

    WideGlassButton(
        text = stringResource(R.string.reset_settings),
        icon = R.drawable.restore,
        onClick = { isAsking = true },
        modifier = modifier,
    )
}
