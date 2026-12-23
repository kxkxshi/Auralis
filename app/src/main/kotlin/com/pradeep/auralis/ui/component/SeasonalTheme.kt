package com.pradeep.auralis.ui.component

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pradeep.auralis.constants.SpecialThemesKey
import com.pradeep.auralis.utils.RemoteConfig
import com.pradeep.auralis.utils.RemoteSettings
import com.pradeep.auralis.utils.rememberPreference
import kotlinx.coroutines.delay

/** The moving effect of [theme], or null in battery saver mode and when animations are turned off on the phone. */
@Composable
fun rememberSeasonalEffect(theme: RemoteConfig.Theme?): SeasonalEffectType? {
    val type = theme?.let { SeasonalEffectType.of(it.effect) } ?: return null
    return type.takeIf { !isPowerSaveMode() && ValueAnimator.areAnimatorsEnabled() }
}

/** The special theme that is on now, or null when there is none or the person doesn't want them. */
@Composable
fun rememberSeasonalTheme(): RemoteConfig.Theme? {
    val isWanted by rememberPreference(SpecialThemesKey, defaultValue = true)
    val config by RemoteSettings.config.collectAsState()
    var now by remember(config) { mutableLongStateOf(System.currentTimeMillis()) }
    val theme = config.themeAt(now)
    // Also ends on time while the app stays open.
    LaunchedEffect(theme) {
        while (theme != null && now < theme.expiresAtMs) {
            delay((theme.expiresAtMs - now).coerceAtMost(60_000L))
            now = System.currentTimeMillis()
        }
    }
    return theme?.takeIf { isWanted }
}
