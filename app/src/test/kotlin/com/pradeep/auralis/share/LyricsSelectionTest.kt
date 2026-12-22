package com.pradeep.auralis.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsSelectionTest {
    @Test
    fun `timed lyrics lose their timings and blank lines`() {
        val raw = "[00:01.00]First line\n[00:02.50]\n[00:04.10]Second line"
        assertEquals(listOf("First line", "Second line"), LyricsSelection.lines(raw))
    }

    @Test
    fun `plain lyrics that start with a section name are kept`() {
        assertEquals(listOf("[Verse 1]", "First line"), LyricsSelection.lines("[Verse 1]\n\n First line "))
    }

    @Test
    fun `missing lyrics give no lines`() {
        assertEquals(emptyList<String>(), LyricsSelection.lines(null))
        assertEquals(emptyList<String>(), LyricsSelection.lines("LYRICS_NOT_FOUND"))
    }

    @Test
    fun `a full selection refuses another line but allows removing one`() {
        val full = (0 until LyricsSelection.MAX_LINES).toSet()
        assertNull(LyricsSelection.toggle(full, 9))
        assertEquals(full - 2, LyricsSelection.toggle(full, 2))
        assertEquals(setOf(3), LyricsSelection.toggle(emptySet(), 3))
    }

    @Test
    fun `repeated lines are matched in order`() {
        val lines = listOf("Hey", "Oh", "Hey", "Bye")
        assertEquals(setOf(0, 2, 3), LyricsSelection.indicesOf(lines, listOf("Hey", "Hey", "Bye")))
    }
}
