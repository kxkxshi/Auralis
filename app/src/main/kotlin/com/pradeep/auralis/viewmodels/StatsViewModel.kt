/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pradeep.auralis.constants.statToPeriod
import com.pradeep.auralis.db.MusicDatabase
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.ui.screens.OptionStats
import com.pradeep.auralis.utils.MissingDetails
import com.pradeep.auralis.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel
@Inject
constructor(
    val database: MusicDatabase,
) : ViewModel() {
    val selectedOption = MutableStateFlow(OptionStats.CONTINUOUS)
    val indexChips = MutableStateFlow(0)

    /** The start and end of the chosen period, in milliseconds. */
    private val period =
        combine(selectedOption, indexChips) { selection, t ->
            // A period that is still running has no end yet. With the moment the page first opened as
            // its end, songs played after that would never be counted.
            val isRunning = selection == OptionStats.CONTINUOUS || t == 0
            statToPeriod(selection, t) to if (isRunning) Long.MAX_VALUE else statToPeriod(selection, t - 1)
        }

    val listeningTime =
        period
            .flatMapLatest { (from, to) -> database.listeningTime(from, to) }
            .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    val mostPlayedSongsStats =
        period
            .flatMapLatest { (from, to) ->
                database
                    .mostPlayedSongsStats(
                        fromTimeStamp = from,
                        limit = -1,
                        toTimeStamp = to,
                    )
            }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val mostPlayedSongs =
        period
            .flatMapLatest { (from, to) ->
                database
                    .mostPlayedSongs(
                        fromTimeStamp = from,
                        limit = -1,
                        toTimeStamp = to,
                    )
            }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val mostPlayedArtists =
        period
            .flatMapLatest { (from, to) ->
                database
                    .mostPlayedArtists(
                        from,
                        limit = -1,
                        toTimeStamp = to,
                    ).map { artists ->
                        artists.filter { it.artist.isYouTubeArtist }
                    }
            }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val mostPlayedAlbums =
        period
            .flatMapLatest { (from, to) ->
                database.mostPlayedAlbums(
                    from,
                    limit = -1,
                    toTimeStamp = to,
                )
            }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val firstEvent =
        database
            .firstEvent()
            .stateIn(viewModelScope, SharingStarted.Lazily, null)

    init {
        viewModelScope.launch {
            val missingDetails = MissingDetails()
            mostPlayedArtists.collect { artists ->
                missingDetails.artistsIn(artists).forEach { artist ->
                    YouTube.artist(artist.id).onSuccess { artistPage ->
                        database.query {
                            update(artist, artistPage)
                }
                        }
                    }
            }
        }
        viewModelScope.launch {
            val missingDetails = MissingDetails()
            mostPlayedAlbums.collect { albums ->
                missingDetails.albumsIn(albums)
                    .forEach { album ->
                        YouTube
                            .album(album.id)
                            .onSuccess { albumPage ->
                                database.query {
                                    update(album.album, albumPage)
                                }
                            }.onFailure {
                                reportException(it)
                                if (it.message?.contains("NOT_FOUND") == true) {
                                    database.query {
                                        delete(album.album)
                                    }
                                }
                            }
                    }
            }
        }
    }
}
