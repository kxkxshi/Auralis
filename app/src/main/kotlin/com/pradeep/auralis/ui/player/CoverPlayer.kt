package com.pradeep.auralis.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.SliderStyle
import com.pradeep.auralis.constants.SongBarStyle
import com.pradeep.auralis.models.MediaMetadata
import com.pradeep.auralis.ui.component.AuralisLoader
import com.pradeep.auralis.ui.component.GlassIconButton
import com.pradeep.auralis.ui.component.LocalGlassBackdrop
import com.pradeep.auralis.ui.component.liquidGlass
import com.pradeep.auralis.ui.component.pressScale
import com.pradeep.auralis.ui.component.recordBackdrop
import com.pradeep.auralis.ui.component.rememberGlassBackdrop
import com.pradeep.auralis.ui.theme.atTone
import com.pradeep.auralis.ui.utils.likeLabel
import com.pradeep.auralis.ui.utils.repeatModeLabel
import com.pradeep.auralis.ui.utils.shuffleLabel
import com.pradeep.auralis.utils.makeTimeString
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Everything that the player shows. */
data class CoverPlayerState(
    val song: MediaMetadata,
    val playingFrom: String?,
    val isPlaying: Boolean,
    val isLoading: Boolean,
    val hasEnded: Boolean,
    val isLiked: Boolean,
    val isShuffleOn: Boolean,
    val repeatMode: Int,
    val canSkipPrevious: Boolean,
    val canSkipNext: Boolean,
    /** Null while no sleep timer runs. */
    val sleepTimerLeftMs: Long?,
    /** Such as "OPUS 160 kbps", when the user wants to see it. */
    val soundQuality: String?,
    val error: PlaybackException?,
)

/** Everything that can be done from the player. */
class CoverPlayerActions(
    val close: () -> Unit,
    val share: () -> Unit,
    val openAlbum: () -> Unit,
    val openArtist: () -> Unit,
    val toggleLike: () -> Unit,
    val toggleShuffle: () -> Unit,
    val toggleRepeat: () -> Unit,
    val previous: () -> Unit,
    val next: () -> Unit,
    val playPause: () -> Unit,
    val seekBy: (Long) -> Unit,
    val openQueue: () -> Unit,
    val openSleepTimer: () -> Unit,
    val openLyrics: () -> Unit,
    val openMenu: () -> Unit,
    val retry: () -> Unit,
)

private val PanelShape = RoundedCornerShape(36.dp)
private val PanelPadding = 20.dp
private val Grey = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/**
 * The player whose cover fills the screen, with everything else on one glass panel.
 *
 * @param isVisible false while the closed player only waits to be opened; nothing moves then
 */
@Composable
fun CoverPlayer(
    state: CoverPlayerState,
    actions: CoverPlayerActions,
    progress: SongProgress,
    base: Color,
    songBar: SongBarStyle,
    sliderStyle: SliderStyle,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
    canSwipeSongs: Boolean = true,
    isCoverHidden: Boolean = false,
    movingCover: Boolean = false,
    growingSeek: Boolean = false,
) {
    val backdrop = rememberGlassBackdrop()
    val calmBase by animateColorAsState(base, tween(600), label = "coverBase")
    val fadesToGrey = songBar == SongBarStyle.COVER && progress.hasDuration

    BoxWithConstraints(modifier.fillMaxSize()) {
        val isWide = maxWidth > maxHeight
        Box(
            Modifier
                .fillMaxSize()
                .recordBackdrop(backdrop)
                .drawBehind { drawRect(calmBase.atTone(7.0, 14.0)) },
        ) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(if (isWide) 1f else 0.8f)) {
                if (isCoverHidden) {
                    Icon(
                        painter = painterResource(R.drawable.about_splash),
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.align(Alignment.Center).size(140.dp),
                    )
                } else {
                    Crossfade(
                        targetState = state.song.thumbnailUrl,
                        animationSpec = tween(450),
                        label = "cover",
                    ) { url ->
                        FullCover(
                            thumbnailUrl = url,
                            // How much of the cover keeps its colour.
                            playedFraction = { if (fadesToGrey) progress.fraction else 1f },
                            isMotionWanted = movingCover && isVisible && url == state.song.thumbnailUrl,
                            song = state.song,
                            isPlaying = state.isPlaying,
                        )
                    }
                }
                if (fadesToGrey) {
                    // Ends behind the panel.
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(if (isWide) 1f else 0.94f).drawBehind {
                            val x = progress.fraction * size.width
                            drawCoverLine(if (layoutDirection == LayoutDirection.Rtl) size.width - x else x)
                        },
                    )
                }
            }
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val shade = calmBase.atTone(7.0, 14.0)
                    drawRect(
                        Brush.verticalGradient(
                            0f to shade.copy(alpha = 0.62f),
                            0.16f to shade.copy(alpha = 0.08f),
                            0.44f to shade.copy(alpha = 0f),
                            0.8f to shade.copy(alpha = if (isWide) 0.6f else 1f),
                            1f to shade,
                        ),
                    )
                },
            )
        }

        CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                CoverHeader(state, actions)
                if (isWide) {
                    Row(Modifier.weight(1f)) {
                        CoverTouchArea(state, actions, progress, songBar, canSwipeSongs, growingSeek, Modifier.weight(1f).fillMaxHeight())
                        CoverPanel(
                            state, actions, progress, calmBase, songBar, sliderStyle, isVisible,
                            Modifier.align(Alignment.Bottom).padding(end = 14.dp, bottom = 12.dp).widthIn(max = 420.dp).weight(1f, fill = false),
                        )
                    }
                } else {
                    CoverTouchArea(state, actions, progress, songBar, canSwipeSongs, growingSeek, Modifier.weight(1f).fillMaxWidth())
                    CoverPanel(
                        state, actions, progress, calmBase, songBar, sliderStyle, isVisible,
                        Modifier.align(Alignment.CenterHorizontally).padding(start = 14.dp, end = 14.dp, bottom = 12.dp).widthIn(max = 520.dp),
                    )
                }
            }
        }
    }
}

/** The cover, cropped to fill, in colour up to [playedFraction] and grey after it. */
@Composable
private fun FullCover(
    thumbnailUrl: String?,
    playedFraction: () -> Float,
    isMotionWanted: Boolean,
    song: MediaMetadata,
    isPlaying: Boolean,
) {
    val context = LocalContext.current
    // Not every video has the largest picture. The smaller one has black bars, which are cut off.
    var useSmaller by remember(thumbnailUrl) { mutableStateOf(false) }
    val url = if (useSmaller) thumbnailUrl else thumbnailUrl?.toFullScreenThumbnail()
    val painter =
        rememberAsyncImagePainter(
            model = remember(url) { ImageRequest.Builder(context).data(url).build() },
            contentScale = ContentScale.Crop,
            onState = { if (it is AsyncImagePainter.State.Error && !useSmaller && thumbnailUrl != null) useSmaller = true },
        )
    val hasBars = useSmaller && thumbnailUrl?.contains("ytimg.com") == true
    val zoom = Modifier.fillMaxSize().then(if (hasBars) Modifier.graphicsLayer { scaleX = 1.35f; scaleY = 1.35f } else Modifier)
    Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = Grey,
        modifier = zoom.drawWithContent {
            if (playedFraction() < 1f) this@drawWithContent.drawContent()
        },
    )
    val canvas =
        rememberCanvasArtwork(
            mediaId = song.id,
            title = song.title,
            artist = song.artists.firstOrNull()?.name,
            isWanted = isMotionWanted,
        )
    Box(
        Modifier.fillMaxSize().drawWithContent {
            val edge = playedFraction() * size.width
            val isRtl = layoutDirection == LayoutDirection.Rtl
            clipRect(left = if (isRtl) size.width - edge else 0f, right = if (isRtl) size.width else edge) {
                this@drawWithContent.drawContent()
            }
        },
    ) {
        Image(painter = painter, contentDescription = null, contentScale = ContentScale.Crop, modifier = zoom)
        if (isMotionWanted && canvas != null) {
            CanvasArtworkPlayer(
                primaryUrl = canvas.animated,
                fallbackUrl = canvas.videoUrl,
                isPlaying = isPlaying,
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** The picture at a size that stays sharp on a whole screen. */
internal fun String.toFullScreenThumbnail(): String =
    when {
        "googleusercontent.com" in this || "ggpht.com" in this -> substringBefore("=") + "=w1080-h1080-l92-rj"
        "ytimg.com" in this -> replace(Regex("/(hq|mq|sd)?default\\.jpg.*"), "/maxresdefault.jpg")
        else -> this
    }

@Composable
private fun CoverHeader(state: CoverPlayerState, actions: CoverPlayerActions) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        PlainIconButton(R.drawable.expand_more, stringResource(R.string.close_player), actions.close, iconSize = 28.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        ) {
            Text(stringResource(R.string.now_playing), style = MaterialTheme.typography.titleSmall, color = Color.White)
            if (!state.playingFrom.isNullOrBlank()) {
                Text(
                    text = state.playingFrom,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        PlainIconButton(R.drawable.share, stringResource(R.string.share), actions.share)
    }
}

/**
 * The free part of the cover. Dragging sideways moves the song when the cover is the song bar, and
 * changes the song otherwise. A double tap jumps back or ahead.
 */
@Composable
private fun CoverTouchArea(
    state: CoverPlayerState,
    actions: CoverPlayerActions,
    progress: SongProgress,
    songBar: SongBarStyle,
    canSwipeSongs: Boolean,
    growingSeek: Boolean,
    modifier: Modifier,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentActions by rememberUpdatedState(actions)
    var jumpMs by remember { mutableLongStateOf(0L) }
    var jumpCount by remember { mutableIntStateOf(0) }
    val doubleTap =
        Modifier.pointerInput(isRtl, growingSeek) {
            var lastTap = 0L
            var steps = 1
            detectTapGestures(
                onDoubleTap = { offset ->
                    val now = System.currentTimeMillis()
                    steps = if (growingSeek && now - lastTap < 1000) steps + 1 else 1
                    lastTap = now
                    val isBack = (offset.x < size.width / 2) != isRtl
                    jumpMs = (if (isBack) -5000L else 5000L) * steps
                    jumpCount++
                    currentActions.seekBy(jumpMs)
                },
            )
        }
    val scope = rememberCoroutineScope()
    val pull = remember { Animatable(0f) }
    val sideways =
        when {
            songBar == SongBarStyle.COVER -> Modifier.songSemantics(progress).songDrag(progress) { width -> progress.duration / width.toFloat() }
            canSwipeSongs ->
                Modifier.pointerInput(isRtl) {
                    detectHorizontalDragGestures(
                        onDragCancel = { scope.launch { pull.animateTo(0f, spring()) } },
                        onDragEnd = {
                            val moved = if (isRtl) -pull.value else pull.value
                            if (abs(moved) > 64.dp.toPx()) {
                                if (moved < 0) currentActions.next() else currentActions.previous()
                            }
                            scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.7f)) }
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            scope.launch { pull.snapTo(pull.value + amount) }
                        },
                    )
                }
            else -> Modifier
        }

    Box(modifier.then(doubleTap).then(sideways)) {
        state.error?.let { error ->
            Box(Modifier.align(Alignment.Center).padding(24.dp)) {
                PlaybackError(error = error, retry = actions.retry)
            }
        }
        // Says which song is next while the finger still moves.
        Icon(
            painter = painterResource(if ((pull.value > 0) != isRtl) R.drawable.skip_previous else R.drawable.skip_next),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = (abs(pull.value) / 64.dp.toPx()).coerceIn(0f, 1f)
                    translationX = pull.value * 0.35f
                }
                .size(56.dp),
        )

        var isJumpShown by remember { mutableStateOf(false) }
        LaunchedEffect(jumpCount) {
            if (jumpCount == 0) return@LaunchedEffect
            isJumpShown = true
            delay(800)
            isJumpShown = false
        }
        AnimatedVisibility(isJumpShown, Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
            Text(
                text = (if (jumpMs < 0) "\u2212" else "+") + abs(jumpMs / 1000) + " s",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }

        if (songBar == SongBarStyle.COVER && progress.hasDuration) {
            CoverTimePill(progress, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp))
        }
    }
}

@Composable
private fun CoverPanel(
    state: CoverPlayerState,
    actions: CoverPlayerActions,
    progress: SongProgress,
    base: Color,
    songBar: SongBarStyle,
    sliderStyle: SliderStyle,
    isVisible: Boolean,
    modifier: Modifier,
) {
    val fill =
        remember(base) {
            Brush.verticalGradient(
                listOf(base.atTone(33.0, 30.0).copy(alpha = 0.6f), base.atTone(9.0, 16.0).copy(alpha = 0.82f)),
            )
        }
    Box(modifier.fillMaxWidth().liquidGlass(PanelShape, blurRadius = 18.dp, fill = fill)) {
        if (songBar == SongBarStyle.LIQUID) {
            LiquidFill(
                progress = progress,
                color = base.atTone(46.0, 38.0).copy(alpha = 0.92f),
                isMoving = state.isPlaying && isVisible,
                modifier = Modifier.matchParentSize(),
            )
        }
        Column(Modifier.padding(start = PanelPadding, top = 18.dp, end = PanelPadding, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    val marquee = if (isVisible) Modifier.basicMarquee() else Modifier
                    Text(
                        text = state.song.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 25.sp, lineHeight = 32.sp, letterSpacing = (-0.4).sp),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        modifier = marquee
                            .plainClickable(actions.openAlbum)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(
                        text = state.song.artists.joinToString { it.name },
                        style = MaterialTheme.typography.bodyLarge.copy(letterSpacing = 0.sp),
                        color = Color.White.copy(alpha = 0.86f),
                        maxLines = 1,
                        modifier = marquee.plainClickable(actions.openArtist),
                    )
                    if (state.soundQuality != null) {
                        Text(
                            text = state.soundQuality,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                GlassIconButton(
                    icon = if (state.isLiked) R.drawable.favorite else R.drawable.favorite_border,
                    contentDescription = likeLabel(isLiked = state.isLiked),
                    onClick = actions.toggleLike,
                    size = 50.dp,
                    iconSize = 24.dp,
                    tint = if (state.isLiked) Color(0xFFFF8A90) else Color.White,
                    base = Color.White,
                )
            }

            when (songBar) {
                SongBarStyle.COVER -> Unit
                SongBarStyle.LIQUID -> LiquidGrip(progress, PanelPadding, Modifier.padding(top = 4.dp))
                SongBarStyle.LENS -> LensDial(progress, base.atTone(40.0, 18.0), Modifier.padding(top = 14.dp))
                SongBarStyle.CLASSIC -> {
                    ClassicBar(progress, sliderStyle, isMoving = state.isPlaying && isVisible)
                }
            }

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) {
                PlainIconButton(
                    icon = R.drawable.shuffle,
                    label = shuffleLabel(isShuffleOn = state.isShuffleOn),
                    onClick = actions.toggleShuffle,
                    alpha = if (state.isShuffleOn) 1f else 0.6f,
                    isOn = state.isShuffleOn,
                )
                GlassIconButton(R.drawable.skip_previous, stringResource(R.string.previous_song), actions.previous, size = 60.dp, iconSize = 27.dp, tint = Color.White, base = Color.White, enabled = state.canSkipPrevious)
                PlayButton(state, actions.playPause, ink = base.atTone(14.0, 24.0))
                GlassIconButton(R.drawable.skip_next, stringResource(R.string.next_song), actions.next, size = 60.dp, iconSize = 27.dp, tint = Color.White, base = Color.White, enabled = state.canSkipNext)
                PlainIconButton(
                    icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.repeat_one else R.drawable.repeat,
                    label = repeatModeLabel(state.repeatMode),
                    onClick = actions.toggleRepeat,
                    alpha = if (state.repeatMode == Player.REPEAT_MODE_OFF) 0.6f else 1f,
                    isOn = state.repeatMode != Player.REPEAT_MODE_OFF,
                )
            }

            Spacer(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                LabelButton(R.drawable.queue_music, stringResource(R.string.queue), actions.openQueue)
                if (state.sleepTimerLeftMs == null) {
                    PlainIconButton(R.drawable.bedtime, stringResource(R.string.sleep_timer), actions.openSleepTimer, iconSize = 21.dp)
                } else {
                    LabelButton(R.drawable.bedtime, makeTimeString(state.sleepTimerLeftMs), actions.openSleepTimer)
                }
                LabelButton(R.drawable.lyrics, stringResource(R.string.lyrics), actions.openLyrics)
                PlainIconButton(R.drawable.more_vert, stringResource(R.string.more_options), actions.openMenu)
            }
        }
    }
}

@Composable
private fun ClassicBar(progress: SongProgress, sliderStyle: SliderStyle, isMoving: Boolean) {
    StyledPlaybackSlider(
        sliderStyle = sliderStyle,
        value = progress.fraction,
        valueRange = 0f..1f,
        onValueChange = { progress.dragTo((it * progress.duration).toLong()) },
        onValueChangeFinished = progress::endDrag,
        activeColor = Color.White,
        isPlaying = isMoving,
        modifier = Modifier.padding(top = 10.dp).songSemantics(progress),
    )
    SongTimes(progress)
}

@Composable
private fun PlayButton(state: CoverPlayerState, onClick: () -> Unit, ink: Color) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pressScale(interactionSource)
            .size(76.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) {
        if (state.isLoading) {
            AuralisLoader(size = 34.dp)
        } else {
            Icon(
                painter = painterResource(
                    when {
                        state.hasEnded -> R.drawable.replay
                        state.isPlaying -> R.drawable.pause
                        else -> R.drawable.play
                    },
                ),
                contentDescription = stringResource(if (state.isPlaying) R.string.pause else R.string.play),
                tint = ink,
                modifier = Modifier.size(38.dp),
            )
        }
    }
}

@Composable
private fun PlainIconButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    iconSize: Dp = 23.dp,
    alpha: Float = 1f,
    isOn: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pressScale(interactionSource, pressedScale = 0.84f)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Icon(painterResource(icon), label, tint = Color.White.copy(alpha = alpha), modifier = Modifier.size(iconSize))
        if (isOn) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(4.dp).background(Color.White, CircleShape))
        }
    }
}

@Composable
private fun LabelButton(icon: Int, label: String, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressScale(interactionSource)
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(interactionSource, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
    ) {
        Icon(painterResource(icon), null, tint = Color.White, modifier = Modifier.size(21.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
    }
}

@Composable
private fun Modifier.plainClickable(onClick: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
