/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.innertube.models.SearchSuggestions
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.YTItem
import com.pradeep.auralis.innertube.models.filterExplicit
import com.pradeep.auralis.innertube.models.filterVideo
import com.pradeep.auralis.innertube.models.isVideo
import com.pradeep.auralis.constants.HideExplicitKey
import com.pradeep.auralis.constants.HideVideoKey
import com.pradeep.auralis.db.MusicDatabase
import com.pradeep.auralis.db.entities.SearchHistory
import com.pradeep.auralis.utils.dataStore
import com.pradeep.auralis.utils.get
import com.pradeep.auralis.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OnlineSearchSuggestionViewModel
@Inject
constructor(
    @ApplicationContext val context: Context,
    database: MusicDatabase,
) : ViewModel() {
    val query = MutableStateFlow("")

    /** Every answer so far by what was typed, so a slow connection doesn't leave the list empty. */
    private val loaded = MutableStateFlow(emptyMap<String, SearchSuggestions>())

    /** What was asked already. One that failed, or that the typing went past, can be asked again. */
    private val asked = mutableSetOf<String>()

    /** Why the last request failed, or null if it worked. */
    private val failure = MutableStateFlow<String?>(null)

    private val _viewState = MutableStateFlow(SearchSuggestionViewState())
    val viewState = _viewState.asStateFlow()

    init {
        viewModelScope.launch {
            query.collect { load(it) }
        }
        viewModelScope.launch {
            query
                .flatMapLatest { query ->
                    if (query.isBlank()) {
                        database.searchHistory().map { history -> SearchSuggestionViewState(history = history) }
                    } else {
                        combine(database.searchHistory(query), loaded, failure) { matches, loaded, failure ->
                            val history = matches.take(3)
                            val result = loaded.suggestionsFor(query)
                            SearchSuggestionViewState(
                                query = query,
                                history = history,
                                suggestions = result.queries.filter { suggestion -> history.none { it.query == suggestion } },
                                items =
                                    result.recommendedItems
                                        .filterExplicit(context.dataStore.get(HideExplicitKey, false))
                                        .filterVideo(context.dataStore.get(HideVideoKey, false)),
                                failure = failure.takeIf { result.isEmpty },
                                hasNoResults = history.isEmpty() && result.isEmpty && loaded[query]?.isEmpty == true,
                            )
                        }
                    }
                }.collect {
                    _viewState.value = it
                }
        }
    }

    /** Asks for suggestions for each letter typed, without dropping the answers still on their way. */
    private fun load(query: String) {
        if (query.isBlank() || !asked.add(query)) return
        viewModelScope.launch {
            val suggestions = YouTube.searchSuggestions(query).onFailure(::onFailed).getOrNull()
            if (suggestions?.isEmpty == false) show(query, suggestions)
            if (suggestions == null || suggestions.songCount < ENOUGH_SONGS) {
                val songs = findSongs(query)
                if (!songs.isNullOrEmpty() || (songs != null && suggestions != null)) {
                    show(
                        query,
                        SearchSuggestions(suggestions?.queries.orEmpty(), suggestions?.recommendedItems.orEmpty() + songs),
                    )
                }
                if (songs == null || suggestions == null) asked -= query
            }
        }
    }

    private fun onFailed(error: Throwable) {
        reportException(error)
        failure.value = error.message?.lineSequence()?.first()?.take(120) ?: error.javaClass.simpleName
    }

    private fun show(query: String, suggestions: SearchSuggestions) {
        loaded.update { it + (query to suggestions) }
        failure.value = null
    }

    /** Searches for songs once the typing pauses. Null if it went on, or if the search failed. */
    private suspend fun findSongs(query: String): List<YTItem>? {
        if (query.trim().length < MIN_SONG_SEARCH_LENGTH) return emptyList()
        delay(TYPING_PAUSE_MS)
        if (this.query.value != query) return null
        return YouTube
            .search(query, YouTube.SearchFilter.FILTER_SONG)
            .onFailure(::onFailed)
            .getOrNull()
            ?.items
            ?.take(MAX_SONGS)
    }

    private companion object {
        const val MIN_SONG_SEARCH_LENGTH = 3
        const val TYPING_PAUSE_MS = 300L
        const val ENOUGH_SONGS = 3
        const val MAX_SONGS = 5
    }
}

private val SearchSuggestions.songCount: Int
    get() = recommendedItems.count { it is SongItem && !it.isVideo }

/**
 * The suggestions for [query]. While there are none, the ones for the longest part of it that has some
 * are used, if they still match. Songs come before videos.
 */
internal fun Map<String, SearchSuggestions>.suggestionsFor(query: String): SearchSuggestions {
    val exact = this[query]?.takeIf { !it.isEmpty }
    val result =
        exact
            ?: filter { (typed, result) -> !result.isEmpty && query.startsWith(typed, ignoreCase = true) }
                .maxByOrNull { it.key.length }
                ?.value
            ?: return SearchSuggestions(emptyList(), emptyList())
    return SearchSuggestions(
        queries = result.queries.distinct().filter { exact != null || it.contains(query, ignoreCase = true) },
        recommendedItems =
            result.recommendedItems
                .filter { exact != null || it.title.contains(query, ignoreCase = true) }
                .distinctBy { it.id }
                .sortedBy { it.isVideo },
    )
}

data class SearchSuggestionViewState(
    val query: String = "",
    val history: List<SearchHistory> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val items: List<YTItem> = emptyList(),
    val failure: String? = null,
    val hasNoResults: Boolean = false,
)
