package com.pradeep.auralis.viewmodels

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pradeep.auralis.R
import com.pradeep.auralis.db.MusicDatabase
import com.pradeep.auralis.db.entities.PlaylistEntity
import com.pradeep.auralis.db.entities.PlaylistSongMap
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.models.toMediaMetadata
import com.pradeep.auralis.utils.ImportedPlaylist
import com.pradeep.auralis.utils.ImportedTrack
import com.pradeep.auralis.utils.SpotifyFiles
import com.pradeep.auralis.utils.bestMatch
import com.pradeep.auralis.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import javax.inject.Inject

@Immutable
sealed interface SpotifyImportState {
    data class ChooseFile(@StringRes val problem: Int? = null) : SpotifyImportState

    data object Reading : SpotifyImportState

    /** [chosen] holds the indexes of the playlists to import. */
    data class ChoosePlaylists(
        val playlists: List<ImportedPlaylist>,
        val chosen: Set<Int>,
    ) : SpotifyImportState

    data class Importing(val name: String, val done: Int, val total: Int) : SpotifyImportState

    data class Finished(
        val playlists: Int,
        val songs: Int,
        val notFound: List<ImportedTrack>,
        val lostConnection: Boolean,
    ) : SpotifyImportState
}

@HiltViewModel
class SpotifyImportViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) : ViewModel() {
    private val _state = MutableStateFlow<SpotifyImportState>(SpotifyImportState.ChooseFile())
    val state: StateFlow<SpotifyImportState> = _state.asStateFlow()

    fun open(uri: Uri) {
        _state.value = SpotifyImportState.Reading
        viewModelScope.launch {
            val playlists =
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use {
                            SpotifyFiles.read(nameOf(uri), it, likedSongsName = context.getString(R.string.spotify_liked_songs))
                        }
                    }.onFailure(::reportException).getOrNull().orEmpty()
                }
            _state.value =
                if (playlists.isEmpty()) {
                    SpotifyImportState.ChooseFile(problem = R.string.spotify_no_playlists)
                } else {
                    SpotifyImportState.ChoosePlaylists(playlists, chosen = playlists.indices.toSet())
                }
        }
    }

    fun toggle(index: Int) {
        val state = _state.value as? SpotifyImportState.ChoosePlaylists ?: return
        _state.value = state.copy(chosen = if (index in state.chosen) state.chosen - index else state.chosen + index)
    }

    fun startOver() {
        _state.value = SpotifyImportState.ChooseFile()
    }

    fun import() {
        val state = _state.value as? SpotifyImportState.ChoosePlaylists ?: return
        val chosen = state.playlists.filterIndexed { index, _ -> index in state.chosen }
        if (chosen.isEmpty()) return
        _state.value = SpotifyImportState.Importing(chosen.first().name, done = 0, total = chosen.sumOf { it.tracks.size })
        viewModelScope.launch(Dispatchers.IO) {
            _state.value =
                try {
                    importAll(chosen)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    reportException(e)
                    SpotifyImportState.ChooseFile(problem = R.string.spotify_import_failed)
                }
        }
    }

    private suspend fun importAll(playlists: List<ImportedPlaylist>): SpotifyImportState.Finished {
        val total = playlists.sumOf { it.tracks.size }
        val notFound = mutableListOf<ImportedTrack>()
        var done = 0
        var songs = 0
        var finishedPlaylists = 0
        for (playlist in playlists) {
            var playlistId: String? = null
            var position = 0
            for (tracks in playlist.tracks.chunked(CHUNK_SIZE)) {
                _state.value = SpotifyImportState.Importing(playlist.name, done, total)
                val results = coroutineScope { tracks.map { async { find(it) } }.awaitAll() }
                // Every search failed, so this is about the connection and not about the songs.
                if (results.all { it.isFailure }) {
                    return SpotifyImportState.Finished(finishedPlaylists, songs, notFound, lostConnection = true)
                }
                val found = results.mapNotNull { it.getOrNull() }
                notFound += tracks.filterIndexed { index, _ -> results[index].getOrNull() == null }
                if (found.isNotEmpty()) {
                    val id = playlistId ?: PlaylistEntity.generatePlaylistId().also { playlistId = it; finishedPlaylists++ }
                    val isNew = position == 0
                    val start = position
                    database.withTransaction {
                        if (isNew) insert(PlaylistEntity(id = id, name = playlist.name, bookmarkedAt = LocalDateTime.now()))
                        found.forEachIndexed { index, song ->
                            insert(song.toMediaMetadata())
                            insert(PlaylistSongMap(songId = song.id, playlistId = id, position = start + index))
                        }
                    }
                    position += found.size
                    songs += found.size
                }
                done += tracks.size
            }
        }
        return SpotifyImportState.Finished(finishedPlaylists, songs, notFound, lostConnection = false)
    }

    private suspend fun find(track: ImportedTrack): Result<SongItem?> {
        val query = (listOf(track.title) + track.artists.take(2)).joinToString(" ")
        return YouTube.search(query, YouTube.SearchFilter.FILTER_SONG)
            .recoverCatching { YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrThrow() }
            .map { result -> track.bestMatch(result.items.filterIsInstance<SongItem>()) }
    }

    private fun nameOf(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "Spotify"

    private companion object {
        /** How many songs are searched for at the same time. */
        const val CHUNK_SIZE = 5
    }
}
