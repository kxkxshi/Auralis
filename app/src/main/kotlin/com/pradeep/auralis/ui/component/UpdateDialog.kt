package com.pradeep.auralis.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.utils.AppUpdate

/**
 * Checks for a newer version whenever the app comes to the foreground and offers to download it.
 * "Later" hides it until the app is closed, also by swiping it away, and opened again.
 */
@Composable
fun UpdateDialog() {
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var update by remember { mutableStateOf<AppUpdate?>(null) }
    // Saved with the activity, not the process: it survives rotation and switching apps, but not
    // swiping the app away, even when the music service keeps the process running.
    var answeredVersionCode by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val latest = AppUpdate.fetchLatest() ?: return@repeatOnLifecycle
            update = latest.takeIf {
                it.versionCode != answeredVersionCode && it.shouldOffer(BuildConfig.VERSION_CODE)
            }
        }
    }

    val available = update ?: return
    val dismiss = {
        answeredVersionCode = available.versionCode
        update = null
    }

    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FrostBehindDialog()
        UpdatePopup(
            versionName = available.versionName,
            notes = available.notes,
            onDownload = {
                dismiss()
                runCatching { uriHandler.openUri(available.downloadUrl) }
            },
            onLater = dismiss,
        )
    }
}
