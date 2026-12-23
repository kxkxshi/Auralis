package com.pradeep.auralis.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.LocalDate

class ActiveUserCountTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val today = LocalDate.of(2026, 12, 23)
    private val sent = mutableListOf<String>()

    @Test
    fun sendsTheSameIdOncePerDay() {
        val file = File(folder.root, "count")
        ActiveUserCount.reportOnce(file, today) { sent += it }
        ActiveUserCount.reportOnce(file, today) { sent += it }
        assertEquals(1, sent.size)
        ActiveUserCount.reportOnce(file, today.plusDays(1)) { sent += it }
        assertEquals(2, sent.size)
        assertEquals(1, sent.distinct().size)
    }

    @Test
    fun triesAgainWithTheSameIdAfterAFailure() {
        val file = File(folder.root, "count")
        assertThrows(IOException::class.java) {
            ActiveUserCount.reportOnce(file, today) {
                sent += it
                throw IOException("offline")
            }
        }
        ActiveUserCount.reportOnce(file, today) { sent += it }
        assertEquals(2, sent.size)
        assertEquals(1, sent.distinct().size)
    }
}
