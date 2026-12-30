package com.pradeep.auralis.viewmodels

import com.pradeep.auralis.ui.screens.OptionStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsPeriodTest {
    @Test
    fun `a running period has no end`() {
        assertEquals(Long.MAX_VALUE, endOfPeriod(OptionStats.WEEKS, 0))
        assertEquals(Long.MAX_VALUE, endOfPeriod(OptionStats.CONTINUOUS, 3))
    }

    @Test
    fun `an earlier period ends before now`() {
        assertTrue(endOfPeriod(OptionStats.MONTHS, 1) <= System.currentTimeMillis() + 86_400_000)
    }
}
