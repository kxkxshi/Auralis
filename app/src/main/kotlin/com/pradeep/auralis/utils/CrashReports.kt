package com.pradeep.auralis.utils

import android.content.Context
import android.os.Build
import com.pradeep.auralis.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** What crashed, as the server's `crashes.js` expects it. */
@Serializable
internal data class CrashReport(
    val id: String = "",
    val version: String,
    val model: String,
    val android: String,
    val stack: String,
) {
    /** Shortened until the server accepts its size. Symbols from other scripts take more room than letters. */
    fun toJson(): String {
        var report = this
        while (true) {
            val text = Json.encodeToString(serializer(), report)
            if (text.toByteArray().size <= MAX_BYTES) return text
            report = report.copy(stack = report.stack.dropLast(200))
        }
    }

    companion object {
        private const val MAX_BYTES = 7_500
        private const val MAX_STACK_LENGTH = 5_000
        private const val MAX_LINES_PER_CAUSE = 14
        private val WEB_ADDRESS = Regex("""\b[a-z][a-z0-9+.-]*://\S+""", RegexOption.IGNORE_CASE)
        private val EMAIL_ADDRESS = Regex("""[\w.+-]+@[\w-]+\.[\w.-]+""")

        /** Removes what could point to a person, and keeps the start of every cause. */
        fun cleanStack(stack: String): String =
            stack
                .replace(WEB_ADDRESS, "[link]")
                .replace(EMAIL_ADDRESS, "[email]")
                .split(Regex("""(?=^Caused by: )""", RegexOption.MULTILINE))
                .joinToString("\n") { it.trimEnd().lines().take(MAX_LINES_PER_CAUSE).joinToString("\n") }
                .take(MAX_STACK_LENGTH)
    }
}

/** Keeps the last crash on the phone until the server has it. */
object CrashReports {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Saves the crash right away, because the app is about to close. */
    fun save(context: Context, stack: String) {
        val report = CrashReport(
            version = BuildConfig.VERSION_NAME,
            model = phoneModel(),
            android = Build.VERSION.RELEASE.filter { it.isLetterOrDigit() || it in "._+-" }.take(20).ifEmpty { "unknown" },
            stack = CrashReport.cleanStack(stack),
        )
        fileIn(context).writeText(Json.encodeToString(CrashReport.serializer(), report))
    }

    /** Sends the saved crash, if there is one. Without an answer it stays for the next time. */
    fun send(context: Context) {
        scope.launch {
            val file = fileIn(context)
            // The crash screen runs in another process, so moving the file makes sure that only one of them sends it.
            val sending = File(file.path + ".sending")
            if (!file.renameTo(sending)) return@launch
            val isSent = runCatching {
                val report = Json.decodeFromString(CrashReport.serializer(), sending.readText())
                val id = UsageStats.phoneId(context) ?: return@runCatching false
                UsageStats.post("/v1/crash", report.copy(id = id).toJson()) != null
            }.getOrDefault(false)
            // A newer crash may have been saved in the meantime.
            if (isSent || file.exists()) sending.delete() else sending.renameTo(file)
        }
    }

    private fun fileIn(context: Context) = File(context.noBackupFilesDir, "crash_report.json")
}

/** The maker and model of the phone, such as "Google Pixel 8". */
internal fun phoneModel(): String =
    (if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "${Build.MANUFACTURER} ${Build.MODEL}")
        .take(60)
