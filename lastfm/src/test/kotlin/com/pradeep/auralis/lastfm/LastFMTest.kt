package com.pradeep.auralis.lastfm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LastFMTest {
    @Test
    fun `an error in the answer is thrown`() {
        val error = assertThrows(LastFM.LastFmException::class.java) {
            LastFM.throwIfError("""{"error":9,"message":"Invalid session key - Please re-authenticate"}""")
        }
        assertEquals(9, error.code)
    }

    @Test
    fun `an accepted scrobble is not an error`() {
        LastFM.throwIfError("""{"scrobbles":{"@attr":{"accepted":1,"ignored":0}}}""")
        LastFM.throwIfError("""{"scrobbles":{"scrobble":{"track":{"#text":"An \\"error\\" song"}}}}""")
    }
}
