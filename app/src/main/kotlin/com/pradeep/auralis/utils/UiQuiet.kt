package com.pradeep.auralis.utils

import android.os.SystemClock
import android.view.MotionEvent
import kotlinx.coroutines.delay

/**
 * Knows when the person last touched the screen, so work that would take longer than a frame can
 * wait for a moment when nothing is moving.
 */
object UiQuiet {
    private var lastTouch = 0L
    private var isTouching = false

    fun onTouch(event: MotionEvent) {
        lastTouch = SystemClock.uptimeMillis()
        isTouching = event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL
    }

    /** Suspends for at least [forMs], and until the screen hasn't been touched for that long. */
    suspend fun awaitQuiet(forMs: Long = 900L) {
        delay(forMs)
        while (true) {
            val quietFor = if (isTouching) 0L else SystemClock.uptimeMillis() - lastTouch
            if (quietFor >= forMs) return
            delay(forMs - quietFor)
        }
    }
}
