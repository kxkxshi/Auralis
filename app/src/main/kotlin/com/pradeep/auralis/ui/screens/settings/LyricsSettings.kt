/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.EnableBetterLyricsKey
import com.pradeep.auralis.constants.EnableKugouKey
import com.pradeep.auralis.constants.EnableLrcLibKey
import com.pradeep.auralis.constants.EnableSimpMusicLyricsKey
import com.pradeep.auralis.constants.LyricsAnimationStyle
import com.pradeep.auralis.constants.LyricsAnimationStyleKey
import com.pradeep.auralis.constants.LyricsClickKey
import com.pradeep.auralis.constants.LyricsLineSpacingKey
import com.pradeep.auralis.constants.LyricsRomanizeJapaneseKey
import com.pradeep.auralis.constants.LyricsRomanizeKoreanKey
import com.pradeep.auralis.constants.LyricsScrollKey
import com.pradeep.auralis.constants.LyricsTextPositionKey
import com.pradeep.auralis.constants.LyricsTextSizeKey
import com.pradeep.auralis.constants.PreferredLyricsProvider
import com.pradeep.auralis.constants.PreferredLyricsProviderKey
import com.pradeep.auralis.constants.PreloadQueueLyricsEnabledKey
import com.pradeep.auralis.constants.QueueLyricsPreloadCountKey
import com.pradeep.auralis.constants.UseLyricsV2Key
import com.pradeep.auralis.ui.component.EnumListPreference
import com.pradeep.auralis.ui.component.RowWhen
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SliderRow
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference
import kotlin.math.roundToInt

@Composable
fun LyricsSettings(navController: NavController) {
    val (textSize, onTextSizeChange) = rememberPreference(LyricsTextSizeKey, defaultValue = 26f)
    val (lineSpacing, onLineSpacingChange) = rememberPreference(LyricsLineSpacingKey, defaultValue = 1.3f)
    val (position, onPositionChange) = rememberEnumPreference(LyricsTextPositionKey, LyricsPosition.LEFT)
    val (animation, onAnimationChange) = rememberEnumPreference(LyricsAnimationStyleKey, LyricsAnimationStyle.APPLE)
    val (tapToJump, onTapToJumpChange) = rememberPreference(LyricsClickKey, defaultValue = true)
    val (follow, onFollowChange) = rememberPreference(LyricsScrollKey, defaultValue = true)
    val (newEngine, onNewEngineChange) = rememberPreference(UseLyricsV2Key, defaultValue = false)
    val (japanese, onJapaneseChange) = rememberPreference(LyricsRomanizeJapaneseKey, defaultValue = true)
    val (korean, onKoreanChange) = rememberPreference(LyricsRomanizeKoreanKey, defaultValue = true)
    val (preferred, onPreferredChange) = rememberEnumPreference(PreferredLyricsProviderKey, PreferredLyricsProvider.LRCLIB)
    val (lrcLib, onLrcLibChange) = rememberPreference(EnableLrcLibKey, defaultValue = true)
    val (kugou, onKugouChange) = rememberPreference(EnableKugouKey, defaultValue = true)
    val (betterLyrics, onBetterLyricsChange) = rememberPreference(EnableBetterLyricsKey, defaultValue = true)
    val (simpMusic, onSimpMusicChange) = rememberPreference(EnableSimpMusicLyricsKey, defaultValue = true)
    val (preload, onPreloadChange) = rememberPreference(PreloadQueueLyricsEnabledKey, defaultValue = true)
    val (preloadCount, onPreloadCountChange) = rememberPreference(QueueLyricsPreloadCountKey, defaultValue = 1)

    SettingsPage(title = stringResource(R.string.lyrics), navController = navController) {
        SettingsGroup(stringResource(R.string.lyrics_how_they_look)) {
            SliderRow(
                title = stringResource(R.string.lyrics_text_size),
                value = textSize,
                onValueChange = { onTextSizeChange(it.roundToInt().toFloat()) },
                valueRange = 16f..36f,
                valueText = { it.roundToInt().toString() },
            )
            SliderRow(
                title = stringResource(R.string.lyrics_line_spacing),
                value = lineSpacing,
                onValueChange = { onLineSpacingChange((it * 10).roundToInt() / 10f) },
                valueRange = 1f..2f,
                valueText = { "%.1fx".format(it) },
            )
            EnumListPreference(
                title = stringResource(R.string.lyrics_text_position),
                selectedValue = position,
                onValueSelected = onPositionChange,
                valueText = {
                    when (it) {
                        LyricsPosition.LEFT -> stringResource(R.string.left)
                        LyricsPosition.CENTER -> stringResource(R.string.center)
                        LyricsPosition.RIGHT -> stringResource(R.string.right)
                    }
                },
            )
            EnumListPreference(
                title = stringResource(R.string.lyrics_animation_style),
                selectedValue = animation,
                onValueSelected = onAnimationChange,
                valueText = {
                    when (it) {
                        LyricsAnimationStyle.NONE -> stringResource(R.string.none)
                        LyricsAnimationStyle.FADE -> stringResource(R.string.fade)
                        LyricsAnimationStyle.GLOW -> stringResource(R.string.glow)
                        LyricsAnimationStyle.SLIDE -> stringResource(R.string.slide)
                        LyricsAnimationStyle.KARAOKE -> stringResource(R.string.karaoke)
                        LyricsAnimationStyle.APPLE -> stringResource(R.string.apple_music_style)
                    }
                },
            )
        }

        SettingsGroup(stringResource(R.string.lyrics_how_they_work)) {
            SwitchRow(
                title = stringResource(R.string.lyrics_click_change),
                checked = tapToJump,
                onCheckedChange = onTapToJumpChange,
            )
            SwitchRow(
                title = stringResource(R.string.lyrics_auto_scroll),
                description = stringResource(R.string.lyrics_auto_scroll_desc),
                checked = follow,
                onCheckedChange = onFollowChange,
            )
            SwitchRow(
                title = stringResource(R.string.lyrics_engine),
                description = stringResource(R.string.lyrics_engine_desc),
                checked = newEngine,
                onCheckedChange = onNewEngineChange,
            )
            SwitchRow(
                title = stringResource(R.string.lyrics_romanize_japanese),
                checked = japanese,
                onCheckedChange = onJapaneseChange,
            )
            SwitchRow(
                title = stringResource(R.string.lyrics_romanize_korean),
                checked = korean,
                onCheckedChange = onKoreanChange,
            )
        }

        SettingsGroup(stringResource(R.string.lyrics_where_from)) {
            EnumListPreference(
                title = stringResource(R.string.set_first_lyrics_provider),
                selectedValue = preferred,
                onValueSelected = onPreferredChange,
                valueText = {
                    when (it) {
                        PreferredLyricsProvider.LRCLIB -> "LrcLib"
                        PreferredLyricsProvider.KUGOU -> "KuGou"
                        PreferredLyricsProvider.BETTER_LYRICS -> "BetterLyrics"
                        PreferredLyricsProvider.SIMPMUSIC -> "SimpMusic"
                    }
                },
            )
            SwitchRow(title = stringResource(R.string.enable_lrclib), checked = lrcLib, onCheckedChange = onLrcLibChange)
            SwitchRow(title = stringResource(R.string.enable_kugou), checked = kugou, onCheckedChange = onKugouChange)
            SwitchRow(
                title = stringResource(R.string.enable_betterlyrics),
                checked = betterLyrics,
                onCheckedChange = onBetterLyricsChange,
            )
            SwitchRow(
                title = stringResource(R.string.enable_simpmusic_lyrics),
                checked = simpMusic,
                onCheckedChange = onSimpMusicChange,
            )
            SwitchRow(
                title = stringResource(R.string.preload_queue_lyrics),
                description = stringResource(R.string.preload_queue_lyrics_desc),
                checked = preload,
                onCheckedChange = onPreloadChange,
            )
            RowWhen(preload) {
                SliderRow(
                    title = stringResource(R.string.queue_lyrics_preload_count),
                    value = preloadCount.toFloat(),
                    onValueChange = { onPreloadCountChange(it.roundToInt()) },
                    valueRange = 0f..10f,
                    steps = 9,
                    valueText = {
                        val count = it.roundToInt()
                        if (count == 0) stringResource(R.string.dark_theme_off) else count.toString()
                    },
                )
            }
        }
    }
}
