/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil3.annotation.ExperimentalCoilApi
import coil3.imageLoader
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.MaxCanvasCacheSizeKey
import com.pradeep.auralis.constants.MaxImageCacheSizeKey
import com.pradeep.auralis.constants.MaxSongCacheSizeKey
import com.pradeep.auralis.constants.SmartTrimmerKey
import com.pradeep.auralis.extensions.directorySizeBytes
import com.pradeep.auralis.extensions.tryOrNull
import com.pradeep.auralis.ui.component.ActionPromptDialog
import com.pradeep.auralis.ui.component.Choice
import com.pradeep.auralis.ui.component.LocalMenuState
import com.pradeep.auralis.ui.component.PreferenceEntry
import com.pradeep.auralis.ui.component.SettingsGroup
import com.pradeep.auralis.ui.component.SettingsLink
import com.pradeep.auralis.ui.component.SettingsPage
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.ui.component.showChoices
import com.pradeep.auralis.ui.player.CanvasArtworkPlaybackCache
import com.pradeep.auralis.ui.utils.formatFileSize
import com.pradeep.auralis.utils.rememberPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoilApi::class)
@Composable
fun StorageSettings(
    navController: NavController,
) {
    val context = LocalContext.current
    val imageDiskCache = context.imageLoader.diskCache ?: return
    val playerCache = LocalPlayerConnection.current?.service?.playerCache ?: return
    val downloadCache = LocalPlayerConnection.current?.service?.downloadCache ?: return
    
    val downloadCacheDir = remember { context.filesDir.resolve("download") }
    val playerCacheDir = remember { context.filesDir.resolve("exoplayer") }

    val coroutineScope = rememberCoroutineScope()
    val (smartTrimmer, onSmartTrimmerChange) = rememberPreference(
        key = SmartTrimmerKey,
        defaultValue = false
    )
    val (maxImageCacheSize, onMaxImageCacheSizeChange) = rememberPreference(
        key = MaxImageCacheSizeKey,
        defaultValue = 512
    )
    val (maxSongCacheSize, onMaxSongCacheSizeChange) = rememberPreference(
        key = MaxSongCacheSizeKey,
        defaultValue = 1024
    )
    val (maxCanvasCacheSize, onMaxCanvasCacheSizeChange) = rememberPreference(
        key = MaxCanvasCacheSizeKey,
        defaultValue = 256,
    )
    var clearCacheDialog by remember { mutableStateOf(false) }
    var clearDownloads by remember { mutableStateOf(false) }
    var clearImageCacheDialog by remember { mutableStateOf(false) }
    var clearCanvasCacheDialog by remember { mutableStateOf(false) }

    var showSongCacheSizeDialog by remember { mutableStateOf(false) }
    var showImageCacheSizeDialog by remember { mutableStateOf(false) }
    var showCanvasCacheSizeDialog by remember { mutableStateOf(false) }

    var imageCacheSize by remember { mutableStateOf(imageDiskCache.size) }
    var playerCacheSize by remember { mutableStateOf(0L) }
    var downloadCacheSize by remember { mutableStateOf(0L) }
    var canvasCacheSize by remember { mutableStateOf(CanvasArtworkPlaybackCache.size()) }
    
    val imageCacheProgress by animateFloatAsState(
        targetValue = if (imageDiskCache.maxSize > 0) {
            (imageCacheSize.toFloat() / imageDiskCache.maxSize).coerceIn(0f, 1f)
        } else 0f,
        label = "imageCacheProgress",
    )
    val maxSongCacheSizeBytes = if (maxSongCacheSize > 0) maxSongCacheSize * 1024 * 1024L else 0L
    val playerCacheProgress by animateFloatAsState(
        targetValue = if (maxSongCacheSizeBytes > 0) {
            (playerCacheSize.toFloat() / maxSongCacheSizeBytes).coerceIn(0f, 1f)
        } else 0f,
        label = "playerCacheProgress",
    )
    val canvasCacheProgress by animateFloatAsState(
        targetValue = if (maxCanvasCacheSize > 0) {
            (canvasCacheSize.toFloat() / maxCanvasCacheSize).coerceIn(0f, 1f)
        } else 0f,
        label = "canvasCacheProgress",
    )

    val isSmartTrimmerAvailable = maxImageCacheSize != 0 || maxSongCacheSize != 0
    LaunchedEffect(isSmartTrimmerAvailable) {
        if (!isSmartTrimmerAvailable && smartTrimmer) onSmartTrimmerChange(false)
    }

    LaunchedEffect(maxImageCacheSize) {
        if (maxImageCacheSize == 0) {
            coroutineScope.launch(Dispatchers.IO) {
                imageDiskCache.clear()
                com.pradeep.auralis.utils.ArtworkStorage.clear(context)
            }
        }
    }
    LaunchedEffect(maxSongCacheSize) {
        if (maxSongCacheSize == 0) {
            coroutineScope.launch(Dispatchers.IO) {
                playerCache.keys.forEach { key ->
                    playerCache.removeResource(key)
                }
            }
        }
    }
    LaunchedEffect(maxCanvasCacheSize) {
        CanvasArtworkPlaybackCache.setMaxSize(maxCanvasCacheSize)
        if (maxCanvasCacheSize == 0) {
            CanvasArtworkPlaybackCache.clear()
        }
    }

    LaunchedEffect(imageDiskCache) {
        while (isActive) {
            delay(500)
            imageCacheSize = imageDiskCache.size
        }
    }
    LaunchedEffect(playerCache, playerCacheDir) {
        while (isActive) {
            delay(500)
            playerCacheSize =
                withContext(Dispatchers.IO) {
                    val cacheSpace = tryOrNull { playerCache.cacheSpace } ?: 0L
                    if (cacheSpace == 0L) playerCacheDir.directorySizeBytes() else cacheSpace
                }
        }
    }
    LaunchedEffect(downloadCache, downloadCacheDir) {
        while (isActive) {
            delay(500)
            downloadCacheSize =
                withContext(Dispatchers.IO) {
                    val cacheSpace = tryOrNull { downloadCache.cacheSpace } ?: 0L
                    if (cacheSpace == 0L) downloadCacheDir.directorySizeBytes() else cacheSpace
                }
        }
    }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(500)
            canvasCacheSize = CanvasArtworkPlaybackCache.size()
        }
    }

    if (clearDownloads) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_all_downloads),
            onDismiss = { clearDownloads = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) {
                    downloadCache.keys.forEach { key ->
                        downloadCache.removeResource(key)
                    }
                }
                clearDownloads = false
            },
            onCancel = { clearDownloads = false },
            content = { Text(text = stringResource(R.string.clear_downloads_dialog)) }
        )
    }

    if (clearCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_song_cache),
            onDismiss = { clearCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) {
                    playerCache.keys.forEach { key ->
                        playerCache.removeResource(key)
                    }
                }
                clearCacheDialog = false
            },
            onCancel = { clearCacheDialog = false },
            content = { Text(text = stringResource(R.string.clear_song_cache_dialog)) }
        )
    }

    if (clearImageCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_image_cache),
            onDismiss = { clearImageCacheDialog = false },
            onConfirm = {
                coroutineScope.launch(Dispatchers.IO) {
                    imageDiskCache.clear()
                    com.pradeep.auralis.utils.ArtworkStorage.clear(context)
                }
                clearImageCacheDialog = false
            },
            onCancel = { clearImageCacheDialog = false },
            content = { Text(text = stringResource(R.string.clear_image_cache_dialog)) }
        )
    }

    if (clearCanvasCacheDialog) {
        ActionPromptDialog(
            title = stringResource(R.string.clear_canvas_cache),
            onDismiss = { clearCanvasCacheDialog = false },
            onConfirm = {
                CanvasArtworkPlaybackCache.clear()
                clearCanvasCacheDialog = false
            },
            onCancel = { clearCanvasCacheDialog = false },
            content = { Text(text = stringResource(R.string.clear_canvas_cache_dialog)) }
        )
    }

    val menuState = LocalMenuState.current
    val maxTitle = stringResource(R.string.max_cache_size)
    val off = stringResource(R.string.disable)
    val unlimited = stringResource(R.string.unlimited)

    fun sizeName(megabytes: Int) =
        when (megabytes) {
            0 -> off
            -1 -> unlimited
            else -> formatFileSize(megabytes * 1024 * 1024L)
        }

    val megabytes = listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192)
    val canvasChoices =
        listOf(0, 64, 128, 256, 512, 1024).map {
            Choice(it, if (it == 0) off else stringResource(R.string.canvas_cache_items, it))
        }

    SettingsPage(title = stringResource(R.string.storage), navController = navController) {
        SettingsGroup {
            SwitchRow(
                title = stringResource(R.string.smart_trimmer),
                description = stringResource(R.string.smart_trimmer_description),
                checked = smartTrimmer && isSmartTrimmerAvailable,
                onCheckedChange = onSmartTrimmerChange,
                enabled = isSmartTrimmerAvailable,
            )
        }

        StorageGroup(
            title = stringResource(R.string.downloaded_songs),
            used = stringResource(R.string.size_used, formatFileSize(downloadCacheSize)),
            clearText = stringResource(R.string.clear_all_downloads),
            onClear = { clearDownloads = true },
        )
        StorageGroup(
            title = stringResource(R.string.song_cache),
            used =
                if (maxSongCacheSize == -1) {
                    stringResource(R.string.size_used, formatFileSize(playerCacheSize))
                } else {
                    "${formatFileSize(playerCacheSize)} / ${formatFileSize(maxSongCacheSize * 1024 * 1024L)}"
                },
            progress = playerCacheProgress.takeIf { maxSongCacheSize > 0 },
            max = sizeName(maxSongCacheSize),
            onMaxClick = {
                val choices = (megabytes + -1).map { Choice(it, sizeName(it)) }
                menuState.showChoices(maxTitle, choices, maxSongCacheSize, onMaxSongCacheSizeChange)
            },
            clearText = stringResource(R.string.clear_song_cache),
            onClear = { clearCacheDialog = true },
        )
        StorageGroup(
            title = stringResource(R.string.image_cache),
            used =
                if (maxImageCacheSize > 0) {
                    "${formatFileSize(imageCacheSize)} / ${formatFileSize(imageDiskCache.maxSize)}"
                } else {
                    off
                },
            progress = imageCacheProgress.takeIf { maxImageCacheSize > 0 },
            max = sizeName(maxImageCacheSize),
            onMaxClick = {
                val choices = megabytes.map { Choice(it, sizeName(it)) }
                menuState.showChoices(maxTitle, choices, maxImageCacheSize, onMaxImageCacheSizeChange)
            },
            clearText = stringResource(R.string.clear_image_cache),
            onClear = { clearImageCacheDialog = true },
        )
        StorageGroup(
            title = stringResource(R.string.canvas_cache),
            used = if (maxCanvasCacheSize > 0) "$canvasCacheSize / $maxCanvasCacheSize" else off,
            progress = canvasCacheProgress.takeIf { maxCanvasCacheSize > 0 },
            max = canvasChoices.firstOrNull { it.value == maxCanvasCacheSize }?.title ?: "$maxCanvasCacheSize",
            onMaxClick = { menuState.showChoices(maxTitle, canvasChoices, maxCanvasCacheSize, onMaxCanvasCacheSizeChange) },
            clearText = stringResource(R.string.clear_canvas_cache),
            onClear = { clearCanvasCacheDialog = true },
        )
    }
}

/** How much one kind of file takes, how much it may take, and the row that removes it. */
@Composable
private fun StorageGroup(
    title: String,
    used: String,
    clearText: String,
    onClear: () -> Unit,
    progress: Float? = null,
    max: String? = null,
    onMaxClick: () -> Unit = {},
) {
    val color = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    SettingsGroup(title) {
        PreferenceEntry(
            title = { Text(stringResource(R.string.space_used)) },
            value = used,
            content = {
                if (progress != null) {
                    Spacer(
                        Modifier.padding(vertical = 6.dp).fillMaxWidth().height(6.dp).drawBehind {
                            val corner = CornerRadius(size.height / 2)
                            val done = size.width * progress
                            val isRtl = layoutDirection == LayoutDirection.Rtl
                            drawRoundRect(trackColor, cornerRadius = corner)
                            if (progress > 0f) {
                                drawRoundRect(
                                    color,
                                    topLeft = Offset(if (isRtl) size.width - done else 0f, 0f),
                                    size = size.copy(width = done),
                                    cornerRadius = corner,
                                )
                            }
                        },
                    )
                }
            },
        )
        if (max != null) SettingsLink(stringResource(R.string.max_cache_size), onMaxClick, value = max)
        SettingsLink(clearText, onClear)
    }
}
