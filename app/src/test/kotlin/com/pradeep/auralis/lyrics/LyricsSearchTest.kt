package com.pradeep.auralis.lyrics

import com.pradeep.auralis.db.entities.LyricsEntity.Companion.LYRICS_NOT_FOUND
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class LyricsSearchTest {
    @Test
    fun `searching without internet fails instead of finding nothing`() {
        var searched = false
        assertThrows(LyricsOfflineException::class.java) {
            runBlocking {
                searchLyricsOnline(isConnected = { false }) {
                    searched = true
                    LYRICS_NOT_FOUND
                }
            }
        }
        assertFalse(searched)
    }

    @Test
    fun `lyrics found online are returned`() {
        val lyrics = runBlocking { searchLyricsOnline(isConnected = { true }) { "First line" } }
        assertEquals("First line", lyrics)
    }

    @Test
    fun `a song without lyrics is still not found when online`() {
        val lyrics = runBlocking { searchLyricsOnline(isConnected = { true }) { LYRICS_NOT_FOUND } }
        assertEquals(LYRICS_NOT_FOUND, lyrics)
    }

    @Test
    fun `losing the internet during the search is not the same as finding nothing`() {
        var connected = true
        assertThrows(LyricsOfflineException::class.java) {
            runBlocking {
                searchLyricsOnline(isConnected = { connected }) {
                    connected = false
                    LYRICS_NOT_FOUND
                }
            }
        }
    }

    @Test
    fun `lyrics found just before the internet drops are kept`() {
        var connected = true
        val lyrics = runBlocking {
            searchLyricsOnline(isConnected = { connected }) {
                connected = false
                "First line"
            }
        }
        assertEquals("First line", lyrics)
    }
}
