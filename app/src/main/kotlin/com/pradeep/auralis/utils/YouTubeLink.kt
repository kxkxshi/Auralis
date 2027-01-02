package com.pradeep.auralis.utils

/** What a link to YouTube or YouTube Music opens. */
sealed interface YouTubeLink {
    data class Video(val id: String, val playlistId: String?) : YouTubeLink
    data class Playlist(val id: String) : YouTubeLink
    data class Album(val id: String) : YouTubeLink
    data class Artist(val id: String) : YouTubeLink
    data class Search(val query: String) : YouTubeLink

    companion object {
        /** Returns null when the app has no screen for the link. */
        fun parse(host: String?, path: List<String>, parameter: (String) -> String?): YouTubeLink? {
            val playlistId = parameter("list")?.ifBlank { null }
            fun video(id: String?) = id?.ifBlank { null }?.let { Video(it, playlistId) }

            val last = path.lastOrNull()?.ifBlank { null }
            return when {
                host.equals("youtu.be", ignoreCase = true) -> video(path.firstOrNull())
                else -> when (path.firstOrNull()) {
                    "watch" -> video(parameter("v"))
                    "v", "embed", "shorts", "live" ->
                        // Players for a whole playlist have this in place of a video.
                        if (path.getOrNull(1) == "videoseries") playlistId?.let(::Playlist) else video(path.getOrNull(1))
                    "playlist" -> playlistId?.let(::Playlist)
                    "search" -> (parameter("q") ?: parameter("search_query"))?.ifBlank { null }?.let(::Search)
                    // A tab of the channel, such as "videos", can come after the id.
                    "channel" -> path.getOrNull(1)?.ifBlank { null }?.let(::Artist)
                    // These hold a name instead of an id, so the search has to find the artist.
                    "c", "user" -> path.getOrNull(1)?.ifBlank { null }?.let(::Search)
                    "browse" -> last?.takeIf { path.size > 1 }?.let {
                        when {
                            it.startsWith("VL") -> Playlist(it.removePrefix("VL"))
                            it.startsWith("UC") || it.startsWith("MPLAUC") -> Artist(it.removePrefix("MPLA"))
                            it.startsWith("MPREb_") -> Album(it)
                            else -> null
                        }
                    }
                    else -> path.firstOrNull()?.takeIf { it.startsWith("@") && it.length > 1 }?.let { Search(it.drop(1)) }
                }
            }
        }
    }
}
