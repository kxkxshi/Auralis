package com.pradeep.auralis.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pradeep.auralis.constants.SeenAnnouncementKey
import com.pradeep.auralis.utils.RemoteSettings
import com.pradeep.auralis.utils.dataStore
import com.pradeep.auralis.utils.rememberPreference
import kotlinx.coroutines.flow.map

/** Shows the announcement from the admin page, once on each phone. */
@Composable
fun AnnouncementDialog() {
    val context = LocalContext.current
    val config by RemoteSettings.config.collectAsStateWithLifecycle()
    val (_, setSeenId) = rememberPreference(SeenAnnouncementKey, defaultValue = "")
    // null until the settings are read, so that a seen announcement doesn't flash up.
    val seenId by remember { context.dataStore.data.map { it[SeenAnnouncementKey].orEmpty() } }
        .collectAsStateWithLifecycle(initialValue = null)

    val announcement = seenId?.let { config.announcementFor(it, System.currentTimeMillis()) } ?: return
    val dismiss = { setSeenId(announcement.id) }

    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        FrostBehindDialog()
        AnnouncementPopup(text = announcement.text, onClose = dismiss)
    }
}
