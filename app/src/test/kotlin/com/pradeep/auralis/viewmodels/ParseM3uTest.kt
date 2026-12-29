package com.pradeep.auralis.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Test

class ParseM3uTest {
    @Test
    fun `songs are read with their artists`() {
        val lines = listOf("#EXTM3U", "#EXTINF:200,First; Second - A song - live", "https://example.com/1", "#EXTINF:-1, Someone - Other ")

        assertEquals(listOf("A song - live" to listOf("First", "Second"), "Other" to listOf("Someone")), parseM3u(lines))
    }

    @Test
    fun `a song without an artist keeps its title`() {
        assertEquals(listOf("A song" to emptyList<String>()), parseM3u(listOf("#EXTM3U", "#EXTINF:200,A song", "#EXTINF:200,")))
    }

    @Test
    fun `a file that starts with a byte order mark is read`() {
        assertEquals(1, parseM3u(listOf("\uFEFF#EXTM3U", "#EXTINF:200,Someone - A song")).size)
        assertEquals(0, parseM3u(listOf("Not a playlist", "#EXTINF:200,Someone - A song")).size)
    }
}
