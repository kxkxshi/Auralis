/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.playback.queues

import androidx.media3.common.MediaItem
import com.pradeep.auralis.extensions.ExtraIsMusicVideo
import com.pradeep.auralis.extensions.metadata
import com.pradeep.auralis.models.MediaMetadata

interface Queue {
    val preloadItem: MediaMetadata?

    suspend fun getInitialStatus(): Status

    fun hasNextPage(): Boolean

    suspend fun nextPage(): List<MediaItem>

    data class Status(
        val title: String?,
        val items: List<MediaItem>,
        val mediaItemIndex: Int,
        val position: Long = 0L,
    ) {
        /** Keeps the item to play, even if it is explicit, and [mediaItemIndex] pointing at it. */
        fun filterExplicit(enabled: Boolean = true): Status = if (enabled) filterOthers { it.filterExplicit() } else this

        /** Keeps the item to play, even if it is a video, and [mediaItemIndex] pointing at it. */
        fun filterVideo(enabled: Boolean = true): Status = if (enabled) filterOthers { it.filterVideo() } else this

        private fun filterOthers(filter: (List<MediaItem>) -> List<MediaItem>): Status {
            val (kept, index) = items.filterAround(mediaItemIndex, filter)
            return copy(items = kept, mediaItemIndex = index)
        }
    }
}

/** Filters all items but the one at [index]. Returns the rest with the new index of that one. */
internal fun <T> List<T>.filterAround(index: Int, filter: (List<T>) -> List<T>): Pair<List<T>, Int> {
    val before = filter(take(index))
    return (before + drop(index).take(1) + filter(drop(index + 1))) to before.size
}

fun List<MediaItem>.filterExplicit(enabled: Boolean = true) =
    if (enabled) {
        filterNot {
            it.metadata?.explicit == true
        }
    } else {
        this
    }

fun List<MediaItem>.filterVideo(enabled: Boolean = true) =
    if (enabled) {
        filterNot {
            it.mediaMetadata.extras?.getBoolean(ExtraIsMusicVideo, false) == true
        }
    } else {
        this
    }
