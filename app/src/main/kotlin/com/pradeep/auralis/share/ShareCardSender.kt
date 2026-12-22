package com.pradeep.auralis.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object ShareCardSender {
    private const val SNAPCHAT_PACKAGE = "com.snapchat.android"
    private const val KEEP_FILES_MS = 60 * 60 * 1000L

    fun songLink(songId: String) = "https://music.youtube.com/watch?v=$songId"

    /**
     * A page that opens the song in Auralis through `auralis://song?v=`, or offers the app when it
     * isn't installed. Snapchat only accepts web links, and opens a YouTube link in YouTube.
     */
    fun openInAppLink(songId: String) = "https://kxkxshi.github.io/Auralis-Play/song/?v=$songId"

    /** Writes the card to the cache, not the gallery, and removes cards from earlier shares. */
    fun save(context: Context, bitmap: Bitmap): Uri {
        val now = System.currentTimeMillis()
        val folder = File(context.cacheDir, "share_cards").apply { mkdirs() }
        folder.listFiles()?.filter { now - it.lastModified() > KEEP_FILES_MS }?.forEach { it.delete() }
        val file = File(folder, "auralis_$now.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    }

    /**
     * Opens Snapchat with the picture and copies the song link, so it can be pasted with Snapchat's
     * paperclip button. Snapchat no longer shows links that an app attaches to a picture, see
     * https://github.com/Snapchat/creative-kit-sample/issues/80. Returns false when Snapchat can't
     * be opened.
     */
    fun sendToSnapchat(context: Context, image: Uri, songId: String): Boolean {
        val opened = open(context, imageIntent(image).setPackage(SNAPCHAT_PACKAGE))
        if (opened) {
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("", openInAppLink(songId)))
        }
        return opened
    }

    /**
     * Opens Snapchat with only the song link attached, using the address behind Snapchat's own web
     * share button. Snapchat makes the picture itself. Returns false when nothing can open it.
     */
    fun sendLinkToSnapchat(context: Context, songId: String): Boolean {
        val address = Uri.parse("https://www.snapchat.com/scan").buildUpon()
            .appendQueryParameter("attachmentUrl", openInAppLink(songId))
            .build()
        val intent = Intent(Intent.ACTION_VIEW, address)
        return open(context, Intent(intent).setPackage(SNAPCHAT_PACKAGE)) || open(context, intent)
    }

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    fun sendImage(context: Context, image: Uri, songId: String) {
        val intent = imageIntent(image).putExtra(Intent.EXTRA_TEXT, songLink(songId))
        context.startActivity(Intent.createChooser(intent, null))
    }

    fun sendLink(context: Context, songId: String) {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, songLink(songId))
        context.startActivity(Intent.createChooser(intent, null))
    }

    private fun imageIntent(image: Uri) = Intent(Intent.ACTION_SEND)
        .setType("image/*")
        .putExtra(Intent.EXTRA_STREAM, image)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
