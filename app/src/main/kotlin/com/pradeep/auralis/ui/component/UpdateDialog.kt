package com.pradeep.auralis.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.utils.AppUpdate
import com.pradeep.auralis.utils.RemoteSettings

/**
 * Checks for a newer version whenever the app comes to the foreground and offers to download it.
 * "Later" hides it until the app is closed, also by swiping it away, and opened again. The admin page
 * can change its text, hold it back, or make an update compulsory.
 */
@Composable
fun UpdateDialog() {
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val config by RemoteSettings.config.collectAsStateWithLifecycle()
    var latest by remember { mutableStateOf<AppUpdate?>(null) }
    var checkedAtMs by remember { mutableLongStateOf(0L) }
    // Saved with the activity, not the process: it survives rotation and switching apps, but not
    // swiping the app away, even when the music service keeps the process running.
    var answeredVersionCode by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val found = AppUpdate.fetchLatest() ?: return@repeatOnLifecycle
            checkedAtMs = System.currentTimeMillis()
            latest = found
        }
    }

    val offer = latest?.let { config.offerFor(it, BuildConfig.VERSION_CODE, checkedAtMs) } ?: return
    val available = offer.update
    if (!offer.isRequired && answeredVersionCode == available.versionCode) return
    val dismiss = { answeredVersionCode = available.versionCode }

    Dialog(
        onDismissRequest = { if (!offer.isRequired) dismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !offer.isRequired,
            dismissOnClickOutside = !offer.isRequired,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        FrostBehindDialog()
        UpdatePopup(
            versionName = available.versionName,
            notes = available.notes,
            onDownload = {
                dismiss()
                runCatching { uriHandler.openUri(available.downloadUrl) }
            },
            onLater = dismiss.takeUnless { offer.isRequired },
        )
    }
}
