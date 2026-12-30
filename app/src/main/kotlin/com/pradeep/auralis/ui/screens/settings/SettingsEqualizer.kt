/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.ui.menu.EqualizerDialog

/** The player's equalizer, opened from Settings. */
@Composable
internal fun SettingsEqualizer(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current ?: return
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    EqualizerDialog(
        onDismiss = onDismiss,
        openSystemEqualizer = {
            val intent =
                Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
                    .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, playerConnection.player.audioSessionId)
                    .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                    .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            if (intent.resolveActivity(context.packageManager) != null) launcher.launch(intent)
        },
    )
}
