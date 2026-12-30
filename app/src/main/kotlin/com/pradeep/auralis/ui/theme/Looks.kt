package com.pradeep.auralis.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.kyant.m3color.hct.Hct
import com.pradeep.auralis.R
import kotlin.math.min

/**
 * The app's own themes: a light accent on a deep background colour. [id] is what gets stored in
 * CustomThemeColorKey, next to the ids of the plain palettes.
 */
enum class AuralisLook(
    val id: String,
    @StringRes val title: Int,
    val accent: Color,
    val base: Color,
) {
    // Stored as "default", so everyone who never picked a theme gets this one.
    Wine("default", R.string.look_wine, Color(0xFFFFB3B0), Color(0xFF7A2030)),
    WineGold("look_wine_gold", R.string.look_wine_gold, Color(0xFFEBCB8E), Color(0xFF7A2030)),
    WineCream("look_wine_cream", R.string.look_wine_cream, Color(0xFFF4E4D2), Color(0xFF7A2030)),
    BlackGold("look_black_gold", R.string.look_black_gold, Color(0xFFE3C07F), Color(0xFF2B2620)),
    Midnight("look_midnight", R.string.look_midnight, Color(0xFFA9C7FF), Color(0xFF1F3A6E)),
    Forest("look_forest", R.string.look_forest, Color(0xFFA8DDB5), Color(0xFF1D4D37)),
    Plum("look_plum", R.string.look_plum, Color(0xFFDDBBFF), Color(0xFF4B2A6B)),
    Copper("look_copper", R.string.look_copper, Color(0xFFFFBE96), Color(0xFF70391F)),

    /** The only one that moves: AuroraLights draws northern lights behind the app. */
    Aurora("look_aurora", R.string.look_aurora, Color(0xFFA6F3CF), Color(0xFF0E3E40)),
    ;

    companion object {
        fun find(id: String): AuralisLook? = entries.find { it.id == id }
    }
}

internal fun Color.atTone(tone: Double, maxChroma: Double): Color {
    val hct = Hct.fromInt(toArgb())
    return Color(Hct.from(hct.hue, min(hct.chroma, maxChroma), tone).toInt())
}

/** Whether this is a scheme for a dark app, whichever way it was turned on. */
internal val ColorScheme.isDarkScheme: Boolean
    get() = background.luminance() < 0.5f

/** A dark scheme with backgrounds in the hue of [base] and everything you can tap in [accent]. */
fun lookColorScheme(accent: Color, base: Color): ColorScheme {
    fun surface(tone: Double) = base.atTone(tone, maxChroma = 20.0)

    val ink = accent.atTone(96.0, maxChroma = 6.0)
    val onAccent = accent.atTone(14.0, maxChroma = 32.0)
    val softAccent = accent.atTone(84.0, maxChroma = 20.0)
    return darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = base,
        onPrimaryContainer = ink,
        inversePrimary = base,
        secondary = softAccent,
        onSecondary = onAccent,
        secondaryContainer = base.atTone(24.0, maxChroma = 32.0),
        onSecondaryContainer = ink,
        tertiary = accent.atTone(80.0, maxChroma = 36.0),
        onTertiary = onAccent,
        tertiaryContainer = base.atTone(30.0, maxChroma = 40.0),
        onTertiaryContainer = ink,
        background = surface(5.5),
        onBackground = ink,
        surface = surface(8.0),
        onSurface = ink,
        surfaceVariant = surface(22.0),
        onSurfaceVariant = accent.atTone(78.0, maxChroma = 14.0),
        surfaceTint = accent,
        inverseSurface = ink,
        inverseOnSurface = surface(10.0),
        outline = accent.atTone(58.0, maxChroma = 14.0),
        outlineVariant = surface(28.0),
        surfaceBright = surface(26.0),
        surfaceDim = surface(4.0),
        surfaceContainerLowest = surface(3.5),
        surfaceContainerLow = surface(9.5),
        surfaceContainer = surface(12.0),
        surfaceContainerHigh = surface(16.0),
        surfaceContainerHighest = surface(21.0),
    )
}
