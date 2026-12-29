package com.pradeep.auralis.constants

import com.pradeep.auralis.ui.screens.OptionStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class StatPeriodTest {
    private val now = LocalDateTime.of(2026, 12, 29, 21, 45)

    private fun millis(year: Int, month: Int) =
        LocalDateTime.of(year, month, 1, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun `a month starts at midnight on its first day`() {
        assertEquals(millis(2026, 12), statToPeriod(OptionStats.MONTHS, 0, now))
        assertEquals(millis(2026, 10), statToPeriod(OptionStats.MONTHS, 2, now))
    }

    @Test
    fun `a year starts at midnight on its first day`() {
        assertEquals(millis(2026, 1), statToPeriod(OptionStats.YEARS, 0, now))
        assertEquals(millis(2025, 1), statToPeriod(OptionStats.YEARS, 1, now))
    }

    @Test
    fun `an index left over from another option falls back to the first period`() {
        for (index in listOf(StatPeriod.entries.size, 40)) {
            assertTrue(statToPeriod(OptionStats.CONTINUOUS, index, now) > 0)
        }
    }
}
