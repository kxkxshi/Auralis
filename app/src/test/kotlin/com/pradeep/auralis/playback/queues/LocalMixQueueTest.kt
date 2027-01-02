package com.pradeep.auralis.playback.queues

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalMixQueueTest {
    private fun mix(size: Int, vararg lists: List<String>) = LocalMixQueue.mixOf(lists.toList(), size) { it }

    @Test
    fun `every song of the playlist adds to the mix`() {
        assertEquals(listOf("a1", "b1", "c1", "a2"), mix(4, listOf("a1", "a2", "a3"), listOf("b1"), listOf("c1")))
    }

    @Test
    fun `a song comes only once`() {
        assertEquals(listOf("x", "a2", "b2"), mix(10, listOf("x", "a2"), listOf("x", "b2")))
    }

    @Test
    fun `no related songs make an empty mix`() {
        assertEquals(emptyList<String>(), mix(10))
        assertEquals(emptyList<String>(), mix(10, emptyList()))
    }
}
