/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis.extensions

import androidx.sqlite.db.SimpleSQLiteQuery
import java.net.InetSocketAddress
import java.net.InetSocketAddress.createUnresolved

inline fun <reified T : Enum<T>> String?.toEnum(defaultValue: T): T =
    if (this == null) {
        defaultValue
    } else {
        try {
            enumValueOf(this)
        } catch (e: IllegalArgumentException) {
            defaultValue
        }
    }

fun String.toSQLiteQuery(): SimpleSQLiteQuery = SimpleSQLiteQuery(this)

/** The codecs in a MIME type such as `audio/webm; codecs="opus"`, or an empty text when it names none. */
fun String.codecsOfMimeType(): String = substringAfter("codecs=", "").trim().removeSurrounding("\"")

/** Reads "host:port", also with a scheme in front or a slash at the end, as in "http://host:port/". */
fun String.toInetSocketAddress(): InetSocketAddress {
    val address = trim().substringAfter("://").trimEnd('/')
    return createUnresolved(address.substringBeforeLast(':'), address.substringAfterLast(':').toInt())
}
