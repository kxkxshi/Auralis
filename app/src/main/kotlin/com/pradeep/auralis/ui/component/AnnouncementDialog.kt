package com.pradeep.auralis.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pradeep.auralis.constants.SeenAnnouncementKey
import com.pradeep.auralis.utils.RemoteSettings
import com.pradeep.auralis.utils.UsageStats
import com.pradeep.auralis.utils.dataStore
import com.pradeep.auralis.utils.rememberPreference
import kotlinx.coroutines.flow.map

/** Shows the announcement from the admin page, once on each phone. One that asks for a wish comes back until it is sent. */
@Composable
fun AnnouncementDialog() {
    val context = LocalContext.current
    val config by RemoteSettings.config.collectAsStateWithLifecycle()
    val (_, setSeenId) = rememberPreference(SeenAnnouncementKey, defaultValue = "")
    // null until the settings are read, so that a seen announcement doesn't flash up.
    val seenId by remember { context.dataStore.data.map { it[SeenAnnouncementKey].orEmpty() } }
        .collectAsStateWithLifecycle(initialValue = null)

    val announcement = seenId?.let { config.announcementFor(it, System.currentTimeMillis()) } ?: return
    var postponedId by rememberSaveable { mutableStateOf("") }
    if (postponedId == announcement.id) return
    val dismiss = { setSeenId(announcement.id) }

    if (announcement.wishes) {
        var isSent by rememberSaveable(announcement.id) { mutableStateOf(false) }
        val close = { if (isSent) dismiss() else postponedId = announcement.id }
        PopupDialog(onDismissRequest = close) {
            WishPopup(
                text = announcement.text,
                isSent = isSent,
                onSend = { name, wish -> UsageStats.sendWish(context, name, wish).also { if (it) isSent = true } },
                onClose = close,
            )
        }
    } else {
        PopupDialog(onDismissRequest = dismiss) {
            AnnouncementPopup(text = announcement.text, onClose = dismiss)
        }
    }
}

@Composable
private fun PopupDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FrostBehindDialog()
        content()
    }
}
