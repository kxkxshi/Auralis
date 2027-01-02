/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline

/** A song in the queue. Two copies of the same song have the same [item], but each has its own [key]. */
internal data class QueueSong(val key: String, val item: MediaItem)

internal fun Timeline.queueSongAt(index: Int): QueueSong? {
    if (index !in 0 until windowCount) return null
    val window = getWindow(index, Timeline.Window())
    return QueueSong("${window.mediaItem.mediaId}_${window.uid.hashCode()}", window.mediaItem)
}

/** One key for each id, in the same order. An id that comes back later gets a number, so no key is used twice. */
internal fun uniqueKeys(ids: List<String>): List<String> {
    val timesSeen = HashMap<String, Int>()
    val used = HashSet<String>()
    return ids.map { id ->
        var key: String
        do {
            val times = timesSeen.merge(id, 1, Int::plus)!!
            key = if (times == 1) id else "${id}_$times"
        } while (!used.add(key))
        key
    }
}
