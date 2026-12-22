package com.pradeep.auralis.share

import android.graphics.Bitmap
import com.pradeep.auralis.together.TogetherOnlineEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Puts a card online for an hour, because Snapchat only shows a picture with a link from a web page. */
object ShareCardServer {
    // Points at the same server as HTTP_URL. Snapchat prints this address on the snap.
    private const val PAGE_URL = "https://auralisplay.me"

    private const val CONNECT_TIMEOUT_MS = 15_000

    private val YOUTUBE_ID = Regex("[\\w-]{11}")

    // Waking the server can take about a minute.
    private const val READ_TIMEOUT_MS = 75_000

    suspend fun wake() {
        try {
            request("/health") { responseCode }
        } catch (_: IOException) {
            // The upload tries again and reports the problem.
        }
    }

    /** Uploads the [sticker] and returns the address of a page that shows it and opens the song. */
    suspend fun upload(sticker: Bitmap, songId: String): String {
        if (!YOUTUBE_ID.matches(songId)) throw IOException("Only YouTube songs have a page")
        val png = ByteArrayOutputStream().also { sticker.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val body = request("/v1/cards") {
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(png.size)
            setRequestProperty("Content-Type", "image/png")
            outputStream.use { it.write(png) }
            if (responseCode != HttpURLConnection.HTTP_CREATED) throw IOException("Card upload failed: $responseCode")
            inputStream.bufferedReader().use { it.readText() }
        }
        val cardId = try {
            JSONObject(body).getString("id")
        } catch (e: JSONException) {
            throw IOException("Card upload gave an unexpected answer", e)
        }
        return "$PAGE_URL/song/$songId/$cardId"
    }

    private suspend fun <T> request(path: String, block: HttpURLConnection.() -> T): T =
        runInterruptible(Dispatchers.IO) {
            val connection = URL(TogetherOnlineEndpoint.HTTP_URL + path).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.block()
            } finally {
                connection.disconnect()
            }
        }
}
