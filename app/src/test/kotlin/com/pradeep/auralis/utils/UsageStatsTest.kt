package com.pradeep.auralis.utils

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageStatsTest {
    private val minute = 60_000L

    @Test
    fun checksInAtOnceAndThenEveryFiveMinutes() {
        val plan = CheckInPlan()
        assertTrue(plan.isDue(0, isEarly = false))
        plan.onCheckedIn(0, answer = null)
        assertFalse(plan.isDue(5 * minute - 1, isEarly = false))
        assertTrue(plan.isDue(5 * minute, isEarly = false))
    }

    @Test
    fun theServerSetsThePaceWithinLimits() {
        val plan = CheckInPlan()
        plan.onCheckedIn(0, """{"nextCheckInSeconds":1200,"more":1}""")
        assertFalse(plan.isDue(19 * minute, isEarly = false))
        assertTrue(plan.isDue(20 * minute, isEarly = false))
        plan.onCheckedIn(0, """{"nextCheckInSeconds":0}""")
        assertFalse(plan.isDue(minute - 1, isEarly = false))
        plan.onCheckedIn(0, """{"nextCheckInSeconds":999999999}""")
        assertTrue(plan.isDue(6 * 60 * minute, isEarly = false))
        plan.onCheckedIn(0, "not json")
        assertTrue(plan.isDue(5 * minute, isEarly = false))
    }

    @Test
    fun anEarlyCheckInWaitsAMinute() {
        val plan = CheckInPlan()
        plan.onCheckedIn(0, """{"nextCheckInSeconds":300}""")
        assertFalse(plan.isDue(minute - 1, isEarly = true))
        assertTrue(plan.isDue(minute, isEarly = true))
    }

    @Test
    fun reportHoldsTheNameOnlyWhenItWasGiven() {
        assertEquals(
            """{"id":"abc","listenedSeconds":61,"version":"1.2"}""",
            UsageState(id = "abc", listenedMs = 61_900).toReport("1.2", name = ""),
        )
        assertEquals(
            """{"id":"abc","listenedSeconds":61,"version":"1.2","name":"Asha \"A\""}""",
            UsageState(id = "abc", listenedMs = 61_900).toReport("1.2", name = "Asha \"A\""),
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
