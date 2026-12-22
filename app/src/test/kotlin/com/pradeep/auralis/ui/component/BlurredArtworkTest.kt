package com.pradeep.auralis.ui.component

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BlurredArtworkTest {
    @Test
    fun `an even picture stays the same`() {
        val picture = IntArray(12) { 0xFF336699.toInt() }

        assertArrayEquals(picture, boxBlurAndTranspose(picture, width = 4, height = 3, radius = 2))
    }

    @Test
    fun `a bright pixel spreads along its row, which becomes a column`() {
        val black = 0xFF000000.toInt()
        val picture = IntArray(15) { black }.also { it[5 + 2] = 0xFF5A5A5A.toInt() }

        val blurred = boxBlurAndTranspose(picture, width = 5, height = 3, radius = 1)

        val spread = 0xFF1E1E1E.toInt()
        // Now 3 wide and 5 tall. The bright row is the middle column.
        assertEquals(listOf(black, spread, spread, spread, black), (0 until 5).map { blurred[it * 3 + 1] })
        assertEquals(listOf(black, black, black, black, black), (0 until 5).map { blurred[it * 3] })
    }
}
