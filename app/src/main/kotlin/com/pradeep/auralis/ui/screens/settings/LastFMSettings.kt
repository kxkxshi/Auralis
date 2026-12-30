/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.EnableLastFMScrobblingKey
import com.pradeep.auralis.constants.LastFMSessionKey
import com.pradeep.auralis.constants.LastFMUseNowPlaying
import com.pradeep.auralis.constants.LastFMUsernameKey
import com.pradeep.auralis.constants.ScrobbleDelayPercentKey
import com.pradeep.auralis.constants.ScrobbleDelaySecondsKey
import com.pradeep.auralis.constants.ScrobbleMinSongDurationKey
import com.pradeep.auralis.lastfm.LastFM
import com.pradeep.auralis.ui.component.AuralisLoader
import com.pradeep.auralis.ui.component.PreferenceEntry
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SliderRow
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.utils.rememberPreference
import com.pradeep.auralis.utils.reportException
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LastFMSettings(
    navController: NavController,
) {
    val coroutineScope = rememberCoroutineScope()

    var lastfmUsername by rememberPreference(LastFMUsernameKey, "")
    var lastfmSession by rememberPreference(LastFMSessionKey, "")

    val isLoggedIn = remember(lastfmSession) {
        lastfmSession.isNotEmpty()
    }

    val (useNowPlaying, onUseNowPlayingChange) = rememberPreference(
        key = LastFMUseNowPlaying,
        defaultValue = false
    )

    val (lastfmScrobbling, onlastfmScrobblingChange) = rememberPreference(
        key = EnableLastFMScrobblingKey,
        defaultValue = false
    )

    val (scrobbleDelayPercent, onScrobbleDelayPercentChange) = rememberPreference(
        ScrobbleDelayPercentKey,
        defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_PERCENT
    )

    val (minTrackDuration, onMinTrackDurationChange) = rememberPreference(
        ScrobbleMinSongDurationKey,
        defaultValue = LastFM.DEFAULT_SCROBBLE_MIN_SONG_DURATION
    )

    val (scrobbleDelaySeconds, onScrobbleDelaySecondsChange) = rememberPreference(
        ScrobbleDelaySecondsKey,
        defaultValue = LastFM.DEFAULT_SCROBBLE_DELAY_SECONDS
    )

    var showLoginDialog by rememberSaveable { mutableStateOf(false) }
    var isLoggingIn by rememberSaveable { mutableStateOf(false) }
    var loginError by rememberSaveable { mutableStateOf<String?>(null) }

    if (showLoginDialog) {
        var tempUsername by rememberSaveable { mutableStateOf("") }
        var tempPassword by rememberSaveable { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { 
                if (!isLoggingIn) {
                    showLoginDialog = false
                    loginError = null
                }
            },
            title = { Text(stringResource(R.string.login)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = tempUsername,
                        onValueChange = { 
                            tempUsername = it
                            loginError = null
                        },
                        label = { Text(stringResource(R.string.username)) },
                        singleLine = true,
                        enabled = !isLoggingIn,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tempPassword,
                        onValueChange = { 
                            tempPassword = it
                            loginError = null
                        },
                        label = { Text(stringResource(R.string.password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        enabled = !isLoggingIn,
                        modifier = Modifier.fillMaxWidth()
                    )

                    loginError?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (isLoggingIn) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AuralisLoader(size = 24.dp)
                            Text(
                                text = stringResource(R.string.logging_in),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (tempUsername.isBlank() || tempPassword.isBlank()) {
                            loginError = "Please enter username and password"
                            return@TextButton
                        }
                        
                        if (!LastFM.isInitialized()) {
                            loginError = "Last.fm API key not configured"
                            Timber.e("Last.fm API key not configured")
                            return@TextButton
                        }
                        
                        isLoggingIn = true
                        loginError = null
                        
                        coroutineScope.launch(Dispatchers.IO) {
                            LastFM.getMobileSession(tempUsername, tempPassword)
                                .onSuccess { auth ->
                                    withContext(Dispatchers.Main) {
                                        lastfmUsername = auth.session.name
                                        lastfmSession = auth.session.key
                                        LastFM.sessionKey = auth.session.key
                                        isLoggingIn = false
                                        showLoginDialog = false
                                        loginError = null
                                        Timber.d("Last.fm login successful for user: ${auth.session.name}")
                                    }
                                }
                                .onFailure { exception ->
                                    withContext(Dispatchers.Main) {
                                        isLoggingIn = false
                                        val errorMessage = when (exception) {
                                            is LastFM.LastFmException -> {
                                                // Last.fm API error codes:
                                                // 4 = Invalid authentication token
                                                // 10 = Invalid API key
                                                // 13 = Invalid method signature
                                                // 26 = API key suspended
                                                when (exception.code) {
                                                    4 -> "Invalid username or password"
                                                    10 -> "Invalid API key. Please contact the developer."
                                                    13 -> "Authentication error. Please try again."
                                                    26 -> "API key suspended. Please contact the developer."
                                                    else -> exception.message
                                                }
                                            }
                                            else -> when {
                                                exception.message?.contains("network", ignoreCase = true) == true ||
                                                exception.message?.contains("connect", ignoreCase = true) == true ->
                                                    "Network error. Check your connection."
                                                else -> exception.message ?: "Login failed. Please try again."
                                            }
                                        }
                                        loginError = errorMessage
                                        Timber.e(exception, "Last.fm login failed")
                                        reportException(exception)
                                    }
                                }
                        }
                    },
                    enabled = !isLoggingIn && tempUsername.isNotBlank() && tempPassword.isNotBlank()
                ) {
                    Text(stringResource(R.string.login))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showLoginDialog = false
                        loginError = null
                    },
                    enabled = !isLoggingIn
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    SettingsPage(title = stringResource(R.string.lastfm_integration), navController = navController) {
        SettingsGroup(stringResource(R.string.account)) {
            PreferenceEntry(
                title = { Text(if (isLoggedIn) lastfmUsername else stringResource(R.string.not_logged_in)) },
                trailingContent = {
                    OutlinedButton(
                        onClick = {
                            if (isLoggedIn) {
                                lastfmSession = ""
                                lastfmUsername = ""
                                LastFM.sessionKey = null
                                Timber.d("Last.fm session cleared")
                            } else {
                                showLoginDialog = true
                            }
                        },
                    ) {
                        Text(stringResource(if (isLoggedIn) R.string.action_logout else R.string.action_login))
                    }
                },
            )
        }

        SettingsGroup(stringResource(R.string.options)) {
            SwitchRow(
                title = stringResource(R.string.enable_scrobbling),
                checked = lastfmScrobbling,
                onCheckedChange = onlastfmScrobblingChange,
                enabled = isLoggedIn,
            )
            SwitchRow(
                title = stringResource(R.string.lastfm_now_playing),
                checked = useNowPlaying,
                onCheckedChange = onUseNowPlayingChange,
                enabled = isLoggedIn && lastfmScrobbling,
            )
        }

        SettingsGroup(stringResource(R.string.scrobbling_configuration)) {
            SliderRow(
                title = stringResource(R.string.scrobble_min_track_duration),
                value = minTrackDuration.toFloat(),
                onValueChange = { onMinTrackDurationChange(it.roundToInt()) },
                valueRange = 10f..60f,
                valueText = { stringResource(R.string.seconds_short, it.roundToInt()) },
            )
            SliderRow(
                title = stringResource(R.string.scrobble_delay_percent),
                value = scrobbleDelayPercent,
                onValueChange = { onScrobbleDelayPercentChange((it * 100).roundToInt() / 100f) },
                valueRange = 0.3f..0.95f,
                valueText = { "${(it * 100).roundToInt()}%" },
            )
            SliderRow(
                title = stringResource(R.string.scrobble_delay_minutes),
                value = scrobbleDelaySeconds.toFloat(),
                onValueChange = { onScrobbleDelaySecondsChange(it.roundToInt()) },
                valueRange = 30f..360f,
                valueText = { stringResource(R.string.seconds_short, it.roundToInt()) },
            )
        }
    }
}
