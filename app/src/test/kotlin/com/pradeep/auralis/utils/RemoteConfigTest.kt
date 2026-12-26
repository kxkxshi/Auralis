package com.pradeep.auralis.utils

import com.pradeep.auralis.models.HomeHighlights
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
    fun readsSongsAndMaintenance() {
        val config = RemoteConfig.parse(
            """{"songOfDay":{"id":"a","title":"A","artist":"","note":"Hi","expiresAtMs":100},""" +
                """"picks":[{"id":"a","title":"A","artist":"X"},{"id":"b","title":"","artist":""}],""" +
                """"maintenance":{"text":"Back soon","expiresAtMs":100},"update":null,"requiredVersion":null}""",
        )!!
        assertEquals("Hi", config.songOfDayAt(99)?.note)
        assertNull(config.songOfDayAt(100))
        assertEquals("Back soon", config.maintenanceAt(99)?.text)
        assertNull(config.maintenanceAt(100))

        val highlights = HomeHighlights(config.songOfDay, config.picks)
        assertEquals(listOf("a", "b"), highlights.songIds)
        val detailed = highlights.withDetails(listOf(highlights.picks[0].copy(title = "Better")))
        assertEquals("Better", detailed.songOfDay?.title)
        assertEquals(listOf("Better", "YouTube"), detailed.picks.map { it.title })
    }

    private val latest = AppUpdate(versionCode = 5, versionName = "1.4", downloadUrl = "https://a", notes = "Normal")

    @Test
    fun updateCanBeRewordedDelayedOrHidden() {
        fun offer(settings: String) =
            RemoteConfig.parse("""{"update":{"versionCode":5,$settings}}""")!!.offerFor(latest, 4, nowMs = 50)
        assertEquals(UpdateOffer(latest, isRequired = false), RemoteConfig().offerFor(latest, 4, nowMs = 50))
        assertNull(RemoteConfig().offerFor(latest, 5, nowMs = 50))
        assertEquals("Special", offer(""""notes":"Special"""")?.update?.notes)
        assertEquals("Normal", offer(""""notes":"","showFromMs":50""")?.update?.notes)
        assertNull(offer(""""showFromMs":51"""))
        assertNull(offer(""""hidden":true"""))
    }

    @Test
    fun settingsForAnotherVersionDoNotCount() {
        val config = RemoteConfig(update = RemoteConfig.UpdateSettings(versionCode = 4, notes = "Old", hidden = true))
        assertEquals("Normal", config.offerFor(latest, 3, nowMs = 50)?.update?.notes)
    }

    @Test
    fun requiredUpdateShowsEvenWhenHidden() {
        val config = RemoteConfig(
            update = RemoteConfig.UpdateSettings(versionCode = 5, hidden = true),
            requiredVersion = RemoteConfig.RequiredVersion(versionCode = 4),
        )
        assertEquals(true, config.offerFor(latest, 3, nowMs = 50)?.isRequired)
        assertNull(config.offerFor(latest, 4, nowMs = 50))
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
