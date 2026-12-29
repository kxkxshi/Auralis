package com.pradeep.auralis.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun `only a higher version is newer`() {
        assertTrue(isNewerVersion("1.4", "1.3"))
        assertTrue(isNewerVersion("1.10", "1.9"))
        assertTrue(isNewerVersion("1.3.1", "1.3"))
        assertTrue(isNewerVersion("2.0", "1.9.9"))
    }

    @Test
    fun `the installed version and older ones are not newer`() {
        assertFalse(isNewerVersion("1.3", "1.3"))
        assertFalse(isNewerVersion("1.3", "1.3.0"))
        assertFalse(isNewerVersion("1.2", "1.3"))
        assertFalse(isNewerVersion("1.3", "1.4-debug"))
    }
}
