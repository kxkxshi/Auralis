package com.pradeep.auralis.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.constants.SkippedUpdateVersionCodeKey
import com.pradeep.auralis.utils.AppUpdate
import com.pradeep.auralis.utils.dataStore
import com.pradeep.auralis.utils.getAsync
import kotlinx.coroutines.launch

/**
 * Checks for a newer version whenever the app comes to the foreground and offers to download it.
 * "Later" hides that version for good; the next release is offered again.
 */
@Composable
fun UpdateDialog() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    var update by remember { mutableStateOf<AppUpdate?>(null) }
    // Avoids asking again when returning from the browser while the download is still running.
    var openedVersionCode by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val latest = AppUpdate.fetchLatest() ?: return@repeatOnLifecycle
            val skipped = context.dataStore.getAsync(SkippedUpdateVersionCodeKey, 0)
            update = latest.takeIf {
                it.versionCode != openedVersionCode && it.shouldOffer(BuildConfig.VERSION_CODE, skipped)
            }
        }
    }

    val available = update ?: return
    val skip: () -> Unit = {
        update = null
        coroutineScope.launch {
            context.dataStore.edit { it[SkippedUpdateVersionCodeKey] = available.versionCode }
        }
    }

    Dialog(
        onDismissRequest = skip,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FrostBehindDialog()
        UpdatePopup(
            versionName = available.versionName,
            notes = available.notes,
            onDownload = {
                openedVersionCode = available.versionCode
                update = null
                runCatching { uriHandler.openUri(available.downloadUrl) }
            },
            onLater = skip,
        )
    }
}
