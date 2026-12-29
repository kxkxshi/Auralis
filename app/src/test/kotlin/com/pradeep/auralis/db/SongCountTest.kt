package com.pradeep.auralis.db

import com.pradeep.auralis.db.entities.songCountOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongCountTest {
    @Test
    fun `counts are read with any thousands separator`() {
        for (text in listOf("1234 songs", "1,234 songs", "1.234 Titel", "1\u00A0234 titres", "1\u202F234 titres")) {
            assertEquals(text, 1234, songCountOf(text))
        }
        assertEquals(1_234_567, songCountOf("1,234,567 songs"))
        assertEquals(57, songCountOf("57 songs"))
    }

    @Test
    fun `a text without a number has no count`() {
        assertNull(songCountOf("No songs"))
        assertNull(songCountOf(null))
    }
}
