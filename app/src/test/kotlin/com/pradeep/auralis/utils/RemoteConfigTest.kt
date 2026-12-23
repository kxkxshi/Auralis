package com.pradeep.auralis.utils

import com.pradeep.auralis.ui.component.SeasonalEffectType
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
        assertEquals(RemoteConfig(), RemoteConfig.parse("""{"announcement":null,"disabledFeatures":[],"theme":null}"""))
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
    fun themeEndsByItself() {
        val config = RemoteConfig.parse(
            """{"theme":{"name":"Christmas","primary":"#E9C46A","secondary":"#C8102E","tertiary":"#2E8B57",""" +
                """"neutral":"#14532D","effect":"snow","expiresAtMs":100}}""",
        )!!
        assertEquals("Christmas", config.themeAt(99)?.name)
        assertNull(config.themeAt(100))
    }

    @Test
    fun serverKnowsTheSameFeaturesAndEffects() {
        // Unit tests run with the app module as the working directory.
        val server = File("../server/config.js").readText()
        fun idsIn(list: String) =
            Regex("""\{ id: "(\w+)", name:""")
                .findAll(server.substringAfter("const $list = [").substringBefore("];"))
                .map { it.groupValues[1] }
                .toSet()
        assertEquals(RemoteFeature.entries.map { it.id }.toSet(), idsIn("FEATURES"))
        assertEquals(SeasonalEffectType.entries.map { it.id }.toSet() + "none", idsIn("EFFECTS"))
    }
}
