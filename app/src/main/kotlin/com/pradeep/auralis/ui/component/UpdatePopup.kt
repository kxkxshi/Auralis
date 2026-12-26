package com.pradeep.auralis.ui.component

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pradeep.auralis.R
import kotlinx.coroutines.launch

private val LogoGold = Color(0xFFE2BE7E)
private val StageBlack = Color(0xFF0B0608)

/** The logo disc's share of the stage height; the rings use the rest. */
private const val LOGO_SIZE = 0.51f

/** Splits the notes into one entry per line, without bullets or a leading "What's new". */
fun releaseHighlights(notes: String): List<String> =
    notes
        .lines()
        .map { it.trim().trimStart('•', '-', '*').trim() }
        .filterIndexed { index, line ->
            line.isNotEmpty() && !(index == 0 && line.trimEnd(':').equals("What's new", ignoreCase = true))
        }

/** Presents the release on a glowing card, with the logo sending out sound rings. It is compulsory without [onLater]. */
@Composable
fun UpdatePopup(
    versionName: String,
    notes: String,
    onDownload: () -> Unit,
    onLater: (() -> Unit)?,
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
    val highlights = remember(notes) { releaseHighlights(notes) }
    PopupCard(progress = { entrance.value }) { maxHeight ->
        PopupBody {
            // On a short screen the logo shrinks to leave room for the notes.
            LogoStage(height = minOf(240.dp, maxHeight * 0.36f), progress = { entrance.value })
            Text(
                text = "Auralis $versionName",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(if (onLater == null) R.string.update_required else R.string.update_ready),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (highlights.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp)
                        .fillMaxWidth()
                        .glassPanel(RoundedCornerShape(22.dp), base = panelLight())
                        .padding(18.dp),
                ) {
                    highlights.forEach { HighlightRow(it) }
                }
            }
        }
        PopupActions(stringResource(R.string.download), onDownload, onLater)
    }
}

/** Presents a message to everyone who uses the app, in the same style. */
@Composable
fun AnnouncementPopup(
    text: String,
    onClose: () -> Unit,
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
    PopupCard(progress = { entrance.value }) { maxHeight ->
        PopupBody {
            LogoStage(height = minOf(200.dp, maxHeight * 0.3f), progress = { entrance.value })
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
        PopupActions(stringResource(R.string.got_it), onClose, onLater = null)
    }
}

/**
 * An announcement that people can answer with a wish. The server has the same limits on its length.
 *
 * @param onSend returns whether the wish arrived
 */
@Composable
fun WishPopup(
    text: String,
    isSent: Boolean,
    onSend: suspend (name: String, wish: String) -> Boolean,
    onClose: () -> Unit,
) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow))
    }
    val scope = rememberCoroutineScope()
    var isWriting by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var wish by rememberSaveable { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }

    PopupCard(progress = { entrance.value }) { maxHeight ->
        PopupBody {
            LogoStage(
                height = if (isWriting && !isSent) 110.dp else minOf(200.dp, maxHeight * 0.3f),
                progress = { entrance.value },
            )
            Text(
                text = if (isSent) stringResource(R.string.wish_sent) else text,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            if (isWriting && !isSent) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp),
                ) {
                    WishField(name, { name = it }, R.string.wish_name, MAX_WISH_NAME_LENGTH, !isSending)
                    WishField(wish, { wish = it }, R.string.wish_text, MAX_WISH_LENGTH, !isSending, minLines = 3)
                    if (hasFailed) {
                        Text(
                            text = stringResource(R.string.wish_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        when {
            isSent -> PopupActions(stringResource(R.string.got_it), onClose, onLater = null)
            !isWriting -> PopupActions(stringResource(R.string.wish_send_button), { isWriting = true }, onClose)
            else -> PopupActions(
                label = stringResource(if (isSending) R.string.wish_sending else R.string.wish_send),
                onClick = {
                    if (wish.isNotBlank() && !isSending) {
                        isSending = true
                        hasFailed = false
                        scope.launch {
                            hasFailed = !onSend(name, wish)
                            isSending = false
                        }
                    }
                },
                onLater = onClose,
            )
        }
    }
}

private const val MAX_WISH_NAME_LENGTH = 30
private const val MAX_WISH_LENGTH = 200

@Composable
private fun WishField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes label: Int,
    maxLength: Int,
    isEnabled: Boolean,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.codePointCount(0, it.length) <= maxLength) onValueChange(it) },
        label = { Text(stringResource(label)) },
        enabled = isEnabled,
        singleLine = minLines == 1,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LogoStage(
    height: Dp,
    progress: () -> Float,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().height(height).soundRings(progress),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .graphicsLayer {
                    val scale = 0.6f + 0.4f * progress()
                    scaleX = scale
                    scaleY = scale
                }
                .size(height * LOGO_SIZE)
                .clip(CircleShape)
                .logoDisc()
                .border(glassBorder(LogoGold), CircleShape),
        ) {
            Image(
                painter = painterResource(R.drawable.auralis_favicon),
                contentDescription = null,
                modifier = Modifier.fillMaxWidth(0.62f),
            )
        }
    }
}

/** Rings that spread out from the logo as the pop-up opens, then rest. */
@Composable
private fun Modifier.soundRings(progress: () -> Float): Modifier {
    val color = if (isDarkPopup()) LogoGold else MaterialTheme.colorScheme.primary
    return drawBehind {
        val p = progress()
        repeat(3) { i ->
            drawCircle(
                color = color,
                radius = size.height * (LOGO_SIZE / 2f + 0.075f * (i + 1) * p),
                alpha = (0.34f - i * 0.11f) * p.coerceIn(0f, 1f),
                style = Stroke(1.dp.toPx()),
            )
        }
    }
}

/** The dark disc behind the logo, lit in the theme's colours. */
@Composable
private fun Modifier.logoDisc(): Modifier {
    val (warm, cool) = glowColors()
    return drawWithCache {
        val glow = pool(warm, Offset(size.width * 0.15f, size.height * 0.05f), size.maxDimension * 1.15f)
        val edge = pool(cool, Offset(size.width * 1.05f, size.height * 0.85f), size.maxDimension * 0.95f)
        onDrawBehind {
            drawRect(StageBlack)
            drawRect(glow)
            drawRect(edge)
        }
    }
}

/** Light falling on the card from above. */
@Composable
private fun Modifier.cardGlow(): Modifier {
    val (warm, cool) = glowColors()
    val strength = if (isDarkPopup()) 1f else 0.35f
    return drawWithCache {
        val glow = pool(warm.copy(alpha = warm.alpha * strength), Offset(size.width * 0.3f, 0f), size.width * 0.9f)
        val edge = pool(cool.copy(alpha = cool.alpha * strength), Offset(size.width * 0.95f, 0f), size.width * 0.7f)
        onDrawBehind {
            drawRect(glow)
            drawRect(edge)
        }
    }
}

@Composable
private fun PopupCard(
    progress: () -> Float,
    content: @Composable ColumnScope.(maxHeight: Dp) -> Unit,
) {
    val shape = RoundedCornerShape(36.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))
            .padding(horizontal = 24.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .graphicsLayer {
                    val p = progress()
                    alpha = (p * 2f).coerceIn(0f, 1f)
                    scaleX = 0.88f + 0.12f * p
                    scaleY = scaleX
                    translationY = (1f - p) * 48.dp.toPx()
                }
                .widthIn(max = 380.dp)
                .heightIn(max = maxHeight)
                .clip(shape)
                .background(popupSurface())
                .cardGlow()
                .border(glassBorder(), shape),
        ) {
            content(this@BoxWithConstraints.maxHeight)
        }
    }
}

/** The part that scrolls when the notes are long or the screen is short. */
@Composable
private fun ColumnScope.PopupBody(content: @Composable ColumnScope.() -> Unit) =
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
        content = content,
    )

@Composable
private fun PopupActions(label: String, onClick: () -> Unit, onLater: (() -> Unit)?) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .bouncyClickable(pressedScale = 0.96f, onClick = onClick)
                .clip(CircleShape)
                .background(colorScheme.primary)
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent)))
                .heightIn(min = 56.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onPrimary,
            )
        }
        if (onLater == null) {
            Spacer(Modifier.height(12.dp))
            return@Column
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .bouncyClickable(onClick = onLater)
                .heightIn(min = 48.dp)
                .padding(horizontal = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.update_later),
                style = MaterialTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HighlightRow(text: String) {
    val primary = MaterialTheme.colorScheme.primary
    Row {
        // A tiny equaliser, the app's own bullet.
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(16.dp)
                .drawWithCache {
                    val bar = size.width / 5f
                    onDrawBehind {
                        listOf(0.5f, 1f, 0.7f).forEachIndexed { i, h ->
                            drawRoundRect(
                                color = primary,
                                topLeft = Offset(bar * 2f * i, size.height * (1f - h) / 2f),
                                size = Size(bar, size.height * h),
                                cornerRadius = CornerRadius(bar / 2f),
                            )
                        }
                    }
                },
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun panelLight() =
    if (isDarkPopup()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary

@Composable
private fun isDarkPopup() = MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
private fun popupSurface(): Color {
    val colorScheme = MaterialTheme.colorScheme
    return if (isDarkPopup()) {
        colorScheme.primaryContainer.copy(alpha = 0.16f).compositeOver(StageBlack)
    } else {
        colorScheme.surfaceContainerLowest
    }
}

/** Two light colours for the artwork, taken from the current theme. */
@Composable
private fun glowColors(): Pair<Color, Color> {
    val colorScheme = MaterialTheme.colorScheme
    val dark = isDarkPopup()
    val deep = if (dark) colorScheme.primaryContainer else colorScheme.primary
    val light = if (dark) colorScheme.primary else colorScheme.primaryContainer
    return deep.copy(alpha = 0.95f) to light.copy(alpha = 0.38f)
}

private fun pool(color: Color, center: Offset, radius: Float) =
    Brush.radialGradient(
        0f to color,
        0.5f to color.copy(alpha = color.alpha * 0.35f),
        1f to color.copy(alpha = 0f),
        center = center,
        radius = radius,
    )
