package com.pradeep.auralis.playback.queues

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueStatusTest {
    /** Songs that end with "!" are explicit. */
    private val withoutExplicit = { songs: List<String> -> songs.filterNot { it.endsWith("!") } }

    @Test
    fun `hiding songs keeps the chosen song current`() {
        val (songs, index) = listOf("a!", "b", "c!", "d", "e!").filterAround(3, withoutExplicit)

        assertEquals(listOf("b", "d"), songs)
        assertEquals("d", songs[index])
    }

    @Test
    fun `the chosen song plays even if it would be hidden`() {
        assertEquals(listOf("b", "c!") to 1, listOf("a!", "b", "c!").filterAround(2, withoutExplicit))
    }

    @Test
    fun `an empty queue stays empty`() {
        assertEquals(emptyList<String>() to 0, emptyList<String>().filterAround(0, withoutExplicit))
    }
}
