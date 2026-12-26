package com.pradeep.auralis.utils

import androidx.compose.runtime.Immutable
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.playback.queues.isRemix
import com.pradeep.auralis.playback.queues.isRemixTitle
import com.pradeep.auralis.viewmodels.readCsvRecords
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.IOException
import java.io.InputStream
import java.text.Normalizer
import java.util.zip.ZipInputStream

@Immutable
data class ImportedTrack(val title: String, val artists: List<String>)

@Immutable
data class ImportedPlaylist(val name: String, val tracks: List<ImportedTrack>)

/**
 * Reads playlists from the files that people can get out of Spotify themselves: the "account data" that Spotify sends
 * on request, as a ZIP or one of the JSON files in it, or a CSV file from an export tool.
 */
object SpotifyFiles {
    private const val MAX_BYTES = 40L * 1024 * 1024

    /**
     * [likedSongsName] is for the songs in the library, which don't have a playlist in Spotify's file.
     * Throws an [IOException] when the file is too large. The list is empty when there are no playlists in it.
     */
    fun read(fileName: String, input: InputStream, likedSongsName: String): List<ImportedPlaylist> {
        val bytes = input.readUpTo(MAX_BYTES)
        val playlists =
            if (bytes.size > 1 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                readZip(bytes.inputStream(), likedSongsName)
            } else {
                readFile(fileName, bytes, likedSongsName)
            }
        return playlists.filter { it.tracks.isNotEmpty() }
    }

    private fun readZip(input: InputStream, likedSongsName: String): List<ImportedPlaylist> {
        var remaining = MAX_BYTES
        val playlists = mutableListOf<ImportedPlaylist>()
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.substringAfterLast('/')
                val isWanted =
                    name.endsWith(".csv", ignoreCase = true) || name.equals("YourLibrary.json", ignoreCase = true) ||
                        (name.startsWith("Playlist", ignoreCase = true) && name.endsWith(".json", ignoreCase = true))
                if (entry.isDirectory || !isWanted) continue
                val bytes = zip.readUpTo(remaining)
                remaining -= bytes.size
                playlists += readFile(name, bytes, likedSongsName)
            }
        }
        return playlists
    }

    private fun readFile(fileName: String, bytes: ByteArray, likedSongsName: String): List<ImportedPlaylist> {
        val text = bytes.decodeToString().trimStart('\uFEFF')
        return if (text.trimStart().startsWith("{")) {
            readJson(text, likedSongsName)
        } else {
            readCsv(text, name = fileName.substringBeforeLast('.').replace('_', ' ').trim())
        }
    }

    private fun readJson(text: String, likedSongsName: String): List<ImportedPlaylist> {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return emptyList()
        val playlists =
            root["playlists"].objects().map { playlist ->
                ImportedPlaylist(
                    name = playlist.text("name").ifBlank { "Spotify" },
                    // Podcast episodes and files from the phone have no "track".
                    tracks = playlist["items"].objects().mapNotNull { item ->
                        (item["track"] as? JsonObject)?.let { trackOf(it.text("trackName"), listOf(it.text("artistName"))) }
                    },
                )
            }
        val liked = root["tracks"].objects().mapNotNull { trackOf(it.text("track"), listOf(it.text("artist"))) }
        return playlists + ImportedPlaylist(likedSongsName, liked)
    }

    private fun readCsv(text: String, name: String): List<ImportedPlaylist> {
        val records = readCsvRecords(text.reader()).toList()
        val header = records.firstOrNull()?.map(::csvColumnName) ?: return emptyList()
        val title = header.indexOfFirst { it in CSV_TITLE_COLUMNS }
        val artist = header.indexOfFirst { it in CSV_ARTIST_COLUMNS }
        if (title < 0 || artist < 0) return emptyList()
        // Some tools put all playlists in one file.
        val playlist = header.indexOf("playlistname")
        return records
            .drop(1)
            .groupBy { it.getOrNull(playlist)?.trim().orEmpty().ifEmpty { name } }
            .map { (playlistName, rows) ->
                ImportedPlaylist(
                    name = playlistName,
                    tracks = rows.mapNotNull { trackOf(it.getOrNull(title).orEmpty(), it.getOrNull(artist).orEmpty().split(';', ',')) },
                )
            }
    }

    private fun trackOf(title: String, artists: List<String>): ImportedTrack? =
        title.trim().ifEmpty { null }?.let { ImportedTrack(it, artists.map(String::trim).filter(String::isNotEmpty)) }

    private fun JsonElement?.objects(): List<JsonObject> = (this as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun InputStream.readUpTo(maximum: Long): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = read(buffer)
            if (count < 0) return output.toByteArray()
            output.write(buffer, 0, count)
            if (output.size() > maximum) throw IOException("The file is too large")
        }
    }
}

internal val CSV_TITLE_COLUMNS = setOf("title", "tracktitle", "songtitle", "trackname", "songname")
internal val CSV_ARTIST_COLUMNS = setOf("artist", "artists", "artistname", "artistnames")

/** Column names without the details that differ between tools, such as "Artist Name(s)" and "artist_names". */
internal fun csvColumnName(value: String): String =
    value.trim().trimStart('\uFEFF').lowercase().replace("(s)", "s").replace(Regex("[ _-]"), "")

/** The song among search results that is this track, or null when none of them seems to be. */
internal fun ImportedTrack.bestMatch(results: List<SongItem>): SongItem? {
    val wantsRemix = isRemixTitle(title)
    val candidates = results.filter { wantsRemix || !it.isRemix() }
    val wantedTitle = comparable(title)
    val wantedArtists = artists.map(::comparable).filter(String::isNotEmpty)

    fun hasTitle(song: SongItem) = comparable(song.title).let { it == wantedTitle || isPart(it, wantedTitle) }
    fun hasArtist(song: SongItem) =
        song.artists.any { artist -> comparable(artist.name).let { name -> wantedArtists.any { it == name || isPart(it, name) } } }

    return candidates.firstOrNull { hasTitle(it) && hasArtist(it) }
        // Names can be written in another script, or name the composer instead of the singer.
        ?: candidates.firstOrNull()?.takeIf { hasTitle(it) || hasArtist(it) }
}

private fun isPart(one: String, other: String): Boolean =
    minOf(one.length, other.length) >= 4 && (one in other || other in one)

/** Leaves out accents, punctuation and additions like "(feat. Someone)" or " - Remastered 2011". */
private fun comparable(text: String): String {
    val main = text.replace(Regex("[(\\[].*?[)\\]]"), " ").substringBefore(" - ").ifBlank { text }
    return Normalizer.normalize(main, Normalizer.Form.NFKD).lowercase().filter(Char::isLetterOrDigit)
}
