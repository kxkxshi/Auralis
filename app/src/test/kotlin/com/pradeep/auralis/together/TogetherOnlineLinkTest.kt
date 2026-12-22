package com.pradeep.auralis.together

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TogetherOnlineLinkTest {
    @Test
    fun sharedLink_roundTrip() {
        assertEquals("ABCDE23456", TogetherOnlineLink.decode(TogetherOnlineLink.encode("ABCDE23456")))
    }

    @Test
    fun appLink_isDecoded() {
        assertEquals("ABCDE23456", TogetherOnlineLink.decode("auralis://join?code=abcde23456"))
    }

    @Test
    fun otherText_isNotALink() {
        for (text in listOf("ABCDE23456", "https://auralisplay.me/join/short", "https://example.com/join/ABCDE23456")) {
            assertNull(text, TogetherOnlineLink.decode(text))
        }
    }
}
