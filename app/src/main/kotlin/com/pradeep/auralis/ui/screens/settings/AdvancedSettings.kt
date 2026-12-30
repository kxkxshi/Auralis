/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.AudioOffload
import com.pradeep.auralis.constants.PlayerStreamClient
import com.pradeep.auralis.constants.PlayerStreamClientKey
import com.pradeep.auralis.constants.ProxyEnabledKey
import com.pradeep.auralis.constants.ProxyTypeKey
import com.pradeep.auralis.constants.ProxyUrlKey
import com.pradeep.auralis.constants.ShowCodecOnPlayerKey
import com.pradeep.auralis.constants.ShowDebugLogsKey
import com.pradeep.auralis.constants.ShowNerdStatsKey
import com.pradeep.auralis.constants.SkipSilenceKey
import com.pradeep.auralis.constants.StreamBypassProxyKey
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.ui.component.Choice
import com.pradeep.auralis.ui.component.EditTextPreference
import com.pradeep.auralis.ui.component.ListPreference
import com.pradeep.auralis.ui.component.LocalMenuState
import com.pradeep.auralis.ui.component.NoteRow
import com.pradeep.auralis.ui.component.RowWhen
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.ui.component.showChoices
import com.pradeep.auralis.utils.GlobalLog
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference
import java.net.Proxy

@Composable
fun AdvancedSettings(navController: NavController) {
    val (client, onClientChange) = rememberEnumPreference(PlayerStreamClientKey, PlayerStreamClient.MOBILE)
    val (offload, onOffloadChange) = rememberPreference(AudioOffload, defaultValue = false)
    val (_, onSkipSilenceChange) = rememberPreference(SkipSilenceKey, defaultValue = false)
    val (proxy, onProxyChange) = rememberPreference(ProxyEnabledKey, defaultValue = false)
    val (proxyType, onProxyTypeChange) = rememberEnumPreference(ProxyTypeKey, Proxy.Type.HTTP)
    val (proxyUrl, onProxyUrlChange) = rememberPreference(ProxyUrlKey, defaultValue = "host:port")
    val (bypassProxy, onBypassProxyChange) = rememberPreference(StreamBypassProxyKey, defaultValue = false)
    val (debugLogs, onDebugLogsChange) = rememberPreference(ShowDebugLogsKey, defaultValue = false)
    val (nerdStats, onNerdStatsChange) = rememberPreference(ShowNerdStatsKey, defaultValue = false)
    val (codec, onCodecChange) = rememberPreference(ShowCodecOnPlayerKey, defaultValue = false)

    val context = LocalContext.current
    val menuState = LocalMenuState.current
    val playerConnection = LocalPlayerConnection.current

    val clients = streamClients()
    val clientTitle = stringResource(R.string.player_stream_client)

    SettingsPage(title = stringResource(R.string.advanced), navController = navController) {
        SettingsGroup {
            NoteRow(
                title = stringResource(R.string.advanced_note_title),
                description = stringResource(R.string.advanced_note_desc),
            )
        }

        SettingsGroup(stringResource(R.string.playback)) {
            SettingsLink(
                title = clientTitle,
                value = clients.first { it.value == client }.title,
                onClick = { menuState.showChoices(clientTitle, clients, client, onClientChange) },
            )
            SwitchRow(
                title = stringResource(R.string.audio_offload),
                description = stringResource(R.string.audio_offload_desc),
                checked = offload,
                onCheckedChange = {
                    onOffloadChange(it)
                    if (it) onSkipSilenceChange(false)
                },
            )
        }

        SettingsGroup(stringResource(R.string.connection)) {
            SwitchRow(title = stringResource(R.string.enable_proxy), checked = proxy, onCheckedChange = onProxyChange)
            RowWhen(proxy) {
                ListPreference(
                    title = stringResource(R.string.proxy_type),
                    selectedValue = proxyType,
                    values = listOf(Proxy.Type.HTTP, Proxy.Type.SOCKS),
                    valueText = { it.name },
                    onValueSelected = onProxyTypeChange,
                )
                EditTextPreference(
                    title = stringResource(R.string.proxy_url),
                    value = proxyUrl,
                    onValueChange = onProxyUrlChange,
                )
                SwitchRow(
                    title = stringResource(R.string.stream_bypass_proxy),
                    description = stringResource(R.string.stream_bypass_proxy_desc),
                    checked = bypassProxy,
                    onCheckedChange = {
                        onBypassProxyChange(it)
                        YouTube.streamBypassProxy = it
                    },
                )
            }
            SettingsLink(
                title = stringResource(R.string.po_token_generation),
                description = stringResource(R.string.po_token_generation_subtitle),
                onClick = { navController.navigate("settings/po_token") },
            )
        }

        SettingsGroup(stringResource(R.string.problems)) {
            SwitchRow(
                title = stringResource(R.string.debug_logs),
                description = stringResource(R.string.debug_logs_desc),
                checked = debugLogs,
                onCheckedChange = onDebugLogsChange,
            )
            RowWhen(debugLogs) {
                SettingsLink(
                    title = stringResource(R.string.share_logs),
                    onClick = {
                        val logs = GlobalLog.logs.value
                        if (logs.isEmpty()) {
                            Toast.makeText(context, R.string.no_logs, Toast.LENGTH_SHORT).show()
                        } else {
                            val send =
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, logs.joinToString("\n") { GlobalLog.format(it) })
                                }
                            context.startActivity(Intent.createChooser(send, context.getString(R.string.share_logs)))
                        }
                    },
                )
            }
            SwitchRow(
                title = stringResource(R.string.show_nerd_stats),
                description = stringResource(R.string.description_show_nerd_stats),
                checked = nerdStats,
                onCheckedChange = onNerdStatsChange,
            )
            SwitchRow(
                title = stringResource(R.string.display_codec_on_player),
                description = stringResource(R.string.description_display_codec_on_player),
                checked = codec,
                onCheckedChange = onCodecChange,
            )
        }

        RowWhen(debugLogs) {
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp)) { LogViewerPanel() }
        }
        RowWhen(nerdStats && playerConnection != null) {
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp)) { NerdStatsSection(playerConnection) }
        }
    }
}

@Composable
private fun streamClients(): List<Choice<PlayerStreamClient>> =
    PlayerStreamClient.entries.map {
        when (it) {
            PlayerStreamClient.ANDROID_VR ->
                Choice(
                    it,
                    stringResource(R.string.player_stream_client_android_vr),
                    stringResource(R.string.player_stream_client_android_vr_desc),
                )
            PlayerStreamClient.IOS -> Choice(it, "iOS", stringResource(R.string.stream_client_ios_desc))
            PlayerStreamClient.MOBILE -> Choice(it, "Android", stringResource(R.string.stream_client_android_desc))
            PlayerStreamClient.TVHTML5 -> Choice(it, "TV (HTML5)", stringResource(R.string.stream_client_tv_desc))
            PlayerStreamClient.ANDROID_MUSIC -> Choice(it, "Android Music")
            else ->
                Choice(
                    it,
                    stringResource(R.string.player_stream_client_web_remix),
                    stringResource(R.string.player_stream_client_web_remix_desc),
                )
        }
    }
