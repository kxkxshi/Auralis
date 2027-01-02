/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.lyrics

import android.content.Context
import com.pradeep.auralis.lrclib.LrcLib
import com.pradeep.auralis.constants.EnableLrcLibKey
import com.pradeep.auralis.utils.dataStore
import com.pradeep.auralis.utils.get

object LrcLibLyricsProvider : LyricsProvider {
    override val name = "LrcLib"

    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableLrcLibKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String> = LrcLib.getLyrics(title, artist, duration)

    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (String) -> Unit,
    ) {
        LrcLib.getAllLyrics(title, artist, duration, null, callback)
    }
}

/** Comes last, so that plain lyrics never win against synced ones from someone else. */
object LrcLibPlainLyricsProvider : LyricsProvider {
    override val name = LrcLibLyricsProvider.name

    override fun isEnabled(context: Context): Boolean = LrcLibLyricsProvider.isEnabled(context)

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String> = LrcLib.getPlainLyrics(title, artist, duration)

    /** The list to choose from already has these from [LrcLibLyricsProvider]. */
    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (String) -> Unit,
    ) = Unit
}
