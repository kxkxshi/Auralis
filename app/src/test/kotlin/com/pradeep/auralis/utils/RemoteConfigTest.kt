package com.pradeep.auralis.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RemoteConfigTest {
    @Test
    fun readsTheServersAnswer() {
        val config = RemoteConfig.parse(
            """{"announcement":{"id":"5","text":"Hi 🎉","expiresAtMs":100},"disabledFeatures":["lyrics","new"],"extra":1}""",
        )!!
        assertFalse(config.isOn(RemoteFeature.OnlineLyrics))
        assertTrue(config.isOn(RemoteFeature.ListenTogether))
        assertEquals("Hi 🎉", config.announcement?.text)
        assertEquals(RemoteConfig(), RemoteConfig.parse("""{"announcement":null,"disabledFeatures":[]}"""))
        assertNull(RemoteConfig.parse("Not found"))
    }

    @Test
    fun showsAnAnnouncementOnceAndNotAfterItRunsOut() {
        val config = RemoteConfig(RemoteConfig.Announcement(id = "5", text = "Hi", expiresAtMs = 100))
        assertNotNull(config.announcementFor(seenId = "4", nowMs = 99))
        assertNull(config.announcementFor(seenId = "5", nowMs = 99))
        assertNull(config.announcementFor(seenId = "4", nowMs = 100))
    }

    @Test
    fun serverKnowsTheSameFeatures() {
        // Unit tests run with the app module as the working directory.
        val server = File("../server/config.js").readText()
        val ids = Regex("""\{ id: "(\w+)", name:""").findAll(server).map { it.groupValues[1] }.toSet()
        assertEquals(RemoteFeature.entries.map { it.id }.toSet(), ids)
    }
}
