package com.pradeep.auralis.playback.queues

import com.pradeep.auralis.innertube.models.Album
import com.pradeep.auralis.innertube.models.BrowseEndpoint
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.WatchEndpoint
import com.pradeep.auralis.innertube.models.WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig.Companion.MUSIC_VIDEO_TYPE_OMV
import com.pradeep.auralis.innertube.pages.NextResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionFilterTest {
    @Test
    fun remixTitles_areRecognised() {
        listOf(
            "Kesariya (Remix)",
            "Kesariya - Dance Mix",
            "Tum Hi Ho [DJ Chetas Remix]",
            "Levitating (Club Mix)",
            "Arijit Singh Mashup 2024",
            "Heeriye (Slowed + Reverb)",
            "Blinding Lights - sped up",
            "Apna Bana Le (Lo-Fi)",
            "Pehla Nasha (Jhankar Beats)",
            "Kesariya (Synthwave)",
            "Akhiyaan Gulaab (Emrose Flip) | Emrose Percussion",
            "Mere Mehboob Club Mix(Remix By Dj Hardik)",
            "Ve Kamleya - Lofi Mix",
        ).forEach { assertTrue(it, isRemixTitle(it)) }
    }

    @Test
    fun originalTitles_areKept() {
        listOf(
            "Kesariya (From \"Brahmastra\")",
            "Dj Wale Babu",
            "Flip Reset",
            "Shaamat (Ankit Tiwari Version)",
            "Mixed Emotions",
            "In the Mix",
            "Strobe (Original Mix)",
            "Here Comes the Sun (2019 Mix)",
            "Tum Hi Ho",
            "Fix You (Live)",
        ).forEach { assertFalse(it, isRemixTitle(it)) }
    }

    @Test
    fun suggestions_loseRemixesOnlyForAnOriginal() {
        val songs = listOf(song("a"), song("b", "Song (Remix)"), song("c", album = "Hits: The Remixes"))

        assertEquals(listOf("a"), songs.suggestionsFor("Song").map { it.id })
        assertEquals(songs, songs.suggestionsFor("Song (Remix)"))
    }

    @Test
    fun onlySongRadios_areFiltered() {
        assertTrue(WatchEndpoint(videoId = "a").isSongRadio())
        assertTrue(WatchEndpoint(videoId = "a", playlistId = "RDAMVMa").isSongRadio())
        assertFalse(WatchEndpoint(videoId = "a", playlistId = "PLmine").isSongRadio())
        assertFalse(WatchEndpoint(playlistId = "RDAMPLmine").isSongRadio())
    }

    @Test
    fun radioWithEnoughOriginals_asksForNothingMore() {
        val radio = radio(listOf(song("now")) + remixes(20) + originals("o", 10))

        val kept = keep(radio, related = { error("not needed") }, next = { error("not needed") })

        assertEquals(listOf("now") + originals("o", 10).map { it.id }, kept.items.map { it.id })
        assertEquals(0, kept.currentIndex)
        assertEquals("page1", kept.continuation)
    }

    @Test
    fun radioFullOfRemixes_isFilledWithOriginals() {
        val radio = radio(listOf(song("now")) + remixes(49))

        val kept =
            keep(
                radio,
                related = { originals("related", 4) + remixes(3) },
                next = { radio(originals("next", 8), current = null, continuation = "page2") },
            )

        assertEquals(13, kept.items.size)
        assertTrue(kept.items.none { it.isRemix() })
        assertEquals("page2", kept.continuation)
    }

    @Test
    fun radioWithNoOriginalsAnywhere_keepsPlaying() {
        val radio = radio(listOf(song("now")) + remixes(5))

        val kept = keep(radio, related = { emptyList() }, next = { null })

        assertEquals(radio.items, kept.items)
        assertEquals(0, kept.currentIndex)
    }

    @Test
    fun currentSong_staysCurrentWhenSongsBeforeItAreDropped() {
        val radio = radio(remixes(3) + song("now") + originals("o", 10), current = 3)

        val kept = keep(radio, related = { emptyList() }, next = { null })

        assertEquals("now", kept.items[kept.currentIndex!!].id)
    }

    @Test
    fun radioOfARemix_isLeftAlone() {
        val radio = radio(remixes(5))

        assertEquals(radio, keep(radio, seed = "Song (Remix)", related = { error("") }, next = { error("") }))
    }

    @Test
    fun suggestions_loseVideosEvenForARemix() {
        val songs = listOf(song("a"), video("v"), song("b", "Song (Remix)"))

        assertEquals(listOf("a"), songs.suggestionsFor("Song").map { it.id })
        assertEquals(listOf("a", "b"), songs.suggestionsFor("Song (Remix)").map { it.id })
        assertEquals(listOf("a", "b"), songs.suggestionsFor(null).map { it.id })
    }

    @Test
    fun songRadio_losesItsVideos() {
        val radio = radio(listOf(song("now"), video("v1")) + originals("o", 10) + video("v2"))

        val kept = keep(radio, related = { error("not needed") }, next = { error("not needed") })

        assertEquals(listOf("now") + originals("o", 10).map { it.id }, kept.items.map { it.id })
    }

    @Test
    fun radioOfAVideo_keepsPlayingItAndSuggestsSongs() {
        val radio = radio(listOf(video("v1"), video("now")) + originals("o", 10), current = 1)

        val kept = keep(radio, related = { emptyList() }, next = { null })

        assertEquals("now", kept.items[kept.currentIndex!!].id)
        assertEquals(11, kept.items.size)
    }

    @Test
    fun radioOfARemix_losesOnlyItsVideos() {
        val radio = radio(remixes(12) + video("v1"))

        val kept = keep(radio, seed = "Song (Remix)", related = { error("") }, next = { error("") })

        assertEquals(remixes(12), kept.items)
    }

    @Test
    fun artistRadio_losesItsVideosUnlessItHasNothingElse() {
        val mixed = radio(listOf(video("v1"), song("now"), video("v2"), song("a")), current = 1)
        val onlyVideos = radio(listOf(video("v1"), video("v2")))

        assertEquals(listOf("now", "a"), mixed.withoutVideos().items.map { it.id })
        assertEquals(0, mixed.withoutVideos().currentIndex)
        assertEquals(onlyVideos, onlyVideos.withoutVideos())
    }

    @Test
    fun onlyPlaylistsMadeByYouTubeMusic_areRadios() {
        assertTrue(WatchEndpoint(playlistId = "RDEMartist").isRadio())
        assertTrue(WatchEndpoint(playlistId = "RDAMPLmine").isRadio())
        assertFalse(WatchEndpoint(videoId = "a", playlistId = "PLmine").isRadio())
        assertFalse(WatchEndpoint(playlistId = "RDCLAKcurated").isRadio())
        assertFalse(WatchEndpoint(videoId = "a").isRadio())
    }

    private fun keep(
        radio: NextResult,
        seed: String = "Song",
        related: () -> List<SongItem>,
        next: () -> NextResult?,
    ) = runBlocking {
        radio.keepOriginals(seed, loadRelated = { related() }, loadNext = { _, _ -> next() })
    }

    private fun radio(
        items: List<SongItem>,
        current: Int? = 0,
        continuation: String? = "page1",
    ) = NextResult(
        items = items,
        currentIndex = current,
        relatedEndpoint = BrowseEndpoint("related"),
        continuation = continuation,
        endpoint = WatchEndpoint(playlistId = "RDAMVMnow"),
    )

    private fun remixes(count: Int) = List(count) { song("remix$it", "Song $it (Remix)") }

    private fun originals(prefix: String, count: Int) = List(count) { song("$prefix$it") }

    private fun video(id: String) =
        song(id).copy(
            endpoint =
                WatchEndpoint(
                    videoId = id,
                    watchEndpointMusicSupportedConfigs =
                        WatchEndpoint.WatchEndpointMusicSupportedConfigs(
                            WatchEndpoint.WatchEndpointMusicSupportedConfigs.WatchEndpointMusicConfig(MUSIC_VIDEO_TYPE_OMV),
                        ),
                ),
        )

    private fun song(id: String, title: String = "Song", album: String? = null) =
        SongItem(
            id = id,
            title = title,
            artists = emptyList(),
            album = album?.let { Album(it, "album") },
            thumbnail = "",
        )
}
