/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.PreferenceEntry
import com.pradeep.auralis.ui.component.SettingsArrow
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.glassPanel
import java.text.DateFormat
import java.util.Date

@Composable
fun AboutScreen(navController: NavController) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val installedOn =
        remember {
            runCatching {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(info.firstInstallTime))
            }.getOrDefault("")
        }

    SettingsPage(title = stringResource(R.string.about), navController = navController, hasSearch = false) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp)
                .fillMaxWidth()
                .glassPanel(RoundedCornerShape(30.dp))
                .padding(vertical = 28.dp),
        ) {
            Image(painterResource(R.drawable.auralis_favicon), null, Modifier.size(72.dp))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.app_name), fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = stringResource(R.string.app_tagline),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "v${BuildConfig.VERSION_NAME}" + if (BuildConfig.DEBUG) " (debug)" else "",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        SettingsGroup(stringResource(R.string.developer)) {
            PreferenceEntry(
                title = { Text("Pradeep A V A") },
                icon = {
                    AsyncImage(
                        model = "https://github.com/kxkxshi.png",
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(CircleShape),
                    )
                },
                trailingContent = { SettingsArrow() },
                onClick = { uriHandler.openUri("https://github.com/kxkxshi") },
            )
        }

        SettingsGroup(stringResource(R.string.app_info)) {
            PreferenceEntry(title = { Text(stringResource(R.string.installed_on)) }, value = installedOn)
            PreferenceEntry(title = { Text(stringResource(R.string.version_code)) }, value = "${BuildConfig.VERSION_CODE}")
            SettingsLink(
                title = stringResource(R.string.license_name),
                description = stringResource(R.string.license_desc),
                onClick = { uriHandler.openUri("https://www.gnu.org/licenses/gpl-3.0.html") },
            )
        }
    }
}
