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
        assertTrue(UsageState().isReportDue(morning, india, "1.2"))
        val reported = UsageState(reportedAtMs = morning, reportedVersion = "1.2")
        assertFalse(reported.isReportDue(morning + 600 * minute, india, "1.2"))
        assertTrue(reported.isReportDue(morning + 600 * minute, india, "1.3"))
        // Midnight in India is 18:30 UTC.
        assertTrue(reported.isReportDue(Instant.parse("2026-12-23T18:31:00Z").toEpochMilli(), india, "1.2"))
    }

    @Test
    fun reportsNewListeningTimeAtMostOnceAnHour() {
        val listened = UsageState(reportedAtMs = morning, reportedListenedMs = 5, listenedMs = 10, reportedVersion = "1.2")
        assertFalse(listened.isReportDue(morning + 59 * minute, india, "1.2"))
        assertTrue(listened.isReportDue(morning + 60 * minute, india, "1.2"))
        assertFalse(listened.copy(reportedListenedMs = 10).isReportDue(morning + 60 * minute, india, "1.2"))
    }

    @Test
    fun reportHoldsOnlyTheIdTheListeningTimeAndTheVersion() {
        assertEquals(
            """{"id":"abc","listenedSeconds":61,"version":"1.2"}""",
            UsageState(id = "abc", listenedMs = 61_900).toReport("1.2"),
        )
    }

    @Test
    fun stateIsRestoredAndDamagedFilesStartOver() {
        val state = UsageState(listenedMs = 5)
        assertEquals(state, UsageStats.decode(Json.encodeToString(UsageState.serializer(), state)))
        assertNull(UsageStats.decode(""))
        assertNotEquals(UsageState().id, UsageState().id)
    }
}
