package com.pradeep.auralis.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueSongTest {
    @Test
    fun `keeps the id as the key when every song is different`() {
        assertEquals(listOf("a", "b", "c"), uniqueKeys(listOf("a", "b", "c")))
    }

    @Test
    fun `gives each copy of a song its own key`() {
        assertEquals(listOf("a", "b", "a_2", "a_3"), uniqueKeys(listOf("a", "b", "a", "a")))
    }

    @Test
    fun `does not reuse a key that looks like a numbered copy`() {
        val keys = uniqueKeys(listOf("a_2", "a", "a", "a_2"))
        assertEquals(keys.size, keys.toSet().size)
    }
}
