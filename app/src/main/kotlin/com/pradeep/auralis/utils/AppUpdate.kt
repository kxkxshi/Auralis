package com.pradeep.auralis.utils

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** An [update] to show. A required one can't be put off. */
data class UpdateOffer(val update: AppUpdate, val isRequired: Boolean)

/** The latest published version of the app, as described by `update.json` in the repository. */
@Serializable
data class AppUpdate(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val notes: String = "",
) {
    fun shouldOffer(installedVersionCode: Int): Boolean =
        versionCode > installedVersionCode && downloadUrl.startsWith("https://")

    companion object {
        private const val UPDATE_URL = "https://raw.githubusercontent.com/kxkxshi/Auralis/main/update.json"

        private val json = Json { ignoreUnknownKeys = true }
        private val client by lazy {
            HttpClient {
                install(HttpTimeout) { requestTimeoutMillis = 15_000 }
            }
        }

        fun parse(text: String): AppUpdate? = runCatching { json.decodeFromString<AppUpdate>(text) }.getOrNull()

        /** Returns null when offline or when the file is missing or malformed. */
        suspend fun fetchLatest(): AppUpdate? =
            try {
                val response = client.get(UPDATE_URL)
                if (response.status.isSuccess()) parse(response.bodyAsText()) else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
    }
}
