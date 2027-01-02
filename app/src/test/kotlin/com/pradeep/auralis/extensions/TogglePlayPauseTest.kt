package com.pradeep.auralis.extensions

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.Proxy

class TogglePlayPauseTest {
    private fun callsFor(playWhenReady: Boolean, state: Int): List<String> {
        val calls = mutableListOf<String>()
        val player =
            Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, _ ->
                when (method.name) {
                    "getPlayWhenReady" -> playWhenReady
                    "getPlaybackState" -> state
                    else -> null.also { calls += method.name }
                }
            } as Player
        player.togglePlayPause()
        return calls
    }

    @Test
    fun `a playing or loading song pauses`() {
        assertEquals(listOf("pause"), callsFor(playWhenReady = true, state = Player.STATE_READY))
        assertEquals(listOf("pause"), callsFor(playWhenReady = true, state = Player.STATE_BUFFERING))
    }

    @Test
    fun `a paused song plays`() {
        assertEquals(listOf("play"), callsFor(playWhenReady = false, state = Player.STATE_READY))
    }

    @Test
    fun `one tap starts again after an error or the end`() {
        assertEquals(listOf("prepare", "play"), callsFor(playWhenReady = true, state = Player.STATE_IDLE))
        assertEquals(listOf("seekToDefaultPosition", "play"), callsFor(playWhenReady = true, state = Player.STATE_ENDED))
    }
}
