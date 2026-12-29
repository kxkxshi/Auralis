package com.pradeep.auralis.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class StringExtTest {
    @Test
    fun `a proxy address is read with and without a scheme`() {
        for (text in listOf("proxy.example:8080", " proxy.example:8080 ", "http://proxy.example:8080", "socks5://proxy.example:8080/")) {
            val address = text.toInetSocketAddress()
            assertEquals("proxy.example", address.hostString)
            assertEquals(8080, address.port)
        }
    }

    @Test
    fun `codecs are read from a MIME type that has them`() {
        assertEquals("opus", "audio/webm; codecs=\"opus\"".codecsOfMimeType())
        assertEquals("mp4a.40.2", "audio/mp4; codecs=\"mp4a.40.2\"".codecsOfMimeType())
        assertEquals("", "audio/mp4".codecsOfMimeType())
    }

    @Test
    fun `a proxy address without a port is refused`() {
        assertThrows(IllegalArgumentException::class.java) { "proxy.example".toInetSocketAddress() }
    }
}
