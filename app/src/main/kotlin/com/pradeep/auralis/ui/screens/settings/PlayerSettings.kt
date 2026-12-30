/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.ArtistSeparatorsKey
import com.pradeep.auralis.constants.AudioCrossfadeDurationKey
import com.pradeep.auralis.constants.AudioNormalizationKey
import com.pradeep.auralis.constants.AudioOffload
import com.pradeep.auralis.constants.AudioQuality
import com.pradeep.auralis.constants.AudioQualityKey
import com.pradeep.auralis.constants.AutoDownloadOnLikeKey
import com.pradeep.auralis.constants.AutoSkipNextOnErrorKey
import com.pradeep.auralis.constants.AutoStartOnBluetoothKey
import com.pradeep.auralis.constants.HistoryDuration
import com.pradeep.auralis.constants.NetworkMeteredKey
import com.pradeep.auralis.constants.PauseOnDeviceMuteKey
import com.pradeep.auralis.constants.PermanentShuffleKey
import com.pradeep.auralis.constants.PersistentQueueKey
import com.pradeep.auralis.constants.SeekExtraSeconds
import com.pradeep.auralis.constants.SkipSilenceKey
import com.pradeep.auralis.constants.StopMusicOnTaskClearKey
import com.pradeep.auralis.ui.component.ArtistSeparatorsDialog
import com.pradeep.auralis.ui.component.EnumListPreference
import com.pradeep.auralis.ui.component.NoteRow
import com.pradeep.auralis.ui.component.RowWhen
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SliderRow
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference
import kotlin.math.roundToInt

@Composable
fun PlayerSettings(navController: NavController) {
    val (audioQuality, onAudioQualityChange) = rememberEnumPreference(AudioQualityKey, defaultValue = AudioQuality.AUTO)
    val (crossfade, onCrossfadeChange) = rememberPreference(AudioCrossfadeDurationKey, defaultValue = 0)
    val (skipSilence, onSkipSilenceChange) = rememberPreference(SkipSilenceKey, defaultValue = false)
    val (offload, _) = rememberPreference(AudioOffload, defaultValue = false)
    val (sameVolume, onSameVolumeChange) = rememberPreference(AudioNormalizationKey, defaultValue = true)
    val (saveData, onSaveDataChange) = rememberPreference(NetworkMeteredKey, defaultValue = true)
    val (keepQueue, onKeepQueueChange) = rememberPreference(PersistentQueueKey, defaultValue = true)
    val (alwaysShuffle, onAlwaysShuffleChange) = rememberPreference(PermanentShuffleKey, defaultValue = false)
    val (downloadLiked, onDownloadLikedChange) = rememberPreference(AutoDownloadOnLikeKey, defaultValue = false)
    val (skipErrors, onSkipErrorsChange) = rememberPreference(AutoSkipNextOnErrorKey, defaultValue = false)
    val (seekFurther, onSeekFurtherChange) = rememberPreference(SeekExtraSeconds, defaultValue = false)
    val (historyAfter, onHistoryAfterChange) = rememberPreference(HistoryDuration, defaultValue = 30f)
    val (separators, onSeparatorsChange) = rememberPreference(ArtistSeparatorsKey, defaultValue = ",;/&")
    val (bluetooth, onBluetoothChange) = rememberPreference(AutoStartOnBluetoothKey, defaultValue = false)
    val (pauseOnMute, onPauseOnMuteChange) = rememberPreference(PauseOnDeviceMuteKey, defaultValue = false)
    val (stopOnClose, onStopOnCloseChange) = rememberPreference(StopMusicOnTaskClearKey, defaultValue = false)

    var isEqualizerOpen by rememberSaveable { mutableStateOf(false) }
    if (isEqualizerOpen) SettingsEqualizer(onDismiss = { isEqualizerOpen = false })

    var isSeparatorsOpen by rememberSaveable { mutableStateOf(false) }
    if (isSeparatorsOpen) {
        ArtistSeparatorsDialog(
            currentSeparators = separators,
            onDismiss = { isSeparatorsOpen = false },
            onSave = {
                onSeparatorsChange(it)
                isSeparatorsOpen = false
            },
        )
    }

    SettingsPage(title = stringResource(R.string.player_and_audio), navController = navController) {
        SettingsGroup(stringResource(R.string.sound)) {
            EnumListPreference(
                title = stringResource(R.string.audio_quality),
                selectedValue = audioQuality,
                onValueSelected = onAudioQualityChange,
                valueText = {
                    when (it) {
                        AudioQuality.HIGHEST -> stringResource(R.string.audio_quality_max)
                        AudioQuality.HIGH -> stringResource(R.string.audio_quality_high)
                        AudioQuality.AUTO -> stringResource(R.string.audio_quality_auto)
                        AudioQuality.LOW -> stringResource(R.string.audio_quality_low)
                    }
                },
            )
            if (LocalPlayerConnection.current != null) {
                SettingsLink(title = stringResource(R.string.equalizer), onClick = { isEqualizerOpen = true })
            }
            RowWhen(!offload) {
                SliderRow(
                    title = stringResource(R.string.audio_crossfade_title),
                    description = stringResource(R.string.audio_crossfade_description),
                    value = crossfade.toFloat(),
                    onValueChange = { onCrossfadeChange(it.roundToInt()) },
                    valueRange = 0f..10f,
                    valueText = {
                        val seconds = it.roundToInt()
                        if (seconds == 0) stringResource(R.string.dark_theme_off) else stringResource(R.string.seconds_short, seconds)
                    },
                )
                SwitchRow(
                    title = stringResource(R.string.skip_silence),
                    checked = skipSilence,
                    onCheckedChange = onSkipSilenceChange,
                )
            }
            RowWhen(offload) {
                NoteRow(
                    title = stringResource(R.string.offload_blocks_title),
                    description = stringResource(R.string.offload_blocks_desc),
                )
            }
            SwitchRow(
                title = stringResource(R.string.audio_normalization),
                checked = sameVolume,
                onCheckedChange = onSameVolumeChange,
            )
            SwitchRow(
                title = stringResource(R.string.network_metered_title),
                description = stringResource(R.string.network_metered_description),
                checked = saveData,
                onCheckedChange = onSaveDataChange,
            )
        }

        SettingsGroup(stringResource(R.string.playing)) {
            SwitchRow(
                title = stringResource(R.string.persistent_queue),
                description = stringResource(R.string.persistent_queue_desc),
                checked = keepQueue,
                onCheckedChange = onKeepQueueChange,
            )
            SwitchRow(
                title = stringResource(R.string.permanent_shuffle),
                description = stringResource(R.string.permanent_shuffle_desc),
                checked = alwaysShuffle,
                onCheckedChange = onAlwaysShuffleChange,
            )
            SwitchRow(
                title = stringResource(R.string.auto_download_on_like),
                checked = downloadLiked,
                onCheckedChange = onDownloadLikedChange,
            )
            SwitchRow(
                title = stringResource(R.string.auto_skip_next_on_error),
                description = stringResource(R.string.auto_skip_next_on_error_desc),
                checked = skipErrors,
                onCheckedChange = onSkipErrorsChange,
            )
            SwitchRow(
                title = stringResource(R.string.seek_seconds_addup),
                description = stringResource(R.string.seek_seconds_addup_description),
                checked = seekFurther,
                onCheckedChange = onSeekFurtherChange,
            )
            SliderRow(
                title = stringResource(R.string.history_duration),
                value = historyAfter,
                onValueChange = { onHistoryAfterChange(it.roundToInt().toFloat()) },
                valueRange = 15f..60f,
                valueText = { stringResource(R.string.seconds_short, it.roundToInt()) },
            )
            SettingsLink(
                title = stringResource(R.string.artist_separators),
                value = separators.toList().joinToString("  "),
                onClick = { isSeparatorsOpen = true },
            )
        }

        SettingsGroup(stringResource(R.string.start_and_stop)) {
            SwitchRow(
                title = stringResource(R.string.auto_start_on_bluetooth),
                checked = bluetooth,
                onCheckedChange = onBluetoothChange,
            )
            SwitchRow(
                title = stringResource(R.string.pause_on_device_mute),
                description = stringResource(R.string.pause_on_device_mute_desc),
                checked = pauseOnMute,
                onCheckedChange = onPauseOnMuteChange,
            )
            SwitchRow(
                title = stringResource(R.string.stop_music_on_task_clear),
                checked = stopOnClose,
                onCheckedChange = onStopOnCloseChange,
            )
        }
    }
}
