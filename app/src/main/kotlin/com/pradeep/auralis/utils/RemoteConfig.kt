package com.pradeep.auralis.utils

import android.content.Context
import com.pradeep.auralis.together.TogetherOnlineEndpoint
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** What the admin page sets for every phone. The server's `config.js` has the other side. */
@Serializable
data class RemoteConfig(
    val announcement: Announcement? = null,
    val disabledFeatures: Set<String> = emptySet(),
    val theme: Theme? = null,
    val songOfDay: SongOfDay? = null,
    val picks: List<Pick> = emptyList(),
    val maintenance: Maintenance? = null,
    val update: UpdateSettings? = null,
    val requiredVersion: RequiredVersion? = null,
) {
    /** Shown once per [id], and not after [expiresAtMs]. With [wishes], people can answer with a wish. */
    @Serializable
    data class Announcement(
        val id: String,
        val text: String,
        val expiresAtMs: Long,
        val wishes: Boolean = false,
    )

    /** A look for everyone until [expiresAtMs]. The colours are like `#0F5132`, and [effect] is a `SeasonalEffectType`. */
    @Serializable
    data class Theme(
        val name: String,
        val primary: String,
        val secondary: String,
        val tertiary: String,
        val neutral: String,
        val effect: String = "",
        val expiresAtMs: Long,
    )

    /** The [title] and [artist] are empty when the server couldn't look the song up. */
    @Serializable
    data class SongOfDay(
        val id: String,
        val title: String = "",
        val artist: String = "",
        val note: String = "",
        val expiresAtMs: Long,
    )

    @Serializable
    data class Pick(val id: String, val title: String = "", val artist: String = "")

    /** Shown instead of errors until [expiresAtMs]. */
    @Serializable
    data class Maintenance(val text: String, val expiresAtMs: Long)

    /** How to offer the version with [versionCode]. Empty [notes] leave the version's own. */
    @Serializable
    data class UpdateSettings(
        val versionCode: Int,
        val notes: String = "",
        val showFromMs: Long = 0,
        val hidden: Boolean = false,
    )

    /** People with an older version have to update. */
    @Serializable
    data class RequiredVersion(val versionCode: Int)

    fun songOfDayAt(nowMs: Long): SongOfDay? = songOfDay?.takeIf { it.expiresAtMs > nowMs }

    fun maintenanceAt(nowMs: Long): Maintenance? = maintenance?.takeIf { it.expiresAtMs > nowMs }

    /** Returns null when [latest] shouldn't be offered on this phone, or not yet. */
    fun offerFor(latest: AppUpdate, installedVersionCode: Int, nowMs: Long): UpdateOffer? {
        if (!latest.shouldOffer(installedVersionCode)) return null
        val isRequired = requiredVersion != null && installedVersionCode < requiredVersion.versionCode
        val settings = update?.takeIf { it.versionCode == latest.versionCode }
        if (!isRequired && settings != null && (settings.hidden || settings.showFromMs > nowMs)) return null
        return UpdateOffer(
            update = settings?.notes?.takeIf { it.isNotBlank() }?.let { latest.copy(notes = it) } ?: latest,
            isRequired = isRequired,
        )
    }

    fun themeAt(nowMs: Long): Theme? = theme?.takeIf { it.expiresAtMs > nowMs }

    fun isOn(feature: RemoteFeature): Boolean = feature.id !in disabledFeatures

    fun announcementFor(seenId: String, nowMs: Long): Announcement? =
        announcement?.takeIf { it.id != seenId && it.expiresAtMs > nowMs && it.text.isNotBlank() }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): RemoteConfig? =
            runCatching { json.decodeFromString(serializer(), text) }.getOrNull()
    }
}

/** Features that can be turned off for everyone when they break. The ids are shared with the server. */
enum class RemoteFeature(val id: String) {
    ListenTogether("together"),
    TogetherChat("chat"),
    OnlineLyrics("lyrics"),
    Snapchat("snapchat"),
    LiquidGlass("glass"),
}

/** Holds the latest [RemoteConfig]. Everything is on until the server says otherwise. */
object RemoteSettings {
    // A saved config stops counting after a while, so that a server that is gone can't keep features off.
    private const val SAVED_FOR_MS = 7 * 24 * 60 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var refreshJob: Job? = null
    private val client by lazy {
        HttpClient {
            // Waking the server can take about a minute.
            install(HttpTimeout) {
                requestTimeoutMillis = 75_000
                socketTimeoutMillis = 75_000
            }
        }
    }

    private val _config = MutableStateFlow(RemoteConfig())
    val config: StateFlow<RemoteConfig> = _config.asStateFlow()

    fun isOn(feature: RemoteFeature): Boolean = config.value.isOn(feature)

    fun isOnFlow(feature: RemoteFeature): Flow<Boolean> = config.map { it.isOn(feature) }.distinctUntilChanged()

    /** Uses the config from last time, until [refresh] gets an answer. */
    fun restore(context: Context) {
        scope.launch {
            val file = fileIn(context)
            if (System.currentTimeMillis() - file.lastModified() !in 0 until SAVED_FOR_MS) return@launch
            val saved = try {
                RemoteConfig.parse(file.readText())
            } catch (_: IOException) {
                null
            }
            // Does nothing if a newer config has already arrived.
            if (saved != null) _config.compareAndSet(RemoteConfig(), saved)
        }
    }

    /** Asks the server in the background. The app carries on as it is when there is no answer. */
    fun refresh(context: Context) {
        if (refreshJob?.isActive == true) return
        refreshJob = scope.launch {
            try {
                val response = client.get("${TogetherOnlineEndpoint.HTTP_URL}/v1/config")
                if (!response.status.isSuccess()) return@launch
                val text = response.bodyAsText()
                _config.value = RemoteConfig.parse(text) ?: return@launch
                fileIn(context).writeText(text)
            } catch (_: Exception) {
                // Offline, or the server is unavailable.
            }
        }
    }

    private fun fileIn(context: Context) = File(context.noBackupFilesDir, "remote_config.json")
}
