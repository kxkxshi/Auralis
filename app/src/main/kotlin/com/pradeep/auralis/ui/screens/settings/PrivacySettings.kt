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
import com.pradeep.auralis.LocalDatabase
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.DisableScreenshotKey
import com.pradeep.auralis.constants.PauseListenHistoryKey
import com.pradeep.auralis.constants.PauseSearchHistoryKey
import com.pradeep.auralis.ui.component.ConfirmDialog
import com.pradeep.auralis.ui.component.NoteRow
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.utils.rememberPreference

@Composable
fun PrivacySettings(navController: NavController) {
    val database = LocalDatabase.current
    val (pauseListenHistory, onPauseListenHistoryChange) = rememberPreference(PauseListenHistoryKey, defaultValue = false)
    val (pauseSearchHistory, onPauseSearchHistoryChange) = rememberPreference(PauseSearchHistoryKey, defaultValue = false)
    val (blockScreenshots, onBlockScreenshotsChange) = rememberPreference(DisableScreenshotKey, defaultValue = false)

    var isClearingListens by rememberSaveable { mutableStateOf(false) }
    if (isClearingListens) {
        ConfirmDialog(
            title = stringResource(R.string.clear_listen_history),
            text = stringResource(R.string.clear_listen_history_confirm),
            confirmText = stringResource(android.R.string.ok),
            onConfirm = { database.query { clearListenHistory() } },
            onDismiss = { isClearingListens = false },
        )
    }
    var isClearingSearches by rememberSaveable { mutableStateOf(false) }
    if (isClearingSearches) {
        ConfirmDialog(
            title = stringResource(R.string.clear_search_history),
            text = stringResource(R.string.clear_search_history_confirm),
            confirmText = stringResource(android.R.string.ok),
            onConfirm = { database.query { clearSearchHistory() } },
            onDismiss = { isClearingSearches = false },
        )
    }

    SettingsPage(title = stringResource(R.string.privacy), navController = navController) {
        SettingsGroup(stringResource(R.string.listen_history)) {
            SwitchRow(stringResource(R.string.pause_listen_history), pauseListenHistory, onPauseListenHistoryChange)
            SettingsLink(stringResource(R.string.clear_listen_history), { isClearingListens = true })
        }
        SettingsGroup(stringResource(R.string.search_history)) {
            SwitchRow(stringResource(R.string.pause_search_history), pauseSearchHistory, onPauseSearchHistoryChange)
            SettingsLink(stringResource(R.string.clear_search_history), { isClearingSearches = true })
        }
        SettingsGroup(stringResource(R.string.misc)) {
            SwitchRow(
                title = stringResource(R.string.disable_screenshot),
                description = stringResource(R.string.disable_screenshot_desc),
                checked = blockScreenshots,
                onCheckedChange = onBlockScreenshotsChange,
            )
            NoteRow(stringResource(R.string.anonymous_usage_stats), stringResource(R.string.anonymous_usage_stats_desc))
            NoteRow(stringResource(R.string.crash_reports), stringResource(R.string.crash_reports_desc))
        }
    }
}
