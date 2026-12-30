/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.pradeep.auralis.R
import com.pradeep.auralis.db.entities.Song
import com.pradeep.auralis.ui.component.ConfirmDialog
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.menu.AddToPlaylistDialogOnline
import com.pradeep.auralis.ui.menu.LoadingScreen
import com.pradeep.auralis.viewmodels.BackupRestoreViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CSV_MIME_TYPES =
    arrayOf(
        "text/csv",
        "text/x-csv",
        "text/comma-separated-values",
        "text/x-comma-separated-values",
        "application/csv",
        "application/x-csv",
        "application/vnd.ms-excel",
        "text/plain",
        "text/*",
        "application/octet-stream",
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupAndRestore(
    navController: NavController,
    viewModel: BackupRestoreViewModel = hiltViewModel(),
) {
    var importedTitle by remember { mutableStateOf("") }
    val importedSongs = remember { mutableStateListOf<Song>() }
    var showChoosePlaylistDialogOnline by rememberSaveable { mutableStateOf(false) }
    var isProgressStarted by rememberSaveable { mutableStateOf(false) }
    var progressStatus by remember { mutableStateOf("") }
    var progressPercentage by rememberSaveable { mutableIntStateOf(0) }
    
    val backupRestoreProgress by viewModel.backupRestoreProgress.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) {
                viewModel.backup(context, uri)
            }
        }
        
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                viewModel.restore(context, uri)
            }
        }
        
    val importPlaylistFromCsv =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            coroutineScope.launch {
                val result = viewModel.importPlaylistFromCsv(context, uri)
                importedSongs.clear()
                importedSongs.addAll(result)

                if (importedSongs.isNotEmpty()) {
                    showChoosePlaylistDialogOnline = true
                }
            }
        }
        
    val importM3uLauncherOnline = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = viewModel.loadM3UOnline(context, uri)
            importedSongs.clear()
            importedSongs.addAll(result)

            if (importedSongs.isNotEmpty()) {
                showChoosePlaylistDialogOnline = true
            }
        }
    }

    var isRestoring by rememberSaveable { mutableStateOf(false) }
    if (isRestoring) {
        ConfirmDialog(
            title = stringResource(R.string.action_restore),
            text = stringResource(R.string.restore_action_desc),
            confirmText = stringResource(android.R.string.ok),
            onConfirm = { restoreLauncher.launch(arrayOf("application/octet-stream")) },
            onDismiss = { isRestoring = false },
        )
    }

    SettingsPage(title = stringResource(R.string.backup_restore), navController = navController) {
        SettingsGroup(stringResource(R.string.app_name)) {
            SettingsLink(
                title = stringResource(R.string.action_backup),
                description = stringResource(R.string.backup_action_desc),
                icon = R.drawable.backup,
                onClick = {
                    val time = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                    backupLauncher.launch("${context.getString(R.string.app_name)}_$time.backup")
                },
            )
            SettingsLink(
                title = stringResource(R.string.action_restore),
                description = stringResource(R.string.restore_action_desc),
                icon = R.drawable.restore,
                onClick = { isRestoring = true },
            )
        }
        SettingsGroup(stringResource(R.string.bring_in_playlists)) {
            SettingsLink(
                title = stringResource(R.string.spotify_import),
                icon = R.drawable.playlist_import,
                onClick = { navController.navigate("settings/spotify_import") },
            )
            SettingsLink(
                title = stringResource(R.string.import_m3u),
                icon = R.drawable.playlist_add,
                onClick = { importM3uLauncherOnline.launch(arrayOf("audio/*")) },
            )
            SettingsLink(
                title = stringResource(R.string.import_csv),
                icon = R.drawable.playlist_add,
                onClick = { importPlaylistFromCsv.launch(CSV_MIME_TYPES) },
            )
        }
    }

    AddToPlaylistDialogOnline(
        isVisible = showChoosePlaylistDialogOnline,
        allowSyncing = false,
        initialTextFieldValue = importedTitle,
        songs = importedSongs,
        onDismiss = { showChoosePlaylistDialogOnline = false },
        onProgressStart = { newVal -> isProgressStarted = newVal },
        onPercentageChange = { newPercentage -> progressPercentage = newPercentage },
        onStatusChange = { progressStatus = it }
    )

    LaunchedEffect(progressPercentage, isProgressStarted) {
        if (isProgressStarted && progressPercentage == 99) {
            delay(10000)
            if (progressPercentage == 99) {
                isProgressStarted = false
                progressPercentage = 0
            }
        }
    }

    LoadingScreen(
        isVisible = backupRestoreProgress != null || isProgressStarted,
        value = backupRestoreProgress?.percent ?: progressPercentage,
        title = backupRestoreProgress?.title,
        stepText = backupRestoreProgress?.step ?: progressStatus,
        indeterminate = backupRestoreProgress?.indeterminate ?: false,
    )
}
