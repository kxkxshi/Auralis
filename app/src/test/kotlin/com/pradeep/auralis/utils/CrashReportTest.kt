package com.pradeep.auralis.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashReportTest {
    private fun report(stack: String) =
        CrashReport(id = "id", version = "1.3", model = "Google Pixel 8", android = "16", stack = stack)

    @Test
    fun removesWebAndEmailAddresses() {
        val stack = CrashReport.cleanStack("IOException: https://example.com/a?key=1 failed for someone@example.com now")
        assertEquals("IOException: [link] failed for [email] now", stack)
    }

    @Test
    fun keepsTheStartOfEveryCause() {
        val frames = (1..80).joinToString("\n") { "\tat a.long.package.name.Class$it.method(File.kt:$it)" }
        val stack = CrashReport.cleanStack("First: a\n$frames\nCaused by: Second: b\n$frames\nCaused by: Third: c\n$frames\n")
        assertTrue(stack.startsWith("First: a\n\tat a.long"))
        assertTrue("Caused by: Second: b\n\tat " in stack)
        assertTrue("Caused by: Third: c\n\tat " in stack)
        assertFalse("Class40" in stack)
    }

    @Test
    fun alwaysFitsTheServersLimit() {
        assertTrue(report("ದೋಷ\n\"".repeat(1200)).toJson().toByteArray().size <= 7_500)
        assertTrue("\"stack\":\"short\"" in report("short").toJson())
    }
}
