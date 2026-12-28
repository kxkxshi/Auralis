package com.pradeep.auralis.innertube.pages

import com.pradeep.auralis.innertube.models.AlbumItem
import com.pradeep.auralis.innertube.models.SectionListRenderer
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.response.SearchResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses results in the shape YouTube Music returned for the search "kesariya" in December 2026. */
class SearchSummaryPageTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private fun play(videoId: String, type: String) =
        """"playlistItemData":{"videoId":"$videoId"},"overlay":{"musicItemThumbnailOverlayRenderer":{"content":{"musicPlayButtonRenderer":{"playNavigationEndpoint":{"watchEndpoint":{"videoId":"$videoId","watchEndpointMusicSupportedConfigs":{"watchEndpointMusicConfig":{"musicVideoType":"$type"}}}}}}}}"""

    private fun playList(id: String) =
        """"overlay":{"musicItemThumbnailOverlayRenderer":{"content":{"musicPlayButtonRenderer":{"playNavigationEndpoint":{"watchPlaylistEndpoint":{"playlistId":"$id"}}}}}}"""

    private fun open(id: String, type: String) =
        """"navigationEndpoint":{"browseEndpoint":{"browseId":"$id","browseEndpointContextSupportedConfigs":{"browseEndpointContextMusicConfig":{"pageType":"MUSIC_PAGE_TYPE_$type"}}}}"""

    private val menu =
        listOf("MUSIC_SHUFFLE" to "RDAO1", "MIX" to "RDEM1").joinToString(",", """"menu":{"menuRenderer":{"items":[""", "]}}") { (icon, id) ->
            """{"menuNavigationItemRenderer":{"text":{"runs":[{"text":"$icon"}]},"icon":{"iconType":"$icon"},"navigationEndpoint":{"watchPlaylistEndpoint":{"playlistId":"$id"}}}}"""
        }

    /** One result, in the itemSectionRenderer of its own that YouTube Music wraps it in. */
    private fun result(title: String, line: List<String>, vararg extra: String): String {
        val runs = line.joinToString(",") { """{"text":"$it"}""" }
        val fields = extra.joinToString("") { ",$it" }
        return """{"itemSectionRenderer":{"contents":[{"musicResponsiveListItemRenderer":{"thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.com/a.jpg","width":60,"height":60}]}}},"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"$title"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[$runs]}}}]$fields}}]}}"""
    }

    private fun sections(vararg results: String): List<SectionListRenderer.Content> =
        json.decodeFromString<SearchResponse>(
            """{"contents":{"tabbedSearchResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[${results.joinToString(",")}]}}}}]}}}""",
        ).contents!!.tabbedSearchResultsRenderer!!.tabs.first().tabRenderer.content!!.sectionListRenderer!!.contents!!

    private val song = result("Kesariya", listOf("Song", " • ", "Arijit Singh", " • ", "999M plays"), play("s1", "MUSIC_VIDEO_TYPE_ATV"))
    private val video = result("Kesariya (Synthwave)", listOf("Video", " • ", "VDJ Fly", " & ", "Arijit Singh", " • ", "28M views"), play("v1", "MUSIC_VIDEO_TYPE_UGC"))
    private val secondSong = result("Kesariya Balma", listOf("Song", " • ", "Lata Mangeshkar"), play("s2", "MUSIC_VIDEO_TYPE_ATV"))
    private val episode = result("Teri Mitti", listOf("Episode", " • ", "Apr 30, 2019", " • ", "Manoj Shukla"), play("e1", "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"))
    private val album = result("Kesariya Ujiyara", listOf("Single", " • ", "REYHAAT 01", " • ", "2026"), open("MPREb_1", "ALBUM"), playList("OLAK1"), """"badges":[{"textBadgeRenderer":{"label":{"runs":[{"text":"NEW"}]}}}]""")
    private val playlist = result("Bhojpuri Essentials", listOf("Playlist", " • ", "YouTube Music", " • ", "58 songs"), open("VLRDCLAK1", "PLAYLIST"), playList("RDCLAK1"), menu)
    private val artist = result("Pritam", listOf("Artist", " • ", "584M monthly audience"), open("UC1", "ARTIST"), menu)
    private val profile = result("Kesariya The Band", listOf("Profile", " • ", "@KesariyaTheBand"), open("UC2", "USER_CHANNEL"))

    @Test
    fun fromItemSections_groupsSeparatelyWrappedResultsByType() {
        val summaries = SearchSummaryPage.fromItemSections(
            sections(song, video, episode, secondSong, album, playlist, artist, profile, song),
        )

        assertEquals(
            listOf(
                "Songs" to listOf("s1", "s2"),
                "Videos" to listOf("v1"),
                "Albums" to listOf("MPREb_1"),
                "Playlists" to listOf("RDCLAK1"),
                "Artists" to listOf("UC1"),
            ),
            summaries.map { summary -> summary.title to summary.items.map { it.id } },
        )
        val firstSong = summaries.first().items.first() as SongItem
        assertEquals(listOf("Arijit Singh"), firstSong.artists.map { it.name })
        assertNull(firstSong.album)
        assertEquals(2026, (summaries[2].items.single() as AlbumItem).year)
    }

    @Test
    fun fromItemSections_letsVideosBeHidden() {
        val page = SearchSummaryPage(SearchSummaryPage.fromItemSections(sections(song, video)))

        assertEquals(listOf("Songs"), page.filterVideo(true).summaries.map { it.title })
    }

    @Test
    fun fromItemSections_isEmptyWithoutWrappedResults() {
        assertTrue(SearchSummaryPage.fromItemSections(emptyList()).isEmpty())
    }

    @Test
    fun songsFirst_movesVideosBelowSongs() {
        val summaries = SearchSummaryPage.fromItemSections(sections(video, album, song))

        assertEquals(
            listOf("Songs", "Videos", "Albums"),
            SearchSummaryPage.songsFirst(summaries).map { it.title },
        )
    }

    @Test
    fun songsFirst_keepsASongAsTopResultWithoutItsVideos() {
        val items = SearchSummaryPage.fromItemSections(sections(song, video)).flatMap { it.items }
        val top = SearchSummary("Top result", items)
        val rest = SearchSummaryPage.fromItemSections(sections(secondSong, song, artist))

        assertEquals(
            listOf(
                "Top result" to listOf("s1"),
                "Songs" to listOf("s2"),
                "Videos" to listOf("v1"),
                "Artists" to listOf("UC1"),
            ),
            SearchSummaryPage.songsFirst(listOf(top) + rest, top).map { summary -> summary.title to summary.items.map { it.id } },
        )
    }

    @Test
    fun songsFirst_putsTheSongAboveAVideoThatWasTheTopResult() {
        val top = SearchSummary("Top result", SearchSummaryPage.fromItemSections(sections(video)).single().items)
        val rest = SearchSummaryPage.fromItemSections(sections(secondSong))
        val moreSongs = SearchSummaryPage.fromItemSections(sections(song, secondSong)).single().items

        assertEquals(
            listOf("Songs" to listOf("s1", "s2"), "Videos" to listOf("v1")),
            SearchSummaryPage.songsFirst(listOf(top) + rest, top, moreSongs).map { summary -> summary.title to summary.items.map { it.id } },
        )
    }
}
