package com.pradeep.auralis.utils

import com.pradeep.auralis.db.entities.Album
import com.pradeep.auralis.db.entities.Artist
import com.pradeep.auralis.db.entities.ArtistEntity
import java.time.Duration
import java.time.LocalDateTime

/**
 * Picks what to load details for, each only once. Saving the details makes the database send the same
 * list again, so an artist who has no picture would otherwise be loaded over and over.
 */
internal class MissingDetails {
    private val seenIds = mutableSetOf<String>()

    fun artistsIn(artists: List<Artist>, now: LocalDateTime = LocalDateTime.now()): List<ArtistEntity> =
        artists
            .map { it.artist }
            .filter { it.isYouTubeArtist }
            .filter { it.thumbnailUrl == null || Duration.between(it.lastUpdateTime, now) > MAX_AGE }
            .filter { seenIds.add(it.id) }

    fun albumsIn(albums: List<Album>): List<Album> =
        albums.filter { it.album.songCount == 0 && seenIds.add(it.id) }

    private companion object {
        val MAX_AGE: Duration = Duration.ofDays(10)
    }
}
