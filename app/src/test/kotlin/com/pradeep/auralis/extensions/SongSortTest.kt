package com.pradeep.auralis.extensions

import com.pradeep.auralis.db.entities.AlbumEntity
import com.pradeep.auralis.db.entities.ArtistEntity
import com.pradeep.auralis.db.entities.Song
import com.pradeep.auralis.db.entities.SongEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SongSortTest {
    private fun song(title: String, artist: String, album: String? = null) =
        Song(
            song = SongEntity(id = title, title = title),
            artists = listOf(ArtistEntity(id = artist, name = artist)),
            album = album?.let { AlbumEntity(id = it, title = it, songCount = 1, duration = 1) },
        )

    @Test
    fun `an artist's songs stay together, also those without an album`() {
        val songs = listOf(
            song("1", "Zayn"),
            song("2", "Arijit", "Raabta"),
            song("3", "arijit"),
            song("4", "Badshah", "Mercy"),
            song("5", "Arijit", "Kesariya"),
            song("6", "Arijit", "Raabta"),
        )

        assertEquals(listOf("3", "5", "2", "6", "4", "1"), songs.sortedByArtist { it }.map { it.id })
    }

    @Test
    fun `titles are sorted without looking at capital letters`() {
        assertEquals(listOf("abc", "Bcd", "zed", "Zoo"), listOf("Zoo", "abc", "zed", "Bcd").sortedByText { it })
    }
}
