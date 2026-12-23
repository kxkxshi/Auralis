package com.pradeep.auralis.playback

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.Player
import com.pradeep.auralis.utils.UsageStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.minutes

/** Measures how long music really plays, without buffering and pauses, for the anonymous usage stats. */
class ListeningTimeListener(
    private val context: Context,
    private val scope: CoroutineScope,
) : Player.Listener {
    private var savedUntilMs = 0L
    private var saveJob: Job? = null

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        val wasPlaying = saveJob != null
        saveJob?.cancel()
        saveJob = null
        if (wasPlaying) save()
        if (isPlaying) {
            savedUntilMs = SystemClock.elapsedRealtime()
            // Saves while playing, so that little is lost when Android ends the app.
            saveJob = scope.launch {
                while (true) {
                    delay(1.minutes)
                    save()
                    UsageStats.checkIn(context)
                }
            }
        } else if (wasPlaying) {
            UsageStats.checkIn(context, isEarly = true)
        }
    }

    private fun save() {
        val now = SystemClock.elapsedRealtime()
        UsageStats.addListeningTime(context, now - savedUntilMs)
        savedUntilMs = now
    }
}
