/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune Project Original (2026)
 * Kòi Natsuko (github.com/koiverse)
 * Licensed Under GPL-3.0 | see git history for contributors
 */



package com.pradeep.auralis.innertube.pages

import com.pradeep.auralis.innertube.models.Album
import com.pradeep.auralis.innertube.models.AlbumItem
import com.pradeep.auralis.innertube.models.Artist
import com.pradeep.auralis.innertube.models.ArtistItem
import com.pradeep.auralis.innertube.models.MusicResponsiveListItemRenderer
import com.pradeep.auralis.innertube.models.Runs
import com.pradeep.auralis.innertube.models.SearchSuggestions
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.YTItem
import com.pradeep.auralis.innertube.models.oddElements
import com.pradeep.auralis.innertube.models.splitBySeparator
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

object SearchSuggestionPage {
    private val SUGGESTION_KINDS =
        listOf("searchSuggestionRenderer", "historySuggestionRenderer", "musicResponsiveListItemRenderer")

    private val json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        }

    /**
     * YouTube Music sends the same suggestions in different layouts, even for the same letters: in
     * sections of their own, or all in one shelf. So this looks for them wherever they are, and skips
     * one it can't read instead of losing all of them.
     */
    fun fromResponse(response: JsonObject): SearchSuggestions {
        val suggestions = response["contents"]?.let(::findSuggestions).orEmpty()
        return SearchSuggestions(
            queries =
                suggestions
                    .mapNotNull { it.child("searchSuggestionRenderer") ?: it.child("historySuggestionRenderer") }
                    .mapNotNull { suggestion ->
                        runCatching { json.decodeFromJsonElement<Runs>(suggestion.child("suggestion")!!) }.getOrNull()
                    }.map { text -> text.runs.orEmpty().joinToString(separator = "") { it.text } }
                    .filter { it.isNotBlank() }
                    .distinct(),
            recommendedItems =
                suggestions
                    .mapNotNull { it.child("musicResponsiveListItemRenderer") }
                    .mapNotNull { item ->
                        runCatching { fromMusicResponsiveListItemRenderer(json.decodeFromJsonElement(item)) }.getOrNull()
                    },
        )
    }

    private fun findSuggestions(element: JsonElement): List<JsonObject> =
        when (element) {
            is JsonArray -> element.flatMap(::findSuggestions)
            is JsonObject ->
                if (SUGGESTION_KINDS.any { it in element }) listOf(element) else element.values.flatMap(::findSuggestions)
            else -> emptyList()
        }

    private fun JsonElement?.child(name: String): JsonElement? = (this as? JsonObject)?.get(name)

    fun fromMusicResponsiveListItemRenderer(renderer: MusicResponsiveListItemRenderer): YTItem? {
        return when {
            renderer.isSong -> {
                SongItem(
                    id = renderer.playlistItemData?.videoId ?: return null,
                    title =
                        renderer.flexColumns
                            .firstOrNull()
                            ?.musicResponsiveListItemFlexColumnRenderer
                            ?.text
                            ?.runs
                            ?.firstOrNull()
                            ?.text ?: return null,
                    artists =
                        renderer.flexColumns
                            .getOrNull(1)
                            ?.musicResponsiveListItemFlexColumnRenderer
                            ?.text
                            ?.runs
                            ?.splitBySeparator()
                            ?.getOrNull(1)
                            ?.oddElements()
                            ?.map {
                                Artist(
                                    name = it.text,
                                    id = it.navigationEndpoint?.browseEndpoint?.browseId,
                                )
                            } ?: return null,
                    album =
                        renderer.flexColumns
                            .getOrNull(
                                2,
                            )?.musicResponsiveListItemFlexColumnRenderer
                            ?.text
                            ?.runs
                            ?.firstOrNull()
                            ?.let {
                                Album(
                                    name = it.text,
                                    id = it.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
                                )
                            },
                    duration = null,
                    thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
                    explicit =
                        renderer.badges?.find {
                            it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                        } != null,
                    endpoint = renderer.playEndpoint,
                )
            }
            renderer.isArtist -> {
                ArtistItem(
                    id = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
                    title =
                        renderer.flexColumns
                            .firstOrNull()
                            ?.musicResponsiveListItemFlexColumnRenderer
                            ?.text
                            ?.runs
                            ?.firstOrNull()
                            ?.text
                            ?: return null,
                    thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
                    shuffleEndpoint =
                        renderer.menu
                            ?.menuRenderer
                            ?.items
                            ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE" }
                            ?.menuNavigationItemRenderer
                            ?.navigationEndpoint
                            ?.watchPlaylistEndpoint,
                    radioEndpoint =
                        renderer.menu
                            ?.menuRenderer
                            ?.items
                            ?.find { it.menuNavigationItemRenderer?.icon?.iconType == "MIX" }
                            ?.menuNavigationItemRenderer
                            ?.navigationEndpoint
                            ?.watchPlaylistEndpoint,
                )
            }
            renderer.isAlbum -> {
                val secondaryLine =
                    renderer.flexColumns
                        .getOrNull(1)
                        ?.musicResponsiveListItemFlexColumnRenderer
                        ?.text
                        ?.runs
                        ?.splitBySeparator() ?: return null
                AlbumItem(
                    browseId = renderer.navigationEndpoint?.browseEndpoint?.browseId ?: return null,
                    playlistId =
                        renderer.menu
                            ?.menuRenderer
                            ?.items
                            ?.find {
                                it.menuNavigationItemRenderer?.icon?.iconType == "MUSIC_SHUFFLE"
                            }?.menuNavigationItemRenderer
                            ?.navigationEndpoint
                            ?.watchPlaylistEndpoint
                            ?.playlistId ?: return null,
                    title =
                        renderer.flexColumns
                            .firstOrNull()
                            ?.musicResponsiveListItemFlexColumnRenderer
                            ?.text
                            ?.runs
                            ?.firstOrNull()
                            ?.text ?: return null,
                    artists =
                        secondaryLine.getOrNull(1)?.oddElements()?.map {
                            Artist(
                                name = it.text,
                                id = it.navigationEndpoint?.browseEndpoint?.browseId,
                            )
                        } ?: return null,
                    year =
                        secondaryLine
                            .lastOrNull()
                            ?.firstOrNull()
                            ?.text
                            ?.toIntOrNull(),
                    thumbnail = renderer.thumbnail?.musicThumbnailRenderer?.getThumbnailUrl() ?: return null,
                    explicit =
                        renderer.badges?.find {
                            it.musicInlineBadgeRenderer?.icon?.iconType == "MUSIC_EXPLICIT_BADGE"
                        } != null,
                )
            }
            else -> null
        }
    }
}
