package com.pradeep.auralis.utils

import androidx.media3.common.C
import com.pradeep.auralis.models.MediaMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ScrobbleManagerTest {
    private val song = MediaMetadata(id = "id", title = "Song", artists = emptyList(), duration = 200)
    private val scrobbles = AtomicInteger()
    private val job = Job()

    /** Scrobbles after 0.1 % of the song, which is 200 ms. */
    private val manager = ScrobbleManager(
        scope = CoroutineScope(Dispatchers.Default + job),
        scrobbleDelayPercent = 0.001f,
        onScrobble = { _, _ ->
            scrobbles.incrementAndGet()
            Result.success(Unit)
        },
    ).apply { useNowPlaying = false }

    @After
    fun stop() = job.cancel()

    @Test
    fun `a song is scrobbled once, however often it is paused later`() = runBlocking {
        manager.onPlayerStateChanged(isPlaying = true, song, duration = 200_000)
        delay(400)
        assertEquals(1, scrobbles.get())

        manager.onPlayerStateChanged(isPlaying = true, song)
        manager.onPlayerStateChanged(isPlaying = false, song)
        manager.onPlayerStateChanged(isPlaying = true, song)
        delay(400)
        assertEquals(1, scrobbles.get())
    }

    @Test
    fun `a song is scrobbled while the player doesn't know its length yet`() = runBlocking {
        manager.onSongStart(song, duration = C.TIME_UNSET)
        delay(400)
        assertEquals(1, scrobbles.get())
    }

    @Test
    fun `a song that is stopped early is not scrobbled`() = runBlocking {
        manager.onSongStart(song, duration = 200_000)
        manager.onSongStop()
        manager.onSongResume(song)
        delay(400)
        assertEquals(0, scrobbles.get())
    }
}
