/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.utils

import com.pradeep.auralis.models.MediaMetadata
import com.pradeep.auralis.lastfm.LastFM
import kotlinx.coroutines.*
import timber.log.Timber
import kotlin.math.min

class ScrobbleManager(
    private val scope: CoroutineScope,
    var minSongDuration: Int = 30,
    var scrobbleDelayPercent: Float = 0.5f,
    var scrobbleDelaySeconds: Int = 180,
    private val onScrobble: suspend (MediaMetadata, startedAt: Long) -> Result<Unit> = ::scrobbleToLastFM,
) {
    private var scrobbleJob: Job? = null
    private var scrobbleRemainingMillis: Long = 0L
    private var scrobbleTimerStartedAt: Long = 0L
    private var songStartedAt: Long = 0L
    private var songStarted = false
    var useNowPlaying = true

    fun destroy() {
        scrobbleJob?.cancel()
        scrobbleRemainingMillis = 0L
        scrobbleTimerStartedAt = 0L
        songStartedAt = 0L
        songStarted = false
    }

    fun onSongStart(metadata: MediaMetadata?, duration: Long? = null) {
        if (metadata == null) return
        songStartedAt = System.currentTimeMillis() / 1000
        songStarted = true
        startScrobbleTimer(metadata, duration)
        if (useNowPlaying) {
            updateNowPlaying(metadata)
        }
    }

    fun onSongResume(metadata: MediaMetadata) {
        resumeScrobbleTimer(metadata)
    }

    fun onSongPause() {
        pauseScrobbleTimer()
    }

    fun onSongStop() {
        stopScrobbleTimer()
        songStarted = false
    }

    private fun startScrobbleTimer(metadata: MediaMetadata, duration: Long? = null) {
        scrobbleJob?.cancel()
        scrobbleRemainingMillis = 0L
        scrobbleTimerStartedAt = 0L
        // The player doesn't know the length of a song that is still loading.
        val duration = duration?.takeIf { it > 0 }?.toInt()?.div(1000) ?: metadata.duration

        if (duration <= minSongDuration) return

        val threshold = duration * 1000L * scrobbleDelayPercent
        scrobbleRemainingMillis = min(threshold.toLong(), scrobbleDelaySeconds * 1000L)

        if (scrobbleRemainingMillis <= 0) {
            scrobbleSong(metadata)
            return
        }
        runScrobbleTimer(metadata)
    }

    private fun pauseScrobbleTimer() {
        scrobbleJob?.cancel()
        if (scrobbleTimerStartedAt != 0L) {
            val elapsed = System.currentTimeMillis() - scrobbleTimerStartedAt
            scrobbleRemainingMillis -= elapsed
            if (scrobbleRemainingMillis < 0) scrobbleRemainingMillis = 0
            scrobbleTimerStartedAt = 0L
        }
    }

    private fun runScrobbleTimer(metadata: MediaMetadata) {
        scrobbleTimerStartedAt = System.currentTimeMillis()
        scrobbleJob = scope.launch {
            delay(scrobbleRemainingMillis)
            // Nothing is left to wait for, so that pausing and playing doesn't scrobble the song again.
            scrobbleRemainingMillis = 0L
            scrobbleTimerStartedAt = 0L
            scrobbleSong(metadata)
        }
    }

    private fun resumeScrobbleTimer(metadata: MediaMetadata) {
        val isRunning = scrobbleTimerStartedAt != 0L
        if (isRunning || scrobbleRemainingMillis <= 0) return
        runScrobbleTimer(metadata)
    }

    private fun stopScrobbleTimer() {
        scrobbleJob?.cancel()
        scrobbleJob = null
        scrobbleRemainingMillis = 0
        scrobbleTimerStartedAt = 0L
    }

    private fun scrobbleSong(metadata: MediaMetadata) {
        scope.launch {
            onScrobble(metadata, songStartedAt).onSuccess {
                Timber.tag("ScrobbleManager").d("Scrobbled: ${metadata.title}")
            }.onFailure { e ->
                Timber.tag("ScrobbleManager").e(e, "Failed to scrobble: ${metadata.title}")
            }
        }
    }

    private fun updateNowPlaying(metadata: MediaMetadata) {
        scope.launch {
            LastFM.updateNowPlaying(
                artist = metadata.artists.joinToString(", ") { artist -> artist.name },
                track = metadata.title,
                album = metadata.album?.title,
                duration = metadata.duration.takeIf { it > 0 }
            ).onSuccess {
                Timber.tag("ScrobbleManager").d("Updated now playing: ${metadata.title}")
            }.onFailure { e ->
                Timber.tag("ScrobbleManager").e(e, "Failed to update now playing: ${metadata.title}")
            }
        }
    }

    fun onPlayerStateChanged(isPlaying: Boolean, metadata: MediaMetadata?, duration: Long? = null) {
        if (metadata == null) return
        if (isPlaying) {
            if (!songStarted) {
                onSongStart(metadata, duration)
            } else {
                onSongResume(metadata)
            }
        } else {
            onSongPause()
        }
    }
}

private suspend fun scrobbleToLastFM(metadata: MediaMetadata, startedAt: Long): Result<Unit> =
    LastFM.scrobble(
        artist = metadata.artists.joinToString(", ") { artist -> artist.name },
        track = metadata.title,
        duration = metadata.duration.takeIf { it > 0 },
        timestamp = startedAt,
        album = metadata.album?.title,
    )
