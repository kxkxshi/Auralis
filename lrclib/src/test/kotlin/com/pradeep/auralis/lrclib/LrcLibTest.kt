package com.pradeep.auralis.lrclib

import com.pradeep.auralis.lrclib.models.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class LrcLibTest {
    private fun track(duration: Double, plain: String? = null, synced: String? = null) =
        Track(id = 0, trackName = "Song", artistName = "Someone", duration = duration, plainLyrics = plain, syncedLyrics = synced)

    @Test
    fun `plain lyrics are offered when there are no synced ones`() {
        assertEquals(listOf("plain"), LrcLib.optionsOf(listOf(track(200.0, plain = "plain")), 201))
        assertEquals(listOf("plain"), LrcLib.optionsOf(listOf(track(200.0, plain = "plain")), -1))
    }

    @Test
    fun `plain lyrics come from the song of the same length`() {
        val tracks = listOf(track(200.0), track(260.0, plain = "other"), track(201.0, plain = "plain"))

        assertEquals("plain", LrcLib.plainOf(tracks, "Song", "Someone", 200))
        assertEquals(null, LrcLib.plainOf(tracks, "Song", "Someone", 300))
    }

    @Test
    fun `synced lyrics come first, and only from songs of the same length`() {
        val tracks = listOf(
            track(200.0, plain = "plain", synced = "synced"),
            track(240.0, plain = "other plain", synced = "other"),
            track(202.0, plain = "second plain", synced = "second"),
        )

        assertEquals(listOf("synced", "second", "plain"), LrcLib.optionsOf(tracks, 200))
    }
}
