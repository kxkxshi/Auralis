package com.pradeep.auralis.playback

import androidx.media3.common.Player
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkipTest {
    @Test
    fun `leaving a song early is a skip`() {
        assertTrue(MusicService.isSkip(Player.DISCONTINUITY_REASON_SEEK, 12_000))
    }

    @Test
    fun `passing a song or hearing most of it is not a skip`() {
        assertFalse(MusicService.isSkip(Player.DISCONTINUITY_REASON_SEEK, 500))
        assertFalse(MusicService.isSkip(Player.DISCONTINUITY_REASON_SEEK, 90_000))
    }

    @Test
    fun `the end of a song or a new queue is not a skip`() {
        assertFalse(MusicService.isSkip(Player.DISCONTINUITY_REASON_AUTO_TRANSITION, 12_000))
        assertFalse(MusicService.isSkip(Player.DISCONTINUITY_REASON_REMOVE, 12_000))
    }
}
