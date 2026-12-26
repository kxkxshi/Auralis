package com.pradeep.auralis.models

import com.pradeep.auralis.innertube.models.Artist
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.utils.RemoteConfig

/** What the admin page puts on everyone's home screen. */
data class HomeHighlights(
    val songOfDay: SongItem? = null,
    val picks: List<SongItem> = emptyList(),
) {
    constructor(songOfDay: RemoteConfig.SongOfDay?, picks: List<RemoteConfig.Pick>) : this(
        songOfDay = songOfDay?.let { songOf(it.id, it.title, it.artist) },
        picks = picks.distinctBy { it.id }.map { songOf(it.id, it.title, it.artist) },
    )

    val songIds: List<String>
        get() = (listOfNotNull(songOfDay) + picks).map { it.id }.distinct()

    /** Uses [songs] where they are known. A song that YouTube doesn't return stays as it was. */
    fun withDetails(songs: List<SongItem>): HomeHighlights {
        val byId = songs.associateBy { it.id }
        return HomeHighlights(
            songOfDay = songOfDay?.let { byId[it.id] ?: it },
            picks = picks.map { byId[it.id] ?: it },
        )
    }

    private companion object {
        fun songOf(id: String, title: String, artist: String) =
            SongItem(
                id = id,
                title = title.ifEmpty { "YouTube" },
                artists = if (artist.isEmpty()) emptyList() else listOf(Artist(name = artist, id = null)),
                thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
            )
    }
}
