/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.extensions

import java.text.Collator
import java.util.Locale
import com.pradeep.auralis.db.entities.Song
import com.pradeep.auralis.db.entities.Album

fun <T> List<T>.reversed(reversed: Boolean) = if (reversed) asReversed() else this

private fun textCollator() = Collator.getInstance(Locale.getDefault()).apply { strength = Collator.PRIMARY }

/** Sorts the way people expect, so without putting "abc" after "Z". */
fun <T> List<T>.sortedByText(text: (T) -> String): List<T> = sortedWith(compareBy(textCollator(), text))

/** Sorts by artist, and keeps the songs of an album together within an artist. */
fun <T> List<T>.sortedByArtist(song: (T) -> Song): List<T> {
    val collator = textCollator()
    return sortedWith(
        compareBy<T, String>(collator) { item -> song(item).artists.joinToString("") { it.name } }
            .thenBy(collator) { item -> song(item).album?.title.orEmpty() },
    )
}

fun <T> MutableList<T>.move(
    fromIndex: Int,
    toIndex: Int,
): MutableList<T> {
    add(toIndex, removeAt(fromIndex))
    return this
}

fun <T : Any> List<T>.mergeNearbyElements(
    key: (T) -> Any = { it },
    merge: (first: T, second: T) -> T = { first, _ -> first },
): List<T> {
    if (isEmpty()) return emptyList()

    val mergedList = mutableListOf<T>()
    var currentItem = this[0]

    for (i in 1 until size) {
        val nextItem = this[i]
        if (key(currentItem) == key(nextItem)) {
            currentItem = merge(currentItem, nextItem)
        } else {
            mergedList.add(currentItem)
            currentItem = nextItem
        }
    }
    mergedList.add(currentItem)

    return mergedList
}

// Extension function to filter explicit content for local Song entities
fun List<Song>.filterExplicit(enabled: Boolean = true) =
    if (enabled) {
        filter { !it.song.explicit }
    } else {
        this
    }

// Extension function to filter explicit content for local Album entities
fun List<Album>.filterExplicitAlbums(enabled: Boolean = true) =
    if (enabled) {
        filter { !it.album.explicit }
    } else {
        this
    }

// No-op for local songs: local Song entities do not contain video metadata to filter reliably
fun List<Song>.filterVideo(enabled: Boolean = true) = this
