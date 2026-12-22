package com.pradeep.auralis.ui.menu

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.pradeep.auralis.LocalDatabase
import com.pradeep.auralis.R
import com.pradeep.auralis.di.LyricsHelperEntryPoint
import com.pradeep.auralis.models.MediaMetadata
import com.pradeep.auralis.share.LyricsSelection
import com.pradeep.auralis.share.ShareCardContent
import com.pradeep.auralis.share.ShareCardRenderer
import com.pradeep.auralis.share.ShareCardSender
import com.pradeep.auralis.share.ShareCardTheme
import com.pradeep.auralis.ui.component.MenuState
import com.pradeep.auralis.ui.utils.resize
import com.pradeep.auralis.utils.reportException
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opens the share sheet for a song, with [lyrics] already on the card if any are given. */
fun MenuState.showShareSong(mediaMetadata: MediaMetadata, lyrics: List<String> = emptyList()) {
    show(expanded = true) {
        ShareSongMenu(mediaMetadata, lyrics, onDismiss = ::dismiss)
    }
}

@Composable
private fun ShareSongMenu(
    mediaMetadata: MediaMetadata,
    initialLyrics: List<String>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val database = LocalDatabase.current
    val scope = rememberCoroutineScope()

    var cover by remember { mutableStateOf<Bitmap?>(null) }
    var coverTheme by remember { mutableStateOf<ShareCardTheme?>(null) }
    var theme by remember { mutableStateOf(ShareCardTheme.Blur) }
    // null while the lyrics are loading
    var lines by remember { mutableStateOf<List<String>?>(null) }
    var selected by remember { mutableStateOf(emptySet<Int>()) }
    var isPickingLyrics by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var isShowingSnapchatSteps by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }

    val logo = remember {
        ContextCompat.getDrawable(context, R.drawable.auralis_favicon)?.toBitmap(96, 96)
    }

    LaunchedEffect(mediaMetadata.id) {
        val request = ImageRequest.Builder(context)
            .data(mediaMetadata.thumbnailUrl?.resize(1080, 1080))
            .allowHardware(false)
            .build()
        val bitmap = context.imageLoader.execute(request).image?.toBitmap() ?: return@LaunchedEffect
        val color = withContext(Dispatchers.Default) {
            val palette = Palette.from(bitmap).generate()
            (palette.vibrantSwatch ?: palette.dominantSwatch)?.rgb
        }
        coverTheme = color?.let(ShareCardTheme::fromCoverColor)
        cover = bitmap
    }

    LaunchedEffect(mediaMetadata.id) {
        val loaded = try {
            withContext(Dispatchers.IO) {
                val raw = database.lyrics(mediaMetadata.id).first()?.lyrics
                    ?: EntryPointAccessors
                        .fromApplication(context.applicationContext, LyricsHelperEntryPoint::class.java)
                        .lyricsHelper()
                        .getLyrics(mediaMetadata)
                LyricsSelection.lines(raw)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            reportException(e)
            emptyList()
        }
        selected = LyricsSelection.indicesOf(loaded, initialLyrics)
        lines = loaded
    }

    // Until the lyrics are loaded, the card shows the lines the person already picked.
    val cardLyrics = lines?.let { all -> selected.sorted().map { all[it] } } ?: initialLyrics
    val content = ShareCardContent(
        title = mediaMetadata.title,
        artist = mediaMetadata.artists.joinToString { it.name },
        lyrics = cardLyrics,
        cover = cover,
        logo = logo,
        appName = stringResource(R.string.app_name),
    )

    LaunchedEffect(content, theme) {
        preview = withContext(Dispatchers.Default) { ShareCardRenderer.renderCard(content, theme) }
    }

    fun share(render: (ShareCardContent, ShareCardTheme) -> Bitmap, send: (Uri) -> Boolean) {
        if (isSharing) return
        isSharing = true
        scope.launch {
            try {
                val uri = withContext(Dispatchers.IO) {
                    ShareCardSender.save(context, render(content, theme))
                }
                if (send(uri)) onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reportException(e)
                Toast.makeText(context, R.string.share_card_failed, Toast.LENGTH_SHORT).show()
            } finally {
                isSharing = false
            }
        }
    }

    if (isPickingLyrics) {
        LyricsPicker(
            lines = lines,
            selected = selected,
            onToggle = { index ->
                val updated = LyricsSelection.toggle(selected, index)
                if (updated == null) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.share_lyrics_limit, LyricsSelection.MAX_LINES),
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    selected = updated
                }
            },
            onClear = { selected = emptySet() },
            onDone = { isPickingLyrics = false },
        )
        return
    }

    if (isShowingSnapchatSteps) {
        SnapchatStepsDialog(
            onDismiss = { isShowingSnapchatSteps = false },
            onOpen = {
                isShowingSnapchatSteps = false
                share(ShareCardRenderer::renderStory) { uri ->
                    ShareCardSender.sendToSnapchat(context, uri, mediaMetadata.id).also { opened ->
                        if (!opened) {
                            Toast.makeText(context, R.string.snapchat_not_installed, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            preview?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = stringResource(R.string.share_card_preview),
                    modifier = Modifier.fillMaxSize(),
                )
            } ?: CircularProgressIndicator()
        }

        Spacer(Modifier.height(20.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            (listOfNotNull(coverTheme) + ShareCardTheme.presets).forEach { option ->
                ThemeSwatch(option, isSelected = option == theme, onClick = { theme = option })
            }
        }

        Spacer(Modifier.height(20.dp))

        OutlinedButton(onClick = { isPickingLyrics = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(
                    if (cardLyrics.isEmpty()) R.string.share_add_lyrics else R.string.share_change_lyrics,
                ),
            )
        }

        Button(
            enabled = !isSharing,
            onClick = { isShowingSnapchatSteps = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.share_to_snapchat))
        }

        OutlinedButton(
            onClick = {
                if (ShareCardSender.sendLinkToSnapchat(context, mediaMetadata.id)) {
                    onDismiss()
                } else {
                    Toast.makeText(context, R.string.snapchat_not_installed, Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.share_link_to_snapchat))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                enabled = !isSharing,
                onClick = {
                    share(ShareCardRenderer::renderCard) { uri ->
                        ShareCardSender.sendImage(context, uri, mediaMetadata.id)
                        true
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.share_as_image))
            }
            OutlinedButton(
                onClick = {
                    ShareCardSender.sendLink(context, mediaMetadata.id)
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.share_link))
            }
        }
    }
}

/** Snapchat won't attach the link by itself, so this says how to add it before Snapchat covers the app. */
@Composable
private fun SnapchatStepsDialog(onDismiss: () -> Unit, onOpen: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.snapchat_steps_title)) },
        text = { Text(stringResource(R.string.snapchat_steps)) },
        confirmButton = {
            Button(onClick = onOpen) { Text(stringResource(R.string.snapchat_steps_open)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun ThemeSwatch(theme: ShareCardTheme, isSelected: Boolean, onClick: () -> Unit) {
    val name = stringResource(themeName(theme))
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = CircleShape,
            )
            .padding(5.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color(theme.topColor), Color(theme.bottomColor))))
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
    ) {
        Text("Aa", color = Color(theme.textColor), fontWeight = FontWeight.Bold)
    }
}

@StringRes
private fun themeName(theme: ShareCardTheme): Int = when (theme.id) {
    "blur" -> R.string.share_theme_blur
    "midnight" -> R.string.share_theme_midnight
    "violet" -> R.string.share_theme_violet
    "sunset" -> R.string.share_theme_sunset
    "ocean" -> R.string.share_theme_ocean
    "forest" -> R.string.share_theme_forest
    "light" -> R.string.share_theme_light
    else -> R.string.share_theme_cover
}

@Composable
private fun LyricsPicker(
    lines: List<String>?,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.share_pick_lines, LyricsSelection.MAX_LINES),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(enabled = selected.isNotEmpty(), onClick = onClear) {
                Text(stringResource(R.string.share_clear_lines))
            }
        }

        Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                lines == null -> CircularProgressIndicator()
                lines.isEmpty() -> Text(stringResource(R.string.lyrics_not_found))
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(lines) { index, line ->
                        val isSelected = index in selected
                        Text(
                            text = line,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                )
                                .toggleable(value = isSelected, role = Role.Checkbox) { onToggle(index) }
                                .padding(12.dp),
                        )
                    }
                }
            }
        }

        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Text(stringResource(R.string.share_lyrics_done))
        }
    }
}
