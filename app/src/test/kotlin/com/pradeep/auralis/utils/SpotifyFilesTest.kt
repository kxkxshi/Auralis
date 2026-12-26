package com.pradeep.auralis.utils

import com.pradeep.auralis.innertube.models.Artist
import com.pradeep.auralis.innertube.models.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SpotifyFilesTest {
    private val playlistJson =
        """{"playlists":[{"name":"Road trip","items":[
            {"track":{"trackName":"Yellow","artistName":"Coldplay","albumName":"Parachutes","trackUri":"spotify:track:1"},"episode":null,"localTrack":null},
            {"track":null,"episode":{"episodeName":"A podcast"},"localTrack":null}]},{"name":"Empty","items":[]}]}"""
    private val libraryJson = """{"tracks":[{"artist":"Arijit Singh","album":"Aashiqui 2","track":"Tum Hi Ho","uri":"x"}],"albums":[]}"""

    private fun read(name: String, bytes: ByteArray) = SpotifyFiles.read(name, bytes.inputStream(), likedSongsName = "Liked")

    @Test
    fun readsTheZipThatSpotifySends() {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for ((name, text) in listOf("Playlist1.json" to playlistJson, "YourLibrary.json" to libraryJson, "Userdata.json" to "{}")) {
                zip.putNextEntry(ZipEntry("Spotify Account Data/$name"))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
        assertEquals(
            listOf(
                ImportedPlaylist("Road trip", listOf(ImportedTrack("Yellow", listOf("Coldplay")))),
                ImportedPlaylist("Liked", listOf(ImportedTrack("Tum Hi Ho", listOf("Arijit Singh")))),
            ),
            read("my_spotify_data.zip", bytes.toByteArray()),
        )
    }

    @Test
    fun readsOneFileOfTheZip() {
        assertEquals(listOf("Road trip"), read("Playlist1.json", playlistJson.toByteArray()).map { it.name })
    }

    @Test
    fun readsCsvFilesFromExportTools() {
        val exportify =
            "\uFEFF\"Track URI\",\"Track Name\",\"Album Name\",\"Artist Name(s)\"\n\"spotify:1\",\"Hello, Goodbye\",\"1\",\"The Beatles;Someone\"\n"
        assertEquals(
            listOf(ImportedPlaylist("road trip", listOf(ImportedTrack("Hello, Goodbye", listOf("The Beatles", "Someone"))))),
            read("road_trip.csv", exportify.toByteArray()),
        )
        val several = "Track name,Artist name,Playlist name\nA,One,First\nB,Two,Second\nC,Three,First\n"
        assertEquals(mapOf("First" to 2, "Second" to 1), read("all.csv", several.toByteArray()).associate { it.name to it.tracks.size })
    }

    @Test
    fun findsNothingInOtherFiles() {
        for (text in listOf("", "{", "{}", "[1]", "hello,world")) assertTrue(text, read("x", text.toByteArray()).isEmpty())
    }

    @Test
    fun picksTheRightSong() {
        fun song(id: String, title: String, artist: String) =
            SongItem(id = id, title = title, artists = listOf(Artist(artist, null)), thumbnail = "")
        val track = ImportedTrack("Déjà Vu (feat. Jay-Z) - Remastered", listOf("Beyoncé"))
        fun match(vararg songs: SongItem) = track.bestMatch(songs.toList())?.id
        assertEquals("2", match(song("1", "Deja Vu", "Olivia Rodrigo"), song("2", "Deja Vu", "Beyonce")))
        assertEquals("2", match(song("1", "Deja Vu (Club Remix)", "Beyoncé"), song("2", "Déjà Vu", "Beyoncé")))
        assertEquals("1", match(song("1", "Déjà Vu", "ビヨンセ")))
        assertNull(match(song("1", "Another song", "Someone else")))
        assertNull(match())
    }
}
