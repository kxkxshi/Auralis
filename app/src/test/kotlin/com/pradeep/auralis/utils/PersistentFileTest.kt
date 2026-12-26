package com.pradeep.auralis.utils

import com.pradeep.auralis.models.MediaMetadata
import com.pradeep.auralis.models.PersistQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PersistentFileTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun queueOf(vararg ids: String) =
        PersistQueue(
            title = "Queue",
            items = ids.map { MediaMetadata(id = it, title = it, artists = emptyList(), duration = 1) },
            mediaItemIndex = ids.lastIndex,
            position = 42_000,
        )

    @Test
    fun keepsTheQueueWithItsSongAndPosition() {
        val file = folder.root.resolve("queue.data")
        assertNull(PersistentFile(file).read())
        PersistentFile(file).write(queueOf("a"))
        PersistentFile(file).write(queueOf("a", "b"))
        val saved = PersistentFile(file).read() as PersistQueue
        assertEquals(queueOf("a", "b").items, saved.items)
        assertEquals(1, saved.mediaItemIndex)
        assertEquals(42_000, saved.position)
        assertEquals(listOf("queue.data"), folder.root.list()?.toList())
    }
}
