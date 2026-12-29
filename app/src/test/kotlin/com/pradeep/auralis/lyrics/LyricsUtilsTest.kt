package com.pradeep.auralis.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsUtilsTest {
    @Test
    fun `lyrics with a time for their lines are synced`() {
        assertTrue(LyricsUtils.isLrc("[ti:A song]\n[ar:Someone]\n[00:12.34]First line"))
        assertTrue(LyricsUtils.isLrc("[00:12.345][01:12.345]Chorus"))
    }

    @Test
    fun `plain lyrics that start with a section name are not synced`() {
        assertFalse(LyricsUtils.isLrc("[Verse 1]\nFirst line\n\n[Chorus]\nSecond line"))
        assertFalse(LyricsUtils.isLrc("First line"))
        assertFalse(LyricsUtils.isLrc(""))
    }
}
