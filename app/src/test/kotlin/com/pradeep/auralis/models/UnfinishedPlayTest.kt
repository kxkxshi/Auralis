package com.pradeep.auralis.models

import com.pradeep.auralis.utils.PersistentFile
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime

class UnfinishedPlayTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a play survives a restart of the app`() {
        val time = LocalDateTime.of(2027, 1, 2, 8, 30)
        val file = folder.root.resolve("play.data")
        PersistentFile(file).write(UnfinishedPlay("song", 95_000, time))

        val event = (PersistentFile(file).read() as UnfinishedPlay).toEvent()

        assertEquals("song", event.songId)
        assertEquals(95_000, event.playTime)
        assertEquals(time, event.timestamp)
    }
}
