package com.pradeep.auralis.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

class PersistQueueTest {
    @Test
    fun savedQueue_keepsLastSongAndPosition() {
        val queue =
            PersistQueue(
                title = "Mix",
                items = List(100) { song(it) },
                mediaItemIndex = 42,
                position = 73_000L,
                queueType = QueueType.YOUTUBE,
                queueData = QueueData.YouTubeData(endpoint = "youtube_queue"),
            )

        val restored = roundTrip(queue)

        assertEquals(queue.items, restored.items)
        assertEquals("song42", restored.items[restored.mediaItemIndex].id)
        assertEquals(73_000L, restored.position)
        assertTrue(restored.queueType is QueueType.YOUTUBE)
    }

    private fun song(index: Int) =
        MediaMetadata(
            id = "song$index",
            title = "Song $index",
            artists = listOf(MediaMetadata.Artist(id = "artist", name = "Artist")),
            duration = 200,
            album = MediaMetadata.Album(id = "album", title = "Album"),
        )

    private fun roundTrip(queue: PersistQueue): PersistQueue {
        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(queue) }
        return ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() as PersistQueue }
    }
}
