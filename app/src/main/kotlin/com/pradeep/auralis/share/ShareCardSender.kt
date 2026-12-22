package com.pradeep.auralis.share

import android.content.ActivityNotFoundException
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

    /** Writes the card to the cache, not the gallery, and removes cards from earlier shares. */
    fun save(context: Context, bitmap: Bitmap): Uri {
        val now = System.currentTimeMillis()
        val folder = File(context.cacheDir, "share_cards").apply { mkdirs() }
        folder.listFiles()?.filter { now - it.lastModified() > KEEP_FILES_MS }?.forEach { it.delete() }
        val file = File(folder, "auralis_$now.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
    }

    /** Opens Snapchat with only the picture. Returns false when Snapchat can't be opened. */
    fun sendToSnapchat(context: Context, image: Uri): Boolean = openSnapchat(context, imageIntent(image))

    /**
     * Opens Snapchat with a link to the song and the card from [songPage] on top of it. This is the
     * address behind Snapchat's own web share button. Snapchat no longer shows links that an app
     * sends along with a picture, see https://github.com/Snapchat/creative-kit-sample/issues/80.
     * Returns false when Snapchat can't be opened.
     */
    fun sendToSnapchat(context: Context, songPage: String): Boolean {
        val address = Uri.parse("https://www.snapchat.com/scan").buildUpon()
            .appendQueryParameter("attachmentUrl", songPage)
            .build()
        return openSnapchat(context, Intent(Intent.ACTION_VIEW, address))
    }

    private fun openSnapchat(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.setPackage(SNAPCHAT_PACKAGE))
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
