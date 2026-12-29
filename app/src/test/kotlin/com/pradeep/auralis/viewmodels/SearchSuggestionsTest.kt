package com.pradeep.auralis.viewmodels

import com.pradeep.auralis.innertube.models.SearchSuggestions
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.WatchEndpoint
import com.pradeep.auralis.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs
import com.pradeep.auralis.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig
import com.pradeep.auralis.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchSuggestionsTest {
    private val loaded =
        mapOf(
            "k" to SearchSuggestions(listOf("katseye", "kesariya", "Kesha"), emptyList()),
            "ke" to SearchSuggestions(listOf("kesariya", "kendrick lamar", "kesariya"), listOf(song("Kesariya", video = true), song("Kehlani"))),
        )

    @Test
    fun eachLetter_showsItsOwnSuggestions() {
        assertEquals(listOf("katseye", "kesariya", "Kesha"), loaded.suggestionsFor("k").queries)
        assertEquals(listOf("kesariya", "kendrick lamar"), loaded.suggestionsFor("ke").queries)
    }

    @Test
    fun nextLetter_showsWhatStillMatchesWhileItLoads() {
        val result = loaded.suggestionsFor("kes")

        assertEquals(listOf("kesariya"), result.queries)
        assertEquals(listOf("Kesariya"), result.recommendedItems.map { it.title })
    }

    @Test
    fun letterWithoutSuggestions_keepsWhatStillMatches() {
        val withEmpty = loaded + ("kes" to SearchSuggestions(emptyList(), emptyList()))

        assertEquals(listOf("kesariya"), withEmpty.suggestionsFor("kes").queries)
        assertEquals(listOf("kesariya"), withEmpty.suggestionsFor("kesa").queries)
    }

    @Test
    fun nothingLoadedYet_isEmpty() {
        assertEquals(emptyList<String>(), loaded.suggestionsFor("a").queries)
    }

    @Test
    fun suggestedSongs_comeBeforeVideos() {
        assertEquals(listOf("Kehlani", "Kesariya"), loaded.suggestionsFor("ke").recommendedItems.map { it.title })
    }

    private fun song(title: String, video: Boolean = false) =
        SongItem(
            id = title,
            title = title,
            artists = emptyList(),
            thumbnail = "",
            endpoint =
                WatchEndpoint(
                    videoId = title,
                    watchEndpointMusicSupportedConfigs =
                        WatchEndpointMusicSupportedConfigs(WatchEndpointMusicConfig(MUSIC_VIDEO_TYPE_OMV)),
                ).takeIf { video },
        )
}
