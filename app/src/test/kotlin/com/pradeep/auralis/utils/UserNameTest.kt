package com.pradeep.auralis.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class UserNameTest {
    private fun shown(chosenThere: String?, userName: String?, model: String? = "Pixel 9") =
        togetherDisplayName(chosenThere, userName, model, appName = "Auralis")

    @Test
    fun `a name chosen in Listen Together wins`() = assertEquals("DJ", shown("DJ", "Maya"))

    @Test
    fun `clearing it goes back to the app's name for the user`() = assertEquals("Maya", shown(" ", "Maya"))

    @Test
    fun `without any name the phone's model is used`() {
        assertEquals("Pixel 9", shown(null, ""))
        assertEquals("Auralis", shown(null, null, model = null))
    }

    @Test
    fun `names are cleaned and cut`() {
        assertEquals("Maya Rao", cleanUserName("  Maya \n Rao "))
        assertEquals(MAX_USER_NAME_LENGTH, cleanUserName("x".repeat(40)).length)
        assertEquals("x".repeat(23), cleanUserName("x".repeat(23) + "🎵"))
    }
}
