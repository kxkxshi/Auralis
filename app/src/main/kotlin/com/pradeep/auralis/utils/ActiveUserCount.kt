package com.pradeep.auralis.utils

import android.content.Context
import com.pradeep.auralis.constants.AnonymousUserCountKey
import com.pradeep.auralis.together.TogetherOnlineEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID

/** Tells the server once a day that a phone uses the app, with a random id and nothing else. */
object ActiveUserCount {
    private const val CONNECT_TIMEOUT_MS = 15_000

    // Waking the server can take about a minute.
    private const val READ_TIMEOUT_MS = 75_000

    private val mutex = Mutex()

    /** Does nothing when today is already counted. When it fails, the next opening of the app tries again. */
    suspend fun report(context: Context) = mutex.withLock {
        // Not in the settings, because a backup would copy the id to other phones.
        val file = File(context.noBackupFilesDir, "active_user_count")
        val isEnabled = context.dataStore.data.first()[AnonymousUserCountKey] ?: true
        try {
            runInterruptible(Dispatchers.IO) {
                if (isEnabled) reportOnce(file, LocalDate.now(), ::send) else file.delete()
            }
        } catch (_: IOException) {
            // Offline, or the server is unavailable.
        }
    }

    /** The [file] holds the id and the last day that was counted. */
    internal fun reportOnce(file: File, today: LocalDate, send: (id: String) -> Unit) {
        val saved = if (file.exists()) file.readLines() else emptyList()
        if (saved.getOrNull(1) == today.toString()) return
        val id = saved.firstOrNull()?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        // Saved first, so that a retry after a lost answer doesn't count as another phone.
        file.writeText("$id\n${saved.getOrElse(1) { "" }}")
        send(id)
        file.writeText("$id\n$today")
    }

    private fun send(id: String) {
        val connection =
            URL("${TogetherOnlineEndpoint.HTTP_URL}/v1/active").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write("""{"id":"$id"}""".toByteArray()) }
            if (connection.responseCode != HttpURLConnection.HTTP_NO_CONTENT) {
                throw IOException("The count was not accepted: ${connection.responseCode}")
            }
        } finally {
            connection.disconnect()
        }
    }
}
