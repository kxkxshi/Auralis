/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.lyrics

import com.pradeep.auralis.db.entities.LyricsEntity
import com.pradeep.auralis.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import java.io.IOException

/** Thrown instead of returning "not found", because callers save that and would never search again. */
class LyricsOfflineException : IOException("No internet connection to search for lyrics")

/** Runs [search] only when [isConnected], so that being offline is never mistaken for "not found". */
internal suspend fun searchLyricsOnline(
    isConnected: () -> Boolean,
    search: suspend () -> String,
): String {
    if (!isConnected()) throw LyricsOfflineException()
    val lyrics = search()
    // The connection can drop during the search, and then every provider comes back empty.
    if (lyrics == LYRICS_NOT_FOUND && !isConnected()) throw LyricsOfflineException()
    return lyrics
}

/**
 * What the lyrics screen shows. Null means "still searching", so when no search can run
 * this gives a "not found" that is only shown and never saved.
 */
internal fun lyricsToShow(saved: LyricsEntity?, mediaId: String?, canSearch: Boolean): LyricsEntity? =
    saved ?: mediaId?.takeUnless { canSearch }?.let { LyricsEntity(it, LYRICS_NOT_FOUND) }
