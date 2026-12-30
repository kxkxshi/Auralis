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
import androidx.compose.ui.text.input.TextFieldValue
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.ListenBrainzEnabledKey
import com.pradeep.auralis.constants.ListenBrainzTokenKey
import com.pradeep.auralis.ui.component.InfoLabel
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.ui.component.TextFieldDialog
import com.pradeep.auralis.utils.rememberPreference

@Composable
fun IntegrationScreen(navController: NavController) {
    val (isListenBrainzOn, onIsListenBrainzOnChange) = rememberPreference(ListenBrainzEnabledKey, false)
    val (token, onTokenChange) = rememberPreference(ListenBrainzTokenKey, "")

    var isTokenOpen by rememberSaveable { mutableStateOf(false) }
    if (isTokenOpen) {
        TextFieldDialog(
            initialTextFieldValue = TextFieldValue(token),
            onDone = onTokenChange,
            onDismiss = { isTokenOpen = false },
            extraContent = { InfoLabel(text = stringResource(R.string.listenbrainz_scrobbling_description)) },
        )
    }

    SettingsPage(title = stringResource(R.string.integration), navController = navController) {
        SettingsGroup(stringResource(R.string.scrobbling)) {
            SettingsLink(stringResource(R.string.lastfm_integration), { navController.navigate("settings/lastfm") })
            SwitchRow(
                title = stringResource(R.string.listenbrainz_scrobbling),
                description = stringResource(R.string.listenbrainz_scrobbling_description),
                checked = isListenBrainzOn,
                onCheckedChange = onIsListenBrainzOnChange,
            )
            SettingsLink(
                title = stringResource(if (token.isBlank()) R.string.set_listenbrainz_token else R.string.edit_listenbrainz_token),
                onClick = { isTokenOpen = true },
            )
        }
    }
}
