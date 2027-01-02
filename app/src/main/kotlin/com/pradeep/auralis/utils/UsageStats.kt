package com.pradeep.auralis.utils

import android.content.Context
import android.os.SystemClock
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.constants.UserNameKey
import com.pradeep.auralis.together.TogetherOnlineEndpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** What a phone keeps to report its usage. The [id] is random and says nothing about the phone or its owner. */
@Serializable
internal data class UsageState(
    val id: String = UUID.randomUUID().toString(),
    val listenedMs: Long = 0,
) {
    /** [name] is only there when the user chose to share it. */
    fun toReport(version: String, name: String): String =
        buildJsonObject {
            put("id", id)
            put("listenedSeconds", listenedMs / 1000)
            put("version", version)
            if (name.isNotBlank()) put("name", name)
        }.toString()
}

/** Decides when to check in, at the pace that the server asks for. Times are in milliseconds. */
internal class CheckInPlan {
    private var lastAtMs: Long? = null
    private var intervalMs = DEFAULT_INTERVAL_MS

    /** An early check-in may come before its time, but not right after the last one. */
    fun isDue(nowMs: Long, isEarly: Boolean): Boolean {
        val last = lastAtMs ?: return true
        return nowMs - last >= if (isEarly) MIN_INTERVAL_MS else intervalMs
    }

    /** [answer] is what the server said, or null when it couldn't be reached. */
    fun onCheckedIn(nowMs: Long, answer: String?) {
        lastAtMs = nowMs
        val seconds = answer
            ?.let { runCatching { json.decodeFromString(Answer.serializer(), it) }.getOrNull() }
            ?.nextCheckInSeconds
        intervalMs = (seconds?.let { it * 1000L } ?: DEFAULT_INTERVAL_MS).coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
    }

    @Serializable
    private data class Answer(val nextCheckInSeconds: Long)

    private companion object {
        const val MIN_INTERVAL_MS = 60_000L
        const val DEFAULT_INTERVAL_MS = 5 * 60_000L
        const val MAX_INTERVAL_MS = 6 * 60 * 60_000L
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** The ids are shared with the server's `feedback.js`. */
enum class FeedbackKind(val id: String) {
    Idea("idea"),
    Problem("problem"),
}

/**
 * Tells the server that a phone is using the app, which version, and how long it has listened, but
 * not to what. The user's name goes along only if they gave it. It also passes on wishes and feedback
 * that people send.
 */
object UsageStats {
    private const val CONNECT_TIMEOUT_MS = 15_000

    // Waking the server can take about a minute.
    private const val READ_TIMEOUT_MS = 75_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fileMutex = Mutex()
    private val checkInMutex = Mutex()
    private val plan = CheckInPlan()

    fun addListeningTime(context: Context, durationMs: Long) {
        if (durationMs <= 0) return
        scope.launch { update(context) { it.copy(listenedMs = it.listenedMs + durationMs) } }
    }

    /** Call this every minute while the app is open or playing. It only checks in when it is time to. */
    fun checkIn(context: Context, isEarly: Boolean = false) {
        // Test builds would show up as new users on the admin page.
        if (BuildConfig.DEBUG) return
        scope.launch {
            // Another check-in is still waiting for its answer.
            if (!checkInMutex.tryLock()) return@launch
            try {
                if (!plan.isDue(SystemClock.elapsedRealtime(), isEarly)) return@launch
                val state = update(context) { it } ?: return@launch
                val answer = post("/v1/usage", state.toReport(BuildConfig.VERSION_NAME, sharedName(context)))
                plan.onCheckedIn(SystemClock.elapsedRealtime(), answer)
            } finally {
                checkInMutex.unlock()
            }
        }
    }

    /** Returns whether the wish arrived. */
    suspend fun sendWish(context: Context, name: String, text: String): Boolean = withContext(Dispatchers.IO) {
        val id = phoneId(context) ?: return@withContext false
        val wish = buildJsonObject {
            // Only used to count how many wishes a phone sends in a day.
            put("id", id)
            put("name", name.trim())
            put("text", text.trim())
        }
        post("/v1/wish", wish.toString()) != null
    }

    /** Returns whether the feedback arrived. */
    suspend fun sendFeedback(context: Context, kind: FeedbackKind, name: String, text: String): Boolean =
        withContext(Dispatchers.IO) {
            val id = phoneId(context) ?: return@withContext false
            val feedback = buildJsonObject {
                // Only used to count how many messages a phone sends in a day.
                put("id", id)
                put("kind", kind.id)
                put("name", name.trim())
                put("text", text.trim())
                put("version", BuildConfig.VERSION_NAME)
                put("model", phoneModel())
            }
            post("/v1/feedback", feedback.toString()) != null
        }

    private suspend fun sharedName(context: Context): String =
        try {
            context.dataStore.data.first()[UserNameKey].orEmpty()
        } catch (_: IOException) {
            ""
        }

    internal suspend fun phoneId(context: Context): String? = update(context) { it }?.id

    /** Returns null when the phone's storage can't be used. */
    private suspend fun update(context: Context, change: (UsageState) -> UsageState): UsageState? =
        fileMutex.withLock {
            // Not in the settings, because a backup would copy the id to other phones.
            val file = File(context.noBackupFilesDir, "usage_stats.json")
            try {
                val saved = if (file.exists()) decode(file.readText()) else null
                val updated = change(saved ?: UsageState())
                if (updated != saved) file.writeText(Json.encodeToString(UsageState.serializer(), updated))
                updated
            } catch (_: IOException) {
                null
            }
        }

    internal fun decode(text: String): UsageState? =
        runCatching { Json.decodeFromString(UsageState.serializer(), text) }.getOrNull()

    /** Returns the server's answer, or null when it didn't accept the message. */
    internal fun post(path: String, body: String): String? =
        try {
            val connection = URL("${TogetherOnlineEndpoint.HTTP_URL}$path").openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
                if (connection.responseCode in 200..299) {
                    connection.inputStream.use { it.readBytes().decodeToString() }
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        } catch (_: IOException) {
            null
        }
}
