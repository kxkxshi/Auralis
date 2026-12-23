package com.pradeep.auralis.utils

import android.content.Context
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.constants.AnonymousUsageStatsKey
import com.pradeep.auralis.together.TogetherOnlineEndpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** What a phone keeps to report its usage. The [id] is random and says nothing about the phone or its owner. */
@Serializable
internal data class UsageState(
    val id: String = UUID.randomUUID().toString(),
    val listenedMs: Long = 0,
    val reportedListenedMs: Long = 0,
    val reportedAtMs: Long = 0,
    val reportedVersion: String = "",
) {
    /** True once a day, after an update, and at most once an hour when there is new listening time. */
    fun isReportDue(nowMs: Long, zone: ZoneId, version: String): Boolean {
        if (version != reportedVersion) return true
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        if (Instant.ofEpochMilli(reportedAtMs).atZone(zone).toLocalDate() != today) return true
        return listenedMs > reportedListenedMs && nowMs - reportedAtMs !in 0 until MIN_INTERVAL_MS
    }

    fun toReport(version: String): String =
        """{"id":"$id","listenedSeconds":${listenedMs / 1000},"version":"$version"}"""

    private companion object {
        const val MIN_INTERVAL_MS = 60 * 60 * 1000L
    }
}

/** Tells the server that a phone uses the app, which version, and how long it has listened, but not to what. */
object UsageStats {
    private const val CONNECT_TIMEOUT_MS = 15_000

    // Waking the server can take about a minute.
    private const val READ_TIMEOUT_MS = 75_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fileMutex = Mutex()
    private val reportMutex = Mutex()

    fun addListeningTime(context: Context, durationMs: Long) {
        if (durationMs <= 0) return
        scope.launch { update(context) { it.copy(listenedMs = it.listenedMs + durationMs) } }
    }

    /** Sends a report if one is due. When that fails, the next call tries again. */
    fun report(context: Context) {
        scope.launch {
            reportMutex.withLock {
                val state = update(context) { it } ?: return@withLock
                val now = System.currentTimeMillis()
                if (!state.isReportDue(now, ZoneId.systemDefault(), BuildConfig.VERSION_NAME)) return@withLock
                if (send(state.toReport(BuildConfig.VERSION_NAME))) {
                    update(context) {
                        it.copy(
                            reportedListenedMs = state.listenedMs,
                            reportedAtMs = now,
                            reportedVersion = BuildConfig.VERSION_NAME,
                        )
                    }
                }
            }
        }
    }

    /** Returns null when the person turned the stats off, which also forgets the id. */
    private suspend fun update(context: Context, change: (UsageState) -> UsageState): UsageState? =
        fileMutex.withLock {
            // Not in the settings, because a backup would copy the id to other phones.
            val file = File(context.noBackupFilesDir, "usage_stats.json")
            try {
                if (context.dataStore.data.first()[AnonymousUsageStatsKey] == false) {
                    file.delete()
                    return@withLock null
                }
                val saved = if (file.exists()) decode(file.readText()) else null
                val updated = change(saved ?: UsageState())
                if (updated != saved) file.writeText(Json.encodeToString(UsageState.serializer(), updated))
                updated
            } catch (e: IOException) {
                null
            }
        }

    internal fun decode(text: String): UsageState? =
        runCatching { Json.decodeFromString(UsageState.serializer(), text) }.getOrNull()

    private fun send(report: String): Boolean =
        try {
            val connection =
                URL("${TogetherOnlineEndpoint.HTTP_URL}/v1/usage").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(report.toByteArray()) }
                connection.responseCode == HttpURLConnection.HTTP_NO_CONTENT
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            false
        }
}
