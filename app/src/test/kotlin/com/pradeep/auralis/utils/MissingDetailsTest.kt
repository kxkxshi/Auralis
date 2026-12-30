package com.pradeep.auralis.utils

import com.pradeep.auralis.db.entities.Album
import com.pradeep.auralis.db.entities.AlbumEntity
import com.pradeep.auralis.db.entities.Artist
import com.pradeep.auralis.db.entities.ArtistEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class MissingDetailsTest {
    private val now = LocalDateTime.of(2026, 12, 30, 12, 0)

    private fun artist(id: String, picture: String?, daysOld: Long = 0) =
        Artist(ArtistEntity(id = id, name = id, thumbnailUrl = picture, lastUpdateTime = now.minusDays(daysOld)), songCount = 1)

    @Test
    fun `artists are loaded when they have no picture or are old`() {
        val artists = listOf(artist("UC1", null), artist("UC2", "a"), artist("UC3", "a", daysOld = 11), artist("LA4", null))

        assertEquals(listOf("UC1", "UC3"), MissingDetails().artistsIn(artists, now).map { it.id })
    }

    @Test
    fun `an artist who still has no picture is not loaded again`() {
        val missing = MissingDetails()
        missing.artistsIn(listOf(artist("UC1", null)), now)

        assertEquals(listOf("UC2"), missing.artistsIn(listOf(artist("UC1", null), artist("UC2", null)), now).map { it.id })
    }

    @Test
    fun `an album without songs is loaded once`() {
        val albums = listOf(Album(AlbumEntity(id = "MPREb_1", title = "Empty", songCount = 0, duration = 0)))
        val missing = MissingDetails()

        assertEquals(1, missing.albumsIn(albums).size)
        assertEquals(0, missing.albumsIn(albums).size)
    }
}
