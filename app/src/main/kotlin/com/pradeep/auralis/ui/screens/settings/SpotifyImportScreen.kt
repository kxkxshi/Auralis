package com.pradeep.auralis.ui.screens.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.R
import com.pradeep.auralis.ui.component.IconButton
import com.pradeep.auralis.ui.utils.backToMain
import com.pradeep.auralis.viewmodels.SpotifyImportState
import com.pradeep.auralis.viewmodels.SpotifyImportViewModel

private const val SPOTIFY_PRIVACY_URL = "https://www.spotify.com/account/privacy/"

/** Copies playlists out of the files that Spotify gives people about their own account. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotifyImportScreen(
    navController: NavController,
    viewModel: SpotifyImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::open) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.spotify_import)) },
                navigationIcon = {
                    IconButton(onClick = navController::navigateUp, onLongClick = navController::backToMain) {
                        Icon(painterResource(R.drawable.arrow_back), contentDescription = stringResource(R.string.back_button_desc))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = Color.Transparent,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(
                    LocalPlayerAwareWindowInsets.current.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (val current = state) {
                is SpotifyImportState.ChooseFile ->
                    chooseFile(
                        problem = current.problem,
                        onOpenSpotify = { runCatching { uriHandler.openUri(SPOTIFY_PRIVACY_URL) } },
                        // File apps don't agree on the type of a CSV or JSON file.
                        onChooseFile = { filePicker.launch(arrayOf("*/*")) },
                    )
                SpotifyImportState.Reading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                is SpotifyImportState.ChoosePlaylists -> choosePlaylists(current, viewModel::toggle, viewModel::import)
                is SpotifyImportState.Importing -> item { Progress(current) }
                is SpotifyImportState.Finished -> finished(current, viewModel::startOver)
            }
        }
    }
}

private fun LazyListScope.chooseFile(problem: Int?, onOpenSpotify: () -> Unit, onChooseFile: () -> Unit) {
    if (problem != null) {
        item { Text(stringResource(problem), color = MaterialTheme.colorScheme.error) }
    }
    item {
        StepCard(title = stringResource(R.string.spotify_step_get), text = stringResource(R.string.spotify_step_get_text)) {
            OutlinedButton(onClick = onOpenSpotify) { Text(stringResource(R.string.spotify_open)) }
        }
    }
    item {
        StepCard(title = stringResource(R.string.spotify_step_file), text = stringResource(R.string.spotify_step_file_text)) {
            Button(onClick = onChooseFile) { Text(stringResource(R.string.spotify_choose_file)) }
        }
    }
}

private fun LazyListScope.choosePlaylists(
    state: SpotifyImportState.ChoosePlaylists,
    onToggle: (Int) -> Unit,
    onImport: () -> Unit,
) {
    item { Text(stringResource(R.string.spotify_choose_playlists), style = MaterialTheme.typography.titleMedium) }
    itemsIndexed(state.playlists) { index, playlist ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().clickable { onToggle(index) }.padding(vertical = 4.dp),
        ) {
            Checkbox(checked = index in state.chosen, onCheckedChange = { onToggle(index) })
            Column {
                Text(playlist.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = pluralStringResource(R.plurals.n_song, playlist.tracks.size, playlist.tracks.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    item {
        Button(onClick = onImport, enabled = state.chosen.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.spotify_start_import))
        }
    }
}

@Composable
private fun Progress(state: SpotifyImportState.Importing) {
    // The import stops when the phone closes the app, so the screen stays on.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    StepCard(title = state.name, text = stringResource(R.string.spotify_importing, state.done, state.total)) {
        LinearProgressIndicator(progress = { state.done / state.total.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}

private fun LazyListScope.finished(state: SpotifyImportState.Finished, onStartOver: () -> Unit) {
    item {
        StepCard(
            title = stringResource(if (state.lostConnection) R.string.spotify_stopped else R.string.spotify_finished),
            text = listOfNotNull(
                stringResource(R.string.spotify_lost_connection).takeIf { state.lostConnection },
                pluralStringResource(R.plurals.spotify_songs_added, state.songs, state.songs),
                stringResource(R.string.spotify_find_them).takeIf { state.songs > 0 },
            ).joinToString("\n"),
        ) {
            OutlinedButton(onClick = onStartOver) { Text(stringResource(R.string.spotify_again)) }
        }
    }
    if (state.notFound.isEmpty()) return
    item {
        Text(
            text = pluralStringResource(R.plurals.spotify_not_found, state.notFound.size, state.notFound.size),
            style = MaterialTheme.typography.titleMedium,
        )
    }
    items(state.notFound) { track ->
        Text(
            text = (listOf(track.title) + track.artists.joinToString(", ")).filter(String::isNotEmpty).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StepCard(title: String, text: String, action: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action()
        }
    }
}
