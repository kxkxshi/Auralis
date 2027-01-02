package com.pradeep.auralis.db.entities

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistEntityTest {
    private val inAccount = setOf("PL1")

    @Test
    fun `a playlist removed on YouTube is missing`() {
        assertTrue(PlaylistEntity(id = "1", name = "Gone", browseId = "PL2").isMissingFromAccount(inAccount))
        assertFalse(PlaylistEntity(id = "1", name = "Saved", browseId = "PL1").isMissingFromAccount(inAccount))
    }

    @Test
    fun `playlists that only the app keeps are not missing`() {
        assertFalse(PlaylistEntity(id = "1", name = "Own").isMissingFromAccount(inAccount))
        assertFalse(PlaylistEntity(id = "1", name = "Synced", browseId = "PL2", isAutoSync = true).isMissingFromAccount(inAccount))
        assertFalse(PlaylistEntity(id = "1", name = "Imported", browseId = "PL2", isLocal = true).isMissingFromAccount(inAccount))
    }
}
