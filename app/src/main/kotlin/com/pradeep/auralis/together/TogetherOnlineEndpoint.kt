/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.together

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences

object TogetherOnlineEndpoint {
    const val HTTP_URL = "https://auralis-together.onrender.com"

    /** The same server under the address that people see in shared links. */
    const val WEBSITE_URL = "https://auralisplay.me"

    @Suppress("UNUSED_PARAMETER")
    fun baseUrlOrNull(
        dataStore: DataStore<Preferences>,
    ): String {
        return HTTP_URL
    }

    fun onlineWebSocketUrlOrNull(
        rawWsUrl: String,
        baseUrl: String,
    ): String? {
        // Read the exact WebSocket URL the Node server gave us (which includes the correct path!)
        val trimmed = rawWsUrl.trim()
        if (trimmed.isNotBlank() && (trimmed.startsWith("ws://") || trimmed.startsWith("wss://"))) {
            return trimmed
        }

        // Safety fallback just in case
        return "wss://auralis-together.onrender.com/v1/together/ws"
    }
}

/**
 * The addresses to try for [url], best first. An encrypted address never falls back to an unencrypted one,
 * because that would send the session's key where everyone on the network can read it.
 */
internal fun webSocketUrlsToTry(url: String): List<String> {
    val trimmed = url.trim()
    return if (trimmed.startsWith("ws://")) listOf(trimmed, "wss://" + trimmed.removePrefix("ws://")) else listOf(trimmed)
}
