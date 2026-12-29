/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.playback.queues

import androidx.media3.common.MediaItem
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.innertube.models.WatchEndpoint
import com.pradeep.auralis.innertube.pages.NextResult
import com.pradeep.auralis.extensions.toMediaItem
import com.pradeep.auralis.models.MediaMetadata
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

class YouTubeQueue(
    private var endpoint: WatchEndpoint,
    override val preloadItem: MediaMetadata? = null,
) : Queue {
    private var continuation: String? = null
    private val isSongRadio = endpoint.isSongRadio()
    private val isRadio = endpoint.isRadio()
    private var seedTitle: String? = preloadItem?.title
    private val queuedIds = mutableSetOf<String>()

    override suspend fun getInitialStatus(): Queue.Status {
        val nextResult = loadNext()
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        return Queue.Status(
            title = nextResult.title,
            items = nextResult.items.map { it.toMediaItem() },
            mediaItemIndex = nextResult.currentIndex ?: 0,
        )
    }

    override fun hasNextPage(): Boolean = continuation != null

    override suspend fun nextPage(): List<MediaItem> {
        val nextResult = loadNext()
        endpoint = nextResult.endpoint
        continuation = nextResult.continuation
        return nextResult.items.map { it.toMediaItem() }
    }

    private suspend fun loadNext(): NextResult =
        withContext(IO) {
            val result = YouTube.next(endpoint, continuation).getOrThrow()
            if (!isSongRadio) return@withContext if (isRadio) result.withoutVideos() else result

            val seed =
                seedTitle
                    ?: result.items.getOrNull(result.currentIndex ?: 0)?.title
                    ?: return@withContext result
            seedTitle = seed
            result
                .keepOriginals(
                    seedTitle = seed,
                    queuedIds = queuedIds,
                    loadRelated = { YouTube.related(it).getOrNull()?.songs.orEmpty() },
                    loadNext = { next, token -> YouTube.next(next, token).getOrNull() },
                ).also { kept -> queuedIds += kept.items.map { it.id } }
        }

    companion object {
        fun radio(song: MediaMetadata) = YouTubeQueue(WatchEndpoint(song.id), song)
    }
}
