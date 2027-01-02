package com.pradeep.auralis.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.URI

class YouTubeLinkTest {
    private fun parse(link: String): YouTubeLink? {
        val uri = URI(link)
        val parameters = uri.query.orEmpty().split("&").associate { it.substringBefore("=") to it.substringAfter("=", "") }
        return YouTubeLink.parse(uri.host, uri.path.split("/").filter(String::isNotEmpty), parameters::get)
    }

    @Test
    fun `short links open the video`() {
        assertEquals(YouTubeLink.Video("dQw4w9WgXcQ", null), parse("https://youtu.be/dQw4w9WgXcQ?si=abc"))
        assertEquals(YouTubeLink.Video("dQw4w9WgXcQ", "PL1"), parse("https://youtu.be/dQw4w9WgXcQ?list=PL1"))
    }

    @Test
    fun `every kind of video link opens the video`() {
        listOf("watch?v=abc", "v/abc", "embed/abc", "shorts/abc", "live/abc").forEach {
            assertEquals(it, YouTubeLink.Video("abc", null), parse("https://www.youtube.com/$it"))
        }
    }

    @Test
    fun `playlists open the playlist`() {
        assertEquals(YouTubeLink.Playlist("PL1"), parse("https://music.youtube.com/playlist?list=PL1"))
        assertEquals(YouTubeLink.Playlist("PL1"), parse("https://music.youtube.com/browse/VLPL1"))
        assertEquals(YouTubeLink.Playlist("PL1"), parse("https://www.youtube.com/embed/videoseries?list=PL1"))
    }

    @Test
    fun `browse links open an artist or an album`() {
        assertEquals(YouTubeLink.Artist("UC1"), parse("https://music.youtube.com/browse/UC1"))
        assertEquals(YouTubeLink.Album("MPREb_1"), parse("https://music.youtube.com/browse/MPREb_1"))
        assertEquals(YouTubeLink.Artist("UC1"), parse("https://music.youtube.com/channel/UC1"))
        assertEquals(YouTubeLink.Artist("UC1"), parse("https://www.youtube.com/channel/UC1/videos"))
    }

    @Test
    fun `search links search`() {
        assertEquals(YouTubeLink.Search("kesariya"), parse("https://music.youtube.com/search?q=kesariya"))
    }

    @Test
    fun `links with the name of a channel search for it`() {
        listOf("c/ArijitSingh", "user/ArijitSingh", "@ArijitSingh", "@ArijitSingh/videos").forEach {
            assertEquals(it, YouTubeLink.Search("ArijitSingh"), parse("https://www.youtube.com/$it"))
        }
    }

    @Test
    fun `other links open nothing`() {
        assertNull(parse("https://www.youtube.com/"))
        assertNull(parse("https://youtu.be/"))
        assertNull(parse("https://www.youtube.com/watch"))
        assertNull(parse("https://music.youtube.com/browse/FEmusic_home"))
    }
}
