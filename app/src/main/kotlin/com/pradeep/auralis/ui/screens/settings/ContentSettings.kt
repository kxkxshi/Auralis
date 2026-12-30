/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.AppLanguageKey
import com.pradeep.auralis.constants.ContentCountryKey
import com.pradeep.auralis.constants.ContentLanguageKey
import com.pradeep.auralis.constants.CountryCodeToName
import com.pradeep.auralis.constants.HideExplicitKey
import com.pradeep.auralis.constants.HideVideoKey
import com.pradeep.auralis.constants.LanguageCodeToName
import com.pradeep.auralis.constants.SYSTEM_DEFAULT
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.ui.component.ListPreference
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.utils.rememberPreference
import com.pradeep.auralis.utils.setAppLocale
import java.util.Locale

@Composable
fun ContentSettings(navController: NavController) {
    val context = LocalContext.current
    // Used only before Android 13
    val (appLanguage, onAppLanguageChange) = rememberPreference(AppLanguageKey, defaultValue = SYSTEM_DEFAULT)
    val (contentLanguage, onContentLanguageChange) = rememberPreference(ContentLanguageKey, defaultValue = "system")
    val (contentCountry, onContentCountryChange) = rememberPreference(ContentCountryKey, defaultValue = "system")
    val (hideExplicit, onHideExplicitChange) = rememberPreference(HideExplicitKey, defaultValue = false)
    val (hideVideo, onHideVideoChange) = rememberPreference(HideVideoKey, defaultValue = false)

    val languages = listOf(SYSTEM_DEFAULT) + LanguageCodeToName.keys
    val languageName: @Composable (String) -> String = {
        LanguageCodeToName.getOrElse(it) { stringResource(R.string.system_default) }
    }

    SettingsPage(title = stringResource(R.string.content), navController = navController) {
        SettingsGroup(stringResource(R.string.language_group)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SettingsLink(
                    title = stringResource(R.string.app_language),
                    value = Locale.getDefault().let { it.getDisplayName(it).replaceFirstChar(Char::uppercase) },
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, "package:${context.packageName}".toUri()),
                        )
                    },
                )
            } else {
                ListPreference(
                    title = stringResource(R.string.app_language),
                    selectedValue = appLanguage,
                    values = languages,
                    valueText = languageName,
                    onValueSelected = { tag ->
                        onAppLanguageChange(tag)
                        setAppLocale(
                            context,
                            if (tag == SYSTEM_DEFAULT) Locale.getDefault() else Locale.forLanguageTag(tag),
                        )
                    },
                )
            }
            ListPreference(
                title = stringResource(R.string.content_language),
                selectedValue = contentLanguage,
                values = languages,
                valueText = languageName,
                onValueSelected = { newValue ->
                    val locale = Locale.getDefault()
                    val languageTag = locale.toLanguageTag().replace("-Hant", "")
                    YouTube.locale =
                        YouTube.locale.copy(
                            hl = newValue.takeIf { it != SYSTEM_DEFAULT }
                                ?: locale.language.takeIf { it in LanguageCodeToName }
                                ?: languageTag.takeIf { it in LanguageCodeToName }
                                ?: "en",
                        )
                    onContentLanguageChange(newValue)
                },
            )
            ListPreference(
                title = stringResource(R.string.content_country),
                selectedValue = contentCountry,
                values = listOf(SYSTEM_DEFAULT) + CountryCodeToName.keys,
                valueText = { CountryCodeToName.getOrElse(it) { stringResource(R.string.system_default) } },
                onValueSelected = { newValue ->
                    YouTube.locale =
                        YouTube.locale.copy(
                            gl = newValue.takeIf { it != SYSTEM_DEFAULT }
                                ?: Locale.getDefault().country.takeIf { it in CountryCodeToName }
                                ?: "US",
                        )
                    onContentCountryChange(newValue)
                },
            )
        }

        SettingsGroup(stringResource(R.string.hide_group)) {
            SwitchRow(stringResource(R.string.hide_explicit), hideExplicit, onHideExplicitChange)
            SwitchRow(stringResource(R.string.hide_video), hideVideo, onHideVideoChange)
        }
    }
}
