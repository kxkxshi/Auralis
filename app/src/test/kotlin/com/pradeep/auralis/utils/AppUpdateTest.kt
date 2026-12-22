package com.pradeep.auralis.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppUpdateTest {
    private val update = AppUpdate(versionCode = 3, versionName = "1.2", downloadUrl = "https://example.com")

    @Test
    fun offersOnlyNewerVersions() {
        assertTrue(update.shouldOffer(installedVersionCode = 2, skippedVersionCode = 0))
        assertFalse(update.shouldOffer(installedVersionCode = 3, skippedVersionCode = 0))
        assertFalse(update.shouldOffer(installedVersionCode = 4, skippedVersionCode = 0))
    }

    @Test
    fun skippedVersionStaysHiddenUntilTheNextRelease() {
        assertFalse(update.shouldOffer(installedVersionCode = 2, skippedVersionCode = 3))
        assertTrue(update.copy(versionCode = 4).shouldOffer(installedVersionCode = 2, skippedVersionCode = 3))
    }

    @Test
    fun requiresHttpsDownloadLink() {
        assertFalse(update.copy(downloadUrl = "").shouldOffer(2, 0))
        assertFalse(update.copy(downloadUrl = "http://example.com").shouldOffer(2, 0))
    }

    @Test
    fun parsesFileAndRejectsMalformedContent() {
        val text = """{"versionCode":3,"versionName":"1.2","downloadUrl":"https://example.com","extra":1}"""
        assertEquals(update, AppUpdate.parse(text))
        assertNull(AppUpdate.parse("404: Not Found"))
    }

    @Test
    fun repositoryUpdateFileIsValid() {
        // Unit tests run with the app module as the working directory.
        assertNotNull(AppUpdate.parse(File("../update.json").readText()))
    }
}
