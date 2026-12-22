package com.pradeep.auralis.share

import com.pradeep.auralis.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import com.pradeep.auralis.lyrics.LyricsUtils

/** Which lyric lines go on a share card. */
object LyricsSelection {
    const val MAX_LINES = 5

    /** The lines of [raw] lyrics in any stored format, without timings or blank lines. */
    fun lines(raw: String?): List<String> {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty() || text == LYRICS_NOT_FOUND) return emptyList()
        val timed = when {
            LyricsUtils.isTtml(text) -> return clean(LyricsUtils.parseTtml(text).map { it.text })
            text.startsWith("[") -> LyricsUtils.parseLyrics(text).map { it.text }
            else -> emptyList()
        }
        // Plain lyrics can also start with "[", for example "[Verse 1]".
        return clean(timed.ifEmpty { text.lines() })
    }

    private fun clean(lines: List<String>) = lines.map { it.trim() }.filter { it.isNotEmpty() }

    /** Adds or removes a line. Returns null when the selection is already full. */
    fun toggle(selected: Set<Int>, index: Int): Set<Int>? = when {
        index in selected -> selected - index
        selected.size >= MAX_LINES -> null
        else -> selected + index
    }

    /** Finds [wanted] in [lines], in order, so a repeated chorus still matches one line each. */
    fun indicesOf(lines: List<String>, wanted: List<String>): Set<Int> {
        val found = linkedSetOf<Int>()
        var from = 0
        for (line in wanted) {
            val index = (from until lines.size).firstOrNull { lines[it] == line.trim() } ?: continue
            found += index
            from = index + 1
        }
        return found
    }
}
