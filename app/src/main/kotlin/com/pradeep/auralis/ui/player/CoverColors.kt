package com.pradeep.auralis.ui.player

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.kyant.m3color.hct.Hct
import com.pradeep.auralis.ui.theme.atTone
import com.pradeep.auralis.ui.theme.lookColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/** The colours of the player while a song with this cover plays. */
data class CoverColors(
    /** The cover's most telling colour, toned down to a background. */
    val base: Color,
    val scheme: ColorScheme,
)

internal fun coverColorsOf(cover: Color): CoverColors {
    val base = cover.atTone(29.0, maxChroma = 42.0)
    return CoverColors(
        base = base,
        scheme = lookColorScheme(accent = cover.atTone(84.0, maxChroma = 26.0), base = base),
    )
}

/** Colourful parts count for more than their size, so that a black border doesn't win. */
internal fun mainCoverColor(swatches: List<Pair<Color, Int>>): Color? =
    swatches.maxByOrNull { (color, population) ->
        val hct = Hct.fromInt(color.toArgb())
        val visibility = if (hct.tone < 8 || hct.tone > 96) 0.15 else 1.0
        sqrt(population.toDouble()) * (hct.chroma + 4) * visibility
    }?.first

private val knownCovers = LruCache<String, CoverColors>(60)

/** Keeps the last colours while those of the next song load, so that the player never flashes. */
@Composable
fun rememberCoverColors(thumbnailUrl: String?): CoverColors? {
    val context = LocalContext.current
    var colors by remember { mutableStateOf(thumbnailUrl?.let { knownCovers[it] }) }
    LaunchedEffect(thumbnailUrl) {
        if (thumbnailUrl == null) return@LaunchedEffect
        colors = knownCovers[thumbnailUrl] ?: run {
            val request = ImageRequest.Builder(context).data(thumbnailUrl).size(112).allowHardware(false).build()
            val bitmap = (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap() ?: return@LaunchedEffect
            withContext(Dispatchers.Default) { extract(bitmap) }?.also { knownCovers.put(thumbnailUrl, it) }
                ?: return@LaunchedEffect
        }
    }
    return colors
}

private fun extract(bitmap: Bitmap): CoverColors? {
    val palette = Palette.from(bitmap).maximumColorCount(16).clearFilters().generate()
    return mainCoverColor(palette.swatches.map { Color(it.rgb) to it.population })?.let(::coverColorsOf)
}

/** The cover's colour, brightest at the top, for the pages that open over the player. */
internal fun Modifier.coverBackdrop(base: Color): Modifier =
    background(
        Brush.verticalGradient(
            0f to base.atTone(27.0, 30.0),
            0.45f to base.atTone(13.0, 20.0),
            1f to base.atTone(5.0, 12.0),
        ),
    )
