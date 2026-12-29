package com.pradeep.auralis.together

import org.junit.Assert.assertEquals
import org.junit.Test

class WebSocketUrlsTest {
    @Test
    fun `an encrypted address has no unencrypted fallback`() {
        assertEquals(listOf("wss://example.com/ws"), webSocketUrlsToTry(" wss://example.com/ws "))
    }

    @Test
    fun `an unencrypted address is also tried encrypted`() {
        assertEquals(
            listOf("ws://192.168.1.5:4242/together", "wss://192.168.1.5:4242/together"),
            webSocketUrlsToTry("ws://192.168.1.5:4242/together"),
        )
    }
}
