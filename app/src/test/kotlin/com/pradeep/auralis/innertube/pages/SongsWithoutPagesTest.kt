package com.pradeep.auralis.innertube.pages

import com.pradeep.auralis.innertube.models.MusicResponsiveListItemRenderer
import com.pradeep.auralis.innertube.models.SongItem
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongsWithoutPagesTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private fun column(vararg texts: String) =
        texts.joinToString(",", """{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[""", "]}}}") { """{"text":"$it"}""" }

    /** A song whose artist and album are plain text, without a page to open. */
    private fun song(vararg columns: String): MusicResponsiveListItemRenderer =
        json.decodeFromString(
            """{"playlistItemData":{"videoId":"abc"},"thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://example.com/a.jpg","width":60,"height":60}]}}},"flexColumns":[${columns.joinToString(",")}],"fixedColumns":[${column("3:05")}]}""",
        )

    private fun check(song: SongItem?) {
        assertEquals("abc", song?.id)
        assertEquals(listOf("Artist"), song?.artists?.map { it.name })
        assertNull(song?.artists?.single()?.id)
        assertNull(song?.album)
    }

    @Test
    fun `library keeps the song`() {
        check(LibraryPage.fromMusicResponsiveListItemRenderer(song(column("Song"), column("Artist"), column("Album"))) as? SongItem)
    }

    @Test
    fun `related songs keep the song`() {
        check(RelatedPage.fromMusicResponsiveListItemRenderer(song(column("Song"), column("Artist"), column("Album"))))
    }

    @Test
    fun `songs of an artist keep the song`() {
        check(ArtistItemsPage.fromMusicResponsiveListItemRenderer(song(column("Song"), column("Artist"), column("1K plays"), column("Album"))))
    }
}
