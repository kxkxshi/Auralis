/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.playback.queues

import androidx.media3.common.MediaItem
import com.pradeep.auralis.db.MusicDatabase
import com.pradeep.auralis.db.entities.PlaylistSong
import com.pradeep.auralis.db.entities.RelatedSongMap
import com.pradeep.auralis.db.entities.Song
import com.pradeep.auralis.extensions.toMediaItem
import com.pradeep.auralis.models.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first

class LocalMixQueue(
    private val database: MusicDatabase,
    private val playlistId: String,
    private val maxMixSize: Int = 50,
) : Queue {
    override val preloadItem: MediaMetadata? = null

    override suspend fun getInitialStatus(): Queue.Status = withContext(Dispatchers.IO) {
        val playlistSongEntities = database.playlistSongs(playlistId).first()
        val playlistSongIds = playlistSongEntities.map { it.map.songId }

        val inPlaylist = playlistSongIds.toSet()
        val relatedSongs = playlistSongIds.shuffled().map { songId ->
            database.relatedSongs(songId).filter { it.id !in inPlaylist }
        }
        val finalMix = mixOf(relatedSongs, maxMixSize) { it.id }

        Queue.Status(
            title = "Mix from Playlist",
            items = finalMix.map { it.toMediaItem() },
            mediaItemIndex = 0,
        )
    }

    override fun hasNextPage(): Boolean = false
    override suspend fun nextPage(): List<MediaItem> = emptyList()

    companion object {
        /** Takes one from each list in turn, so that every song of the playlist has a say and not only the first few. */
        internal fun <T> mixOf(lists: List<List<T>>, size: Int, id: (T) -> String): List<T> =
            (0 until (lists.maxOfOrNull { it.size } ?: 0))
                .asSequence()
                .flatMap { index -> lists.asSequence().mapNotNull { it.getOrNull(index) } }
                .distinctBy(id)
                .take(size)
                .toList()
    }
}
