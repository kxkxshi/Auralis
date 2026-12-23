package com.pradeep.auralis.utils

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class UsageStatsTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val morning = Instant.parse("2026-12-23T04:00:00Z").toEpochMilli()
    private val minute = 60_000L

    @Test
    fun reportsOnceADayWithoutListening() {
        assertTrue(UsageState().isReportDue(morning, india))
        val reported = UsageState(reportedAtMs = morning)
        assertFalse(reported.isReportDue(morning + 600 * minute, india))
        // Midnight in India is 18:30 UTC.
        assertTrue(reported.isReportDue(Instant.parse("2026-12-23T18:31:00Z").toEpochMilli(), india))
    }

    @Test
    fun reportsNewListeningTimeAtMostOnceAnHour() {
        val listened = UsageState(reportedAtMs = morning, reportedListenedMs = 5, listenedMs = 10)
        assertFalse(listened.isReportDue(morning + 59 * minute, india))
        assertTrue(listened.isReportDue(morning + 60 * minute, india))
        assertFalse(listened.copy(reportedListenedMs = 10).isReportDue(morning + 60 * minute, india))
    }

    @Test
    fun reportHoldsOnlyTheIdAndTheListeningTime() {
        assertEquals("""{"id":"abc","listenedSeconds":61}""", UsageState(id = "abc", listenedMs = 61_900).toReport())
    }

    @Test
    fun stateIsRestoredAndDamagedFilesStartOver() {
        val state = UsageState(listenedMs = 5)
        assertEquals(state, UsageStats.decode(Json.encodeToString(UsageState.serializer(), state)))
        assertNull(UsageStats.decode(""))
        assertNotEquals(UsageState().id, UsageState().id)
    }
}
