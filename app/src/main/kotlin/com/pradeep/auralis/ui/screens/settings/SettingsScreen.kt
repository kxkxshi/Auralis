/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.PreferenceEntry
import com.pradeep.auralis.ui.component.SettingsArrow
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsIcon
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.bouncyClickable
import com.pradeep.auralis.ui.component.glassPanel
import com.pradeep.auralis.ui.screens.Screens
import com.pradeep.auralis.ui.screens.navigateToTab
import com.pradeep.auralis.viewmodels.HomeViewModel

@Composable
fun SettingsScreen(navController: NavController) {
    val viewModel: HomeViewModel = hiltViewModel(LocalContext.current as ComponentActivity)
    val accountName by viewModel.accountName.collectAsState()
    val accountImageUrl by viewModel.accountImageUrl.collectAsState()
    SettingsHome(
        navController = navController,
        accountName = accountName?.takeIf { it.isNotEmpty() && it != "Guest" },
        accountImageUrl = accountImageUrl,
    )
}

@Composable
internal fun SettingsHome(
    navController: NavController,
    accountName: String?,
    accountImageUrl: String?,
) {
    var isEqualizerOpen by rememberSaveable { mutableStateOf(false) }
    if (isEqualizerOpen) SettingsEqualizer(onDismiss = { isEqualizerOpen = false })

    val open: (String) -> Unit = { navController.navigate("settings/$it") }

    SettingsPage(title = stringResource(R.string.settings), navController = navController) {
        AppTile(Modifier.padding(horizontal = 16.dp).padding(top = 8.dp))

        SettingsGroup(stringResource(R.string.settings_look)) {
            SettingsLink(stringResource(R.string.theme), { open("appearance") }, icon = R.drawable.palette, value = themeName())
            SettingsLink(
                title = stringResource(R.string.player_look),
                onClick = { open("player_look") },
                icon = R.drawable.image,
                description = stringResource(R.string.player_look_desc),
            )
            SettingsLink(stringResource(R.string.song_bar), { open("song_bar") }, icon = R.drawable.sliders, value = songBarName())
            SettingsLink(
                title = stringResource(R.string.home_and_library),
                onClick = { open("home_library") },
                icon = R.drawable.home_outlined,
                description = stringResource(R.string.home_and_library_desc),
            )
        }

        SettingsGroup(stringResource(R.string.settings_music)) {
            SettingsLink(
                title = stringResource(R.string.player_and_audio),
                onClick = { open("player") },
                icon = R.drawable.play,
                description = stringResource(R.string.player_and_audio_desc),
            )
            if (LocalPlayerConnection.current != null) {
                SettingsLink(stringResource(R.string.equalizer), { isEqualizerOpen = true }, icon = R.drawable.equalizer)
            }
            SettingsLink(
                title = stringResource(R.string.lyrics),
                onClick = { open("lyrics") },
                icon = R.drawable.lyrics,
                description = stringResource(R.string.lyrics_desc),
            )
            SettingsLink(
                title = stringResource(R.string.content),
                onClick = { open("content") },
                icon = R.drawable.language,
                description = stringResource(R.string.content_desc),
            )
            SettingsLink(
                title = stringResource(R.string.listen_together),
                onClick = { navController.navigateToTab(Screens.Together) },
                icon = R.drawable.multi_user,
                description = stringResource(R.string.listen_together_desc),
            )
        }

        SettingsGroup(stringResource(R.string.account)) {
            PreferenceEntry(
                title = { Text(stringResource(R.string.account)) },
                value = accountName,
                description = if (accountName == null) stringResource(R.string.not_logged_in) else null,
                icon = {
                    if (accountName != null && accountImageUrl != null) {
                        AsyncImage(
                            model = accountImageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(CircleShape),
                        )
                    } else {
                        SettingsIcon(R.drawable.account)
                    }
                },
                trailingContent = { SettingsArrow() },
                onClick = { open("account") },
            )
            SettingsLink(
                title = stringResource(R.string.integration),
                onClick = { open("integration") },
                icon = R.drawable.integration,
                description = stringResource(R.string.integration_desc),
            )
        }

        SettingsGroup(stringResource(R.string.settings_your_data)) {
            SettingsLink(
                title = stringResource(R.string.privacy),
                onClick = { open("privacy") },
                icon = R.drawable.security,
                description = stringResource(R.string.privacy_desc),
            )
            SettingsLink(
                title = stringResource(R.string.storage),
                onClick = { open("storage") },
                icon = R.drawable.storage,
                description = stringResource(R.string.storage_desc),
            )
            SettingsLink(
                title = stringResource(R.string.backup_restore),
                onClick = { open("backup_restore") },
                icon = R.drawable.backup,
                description = stringResource(R.string.backup_desc),
            )
        }

        SettingsGroup(stringResource(R.string.settings_help)) {
            SettingsLink(
                title = stringResource(R.string.feedback),
                onClick = { open("feedback") },
                icon = R.drawable.chat,
                description = stringResource(R.string.feedback_desc),
            )
            SettingsLink(
                title = stringResource(R.string.about),
                onClick = { open("about") },
                icon = R.drawable.info,
                description = stringResource(R.string.about_desc),
            )
            SettingsLink(
                title = stringResource(R.string.advanced),
                onClick = { open("advanced") },
                icon = R.drawable.tune,
                description = stringResource(R.string.advanced_desc),
            )
        }

        ResetSettingsButton(Modifier.padding(horizontal = 16.dp).padding(top = 22.dp))
    }
}

@Composable
private fun AppTile(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.size(62.dp).glassPanel(RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.auralis_favicon), null, Modifier.fillMaxSize().padding(11.dp))
        }
        Column {
            Text(stringResource(R.string.app_name), fontSize = 19.sp, fontWeight = FontWeight.Medium)
            Text("v${BuildConfig.VERSION_NAME}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** A wide glass button at the end of a page. */
@Composable
internal fun WideGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .bouncyClickable(pressedScale = 0.97f, role = Role.Button, onClick = onClick)
            .glassPanel(RoundedCornerShape(27.dp))
            .padding(horizontal = 14.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Text(text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}
