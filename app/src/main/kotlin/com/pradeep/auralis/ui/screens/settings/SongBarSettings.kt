/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.PlayerDesignStyle
import com.pradeep.auralis.constants.PlayerDesignStyleKey
import com.pradeep.auralis.constants.SliderStyle
import com.pradeep.auralis.constants.SliderStyleKey
import com.pradeep.auralis.constants.SongBarStyle
import com.pradeep.auralis.constants.SongBarStyleKey
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.glassPanel
import com.pradeep.auralis.ui.player.LensDial
import com.pradeep.auralis.ui.player.LiquidFill
import com.pradeep.auralis.ui.player.LiquidGrip
import com.pradeep.auralis.ui.player.SongProgress
import com.pradeep.auralis.ui.player.StyledPlaybackSlider
import com.pradeep.auralis.ui.player.drawCoverLine
import com.pradeep.auralis.utils.rememberEnumPreference

/** The name of the song bar in use, for the rows that lead here. */
@Composable
internal fun songBarName(): String {
    val bar by rememberEnumPreference(SongBarStyleKey, SongBarStyle.COVER)
    val design by rememberEnumPreference(PlayerDesignStyleKey, PlayerDesignStyle.COVER)
    return stringResource(titleOf(if (design == PlayerDesignStyle.COVER) bar else SongBarStyle.CLASSIC))
}

private fun titleOf(bar: SongBarStyle): Int =
    when (bar) {
        SongBarStyle.COVER -> R.string.song_bar_cover
        SongBarStyle.LIQUID -> R.string.song_bar_liquid
        SongBarStyle.LENS -> R.string.song_bar_lens
        SongBarStyle.CLASSIC -> R.string.song_bar_classic
    }

private fun descriptionOf(bar: SongBarStyle): Int =
    when (bar) {
        SongBarStyle.COVER -> R.string.song_bar_cover_desc
        SongBarStyle.LIQUID -> R.string.song_bar_liquid_desc
        SongBarStyle.LENS -> R.string.song_bar_lens_desc
        SongBarStyle.CLASSIC -> R.string.song_bar_classic_desc
    }

@Composable
fun SongBarSettings(navController: NavController) {
    val (bar, onBarChange) = rememberEnumPreference(SongBarStyleKey, SongBarStyle.COVER)
    val (design, onDesignChange) = rememberEnumPreference(PlayerDesignStyleKey, PlayerDesignStyle.COVER)
    val (shape, onShapeChange) = rememberEnumPreference(SliderStyleKey, SliderStyle.Circular)
    val isCoverDesign = design == PlayerDesignStyle.COVER
    val selected = if (isCoverDesign) bar else SongBarStyle.CLASSIC

    val cover = LocalPlayerConnection.current?.mediaMetadata?.collectAsState()?.value?.thumbnailUrl
    // A sample song that plays in a loop, so that every bar can be seen moving.
    val position =
        rememberInfiniteTransition(label = "sampleSong").animateFloat(
            initialValue = 40_000f,
            targetValue = 128_000f,
            animationSpec = infiniteRepeatable(tween(88_000, easing = LinearEasing), RepeatMode.Restart),
            label = "samplePosition",
        )

    SettingsPage(title = stringResource(R.string.song_bar), navController = navController) {
        Text(
            text = stringResource(if (isCoverDesign) R.string.song_bar_desc else R.string.song_bar_only_cover),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 14.dp),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp).selectableGroup(),
        ) {
            SongBarStyle.entries.forEach { item ->
                SongBarCard(
                    bar = item,
                    isSelected = item == selected,
                    onClick = {
                        onBarChange(item)
                        // The other layouts only know the classic bar.
                        if (!isCoverDesign && item != SongBarStyle.CLASSIC) onDesignChange(PlayerDesignStyle.COVER)
                    },
                    cover = cover,
                    position = { position.value.toLong() },
                    shape = shape,
                ) {
                    if (item == SongBarStyle.CLASSIC && item == selected) {
                        ShapeChips(shape, onShapeChange)
                    }
                }
            }
        }
    }
}

@Composable
private fun SongBarCard(
    bar: SongBarStyle,
    isSelected: Boolean,
    onClick: () -> Unit,
    cover: String?,
    position: () -> Long,
    shape: SliderStyle,
    extra: @Composable () -> Unit,
) {
    val outline = RoundedCornerShape(28.dp)
    var dragged by remember { mutableStateOf<Long?>(null) }
    val progress =
        remember(position) {
            SongProgress(
                position = position,
                dragged = { dragged },
                duration = 168_000L,
                onDrag = { dragged = it },
                onDragEnd = { },
            )
        }
    Column(
        Modifier
            .fillMaxWidth()
            .glassPanel(outline)
            .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, outline) else Modifier)
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .animateContentSize()
            .padding(14.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(PreviewBase)
                .clearAndSetSemantics { },
        ) {
            when (bar) {
                SongBarStyle.COVER -> CoverPreview(cover, progress)
                SongBarStyle.LIQUID -> {
                    LiquidFill(progress, Color(0xFF3F7F86), isMoving = true)
                    LiquidGrip(progress, 16.dp, Modifier.align(Alignment.Center).padding(horizontal = 16.dp))
                }
                SongBarStyle.LENS -> LensDial(progress, Color(0xFF2C6168), Modifier.align(Alignment.Center))
                SongBarStyle.CLASSIC ->
                    StyledPlaybackSlider(
                        sliderStyle = shape,
                        value = progress.fraction,
                        valueRange = 0f..1f,
                        onValueChange = { progress.dragTo((it * progress.duration).toLong()) },
                        onValueChangeFinished = { },
                        activeColor = Color.White,
                        isPlaying = true,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp).fillMaxWidth(),
                    )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(titleOf(bar)), fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    stringResource(descriptionOf(bar)),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (isSelected) {
                Icon(
                    painterResource(R.drawable.check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        extra()
    }
}

private val PreviewBase = Color(0xFF12363B)

// Shown until a song has been played.
private val SampleCover = Brush.linearGradient(listOf(Color(0xFFD9C7A8), Color(0xFF2E8C97), Color(0xFF0C3A49)))
private val SampleCoverGrey = Brush.linearGradient(listOf(Color(0xFFC6C6C6), Color(0xFF7A7A7A), Color(0xFF303030)))

/** The playing song's cover, in colour up to where the song is and grey after it. */
@Composable
private fun CoverPreview(
    cover: String?,
    progress: SongProgress,
) {
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    Box(Modifier.fillMaxSize()) {
        listOf(false, true).forEach { hasPlayed ->
            val part =
                Modifier.fillMaxSize().drawWithContent {
                    val x = size.width * progress.fraction
                    clipRect(left = if (hasPlayed) 0f else x, right = if (hasPlayed) x else size.width) {
                        this@drawWithContent.drawContent()
                    }
                    if (!hasPlayed) drawRect(Color.Black.copy(alpha = 0.4f), topLeft = Offset(x, 0f))
                }
            if (cover != null) {
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (hasPlayed) null else grey,
                    modifier = part,
                )
            } else {
                Box(part.background(if (hasPlayed) SampleCover else SampleCoverGrey))
            }
        }
        Box(Modifier.fillMaxSize().drawWithContent { drawCoverLine(size.width * progress.fraction) })
    }
}

@Composable
private fun ShapeChips(
    selected: SliderStyle,
    onSelected: (SliderStyle) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()).selectableGroup(),
    ) {
        SliderStyle.entries.forEach { style ->
            val isSelected = style == selected
            val outline = RoundedCornerShape(22.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(44.dp)
                    .then(
                        if (isSelected) {
                            Modifier.clip(outline).background(MaterialTheme.colorScheme.primary)
                        } else {
                            Modifier.glassPanel(outline)
                        },
                    ).selectable(isSelected, role = Role.RadioButton) { onSelected(style) }
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = stringResource(shapeName(style)),
                    fontSize = 14.sp,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun shapeName(style: SliderStyle): Int =
    when (style) {
        SliderStyle.Standard -> R.string.slider_style_standard
        SliderStyle.Wavy -> R.string.slider_style_wavy
        SliderStyle.Thick -> R.string.slider_style_thick
        SliderStyle.Circular -> R.string.slider_style_circular
        SliderStyle.Simple -> R.string.slider_style_simple
    }
