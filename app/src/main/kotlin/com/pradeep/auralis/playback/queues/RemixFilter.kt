package com.pradeep.auralis.playback.queues

import com.pradeep.auralis.innertube.models.BrowseEndpoint
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.innertube.models.WatchEndpoint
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

/** Drops remixes from suggested songs, unless the song they were suggested for is a remix itself. */
internal fun List<SongItem>.withoutRemixes(seedTitle: String?): List<SongItem> =
    if (seedTitle == null || isRemixTitle(seedTitle)) this else filterNot { it.isRemix() }

/** True for a radio built from one song, false for playlists, albums and artist radios. */
internal fun WatchEndpoint.isSongRadio(): Boolean =
    videoId != null && (playlistId == null || playlistId.orEmpty().startsWith("RDAMVM"))

/**
 * Keeps the playing song and the originals of a song radio. When remixes made up most of it, fills it
 * up from the related songs and then from the next pages. Remixes stay only if there is nothing else.
 */
internal suspend fun NextResult.keepOriginals(
    seedTitle: String,
    queuedIds: Set<String> = emptySet(),
    loadRelated: suspend (BrowseEndpoint) -> List<SongItem>,
    loadNext: suspend (WatchEndpoint, String) -> NextResult?,
): NextResult {
    if (isRemixTitle(seedTitle)) return this

    val current = currentIndex?.let(items::getOrNull)
    val songs = LinkedHashMap<String, SongItem>()
    fun add(candidates: List<SongItem>) =
        candidates.forEach { song ->
            if (song.id == current?.id || (song.id !in queuedIds && !song.isRemix())) {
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
