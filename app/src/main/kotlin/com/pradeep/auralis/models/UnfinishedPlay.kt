package com.pradeep.auralis.models

import com.pradeep.auralis.db.entities.Event
import java.io.Serializable
import java.time.LocalDateTime

/** The play that is still going on. It goes into the history at the next start when Android ends the app first. */
data class UnfinishedPlay(
    val songId: String,
    val playTime: Long,
    val timestamp: LocalDateTime,
) : Serializable {
    fun toEvent() = Event(songId = songId, timestamp = timestamp, playTime = playTime)

    companion object {
        private const val serialVersionUID = 1L
    }
}
