package com.pradeep.auralis.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class PageOfTest {
    private val list = (1..5).toList()

    @Test
    fun `gives one page at a time`() {
        assertEquals(listOf(1, 2), list.pageOf(0, 2))
        assertEquals(listOf(5), list.pageOf(2, 2))
        assertEquals(emptyList<Int>(), list.pageOf(3, 2))
    }

    @Test
    fun `gives everything when there is no limit`() {
        assertEquals(list, list.pageOf(0, Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), list.pageOf(3, Int.MAX_VALUE))
    }
}
