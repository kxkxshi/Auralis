package com.pradeep.auralis.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class SleepTimerTest {
    private var pauses = 0
    private val player =
        Proxy.newProxyInstance(Player::class.java.classLoader, arrayOf(Player::class.java)) { _, method, _ ->
            if (method.name == "pause") pauses++
            null
        } as Player
    private val job = Job()
    private val timer = SleepTimer(CoroutineScope(Dispatchers.Default + job), player)

    @After
    fun stop() = job.cancel()

    @Test
    fun `a timer in minutes replaces the one for the end of the song`() {
        timer.start(-1)
        timer.start(30)
        assertFalse(timer.pauseWhenSongEnd)

        timer.onMediaItemTransition(MediaItem.EMPTY, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        assertEquals(0, pauses)
        assertTrue(timer.isActive)
    }

    @Test
    fun `the timer for the end of the song replaces the one in minutes`() {
        timer.start(30)
        timer.start(-1)
        assertEquals(-1L, timer.triggerTime)

        timer.onMediaItemTransition(MediaItem.EMPTY, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        assertEquals(1, pauses)
        assertFalse(timer.isActive)
    }

    @Test
    fun `the timer for the end of the song waits when you skip`() {
        timer.start(-1)
        timer.onMediaItemTransition(MediaItem.EMPTY, Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
        timer.onMediaItemTransition(MediaItem.EMPTY, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        assertEquals(0, pauses)

        timer.onMediaItemTransition(MediaItem.EMPTY, Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
        assertEquals(1, pauses)
    }
}
