package com.pradeep.auralis.playback.queues

import com.pradeep.auralis.innertube.models.BrowseEndpoint
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.WatchEndpoint
import com.pradeep.auralis.innertube.models.isVideo
import com.pradeep.auralis.innertube.pages.NextResult

/** A radio with fewer originals than this asks YouTube Music for more songs. */
private const val MIN_ORIGINALS = 10
private const val MAX_EXTRA_PAGES = 2

private val REMIX_WORDS =
    Regex(
        "\\b(?:re-?mix(?:es|ed)?|mash-?ups?|bootleg|nightcore|jhankar|lo-?fi|" +
            "slowed|sped[ -]?up|speed(?:ed)?[ -]up|reverb|8d audio)\\b|[(\\[][^()\\[\\]]*\\b(?:flip|synthwave)\\s*[)\\]]|रीमिक्स|रिमिक्स",
        RegexOption.IGNORE_CASE,
    )

/** "Song (Club Mix)" or "Song - Club Mix", but not a song that is simply called "Mix". */
private val NAMED_MIX =
    Regex("(?:[(\\[]|\\s[-–]\\s)([^()\\[\\]]*?)\\bmix\\s*(?:[)\\]]|$)", RegexOption.IGNORE_CASE)

/** Mixes that are the original recording, such as "Original Mix" or "2019 Mix". */
private val ORIGINAL_MIX =
    Regex("\\b(?:original|album|single|radio|stereo|mono|atmos|\\d{4})\\b", RegexOption.IGNORE_CASE)

private val REMIX_ALBUM = Regex("\\bre-?mix(?:es|ed)?\\b", RegexOption.IGNORE_CASE)

internal fun isRemixTitle(title: String): Boolean =
    REMIX_WORDS.containsMatchIn(title) ||
        NAMED_MIX.findAll(title).any { !ORIGINAL_MIX.containsMatchIn(it.groupValues[1]) }

internal fun SongItem.isRemix(): Boolean =
    isRemixTitle(title) || album?.name?.let(REMIX_ALBUM::containsMatchIn) == true

/** Videos are never suggested. Remixes are, but only for a song that is a remix itself. */
private fun SongItem.suits(seedTitle: String?): Boolean =
    !isVideo && (seedTitle == null || isRemixTitle(seedTitle) || !isRemix())

/** Drops videos from suggested songs, and remixes unless they were suggested for a remix. */
internal fun List<SongItem>.suggestionsFor(seedTitle: String?): List<SongItem> = filter { it.suits(seedTitle) }

/** Drops the videos from a radio, except the one that is playing, unless it has nothing else. */
internal fun NextResult.withoutVideos(): NextResult {
    val current = currentIndex?.let(items::getOrNull)
    val kept = items.filter { it === current || !it.isVideo }
    if (kept.all { it === current }) return this
    return copy(items = kept, currentIndex = current?.let { song -> kept.indexOfFirst { it === song } })
}

/** True for a radio built from one song, false for playlists, albums and artist radios. */
internal fun WatchEndpoint.isSongRadio(): Boolean =
    videoId != null && (playlistId == null || playlistId.orEmpty().startsWith("RDAMVM"))

/** True for a playlist that YouTube Music makes up as it goes, such as the radio of an artist. */
internal fun WatchEndpoint.isRadio(): Boolean =
    listOf("RDAM", "RDEM", "RDAO").any { playlistId.orEmpty().startsWith(it) }

/**
 * Keeps the playing song and the originals of a song radio. When remixes and videos made up most of it,
 * fills it up from the related songs and then from the next pages. They stay only if there is nothing else.
 */
internal suspend fun NextResult.keepOriginals(
    seedTitle: String,
    queuedIds: Set<String> = emptySet(),
    loadRelated: suspend (BrowseEndpoint) -> List<SongItem>,
    loadNext: suspend (WatchEndpoint, String) -> NextResult?,
): NextResult {
    val current = currentIndex?.let(items::getOrNull)
    if (isRemixTitle(seedTitle) && items.none { it.isVideo && it.id != current?.id }) return this

    val songs = LinkedHashMap<String, SongItem>()
    fun add(candidates: List<SongItem>) =
        candidates.forEach { song ->
            if (song.id == current?.id || (song.id !in queuedIds && song.suits(seedTitle))) {
                songs.putIfAbsent(song.id, song)
            }
        }
    fun originals() = songs.size - if (current == null) 0 else 1

    add(items)
    if (originals() < MIN_ORIGINALS) {
        relatedEndpoint?.let { add(loadRelated(it)) }
    }

    var page = this
    var extraPages = 0
    while (originals() < MIN_ORIGINALS && extraPages < MAX_EXTRA_PAGES) {
        page = loadNext(page.endpoint, page.continuation ?: break) ?: break
        add(page.items)
        extraPages++
    }

    if (originals() == 0) return copy(continuation = page.continuation, endpoint = page.endpoint)
    val kept = songs.values.toList()
    return copy(
        items = kept,
        currentIndex = current?.let { song -> kept.indexOfFirst { it.id == song.id } },
        continuation = page.continuation,
        endpoint = page.endpoint,
    )
}
