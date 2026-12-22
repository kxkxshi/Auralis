package com.pradeep.auralis.share

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import com.pradeep.auralis.BuildConfig
import com.pradeep.auralis.R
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

    /**
     * Opens Snapchat with the picture. With a Snapchat client ID in the build, the snap also gets a
     * tappable link to the song. Returns false when Snapchat can't be opened.
     */
    fun sendToSnapchat(context: Context, image: Uri, songId: String): Boolean {
        val clientId = BuildConfig.SNAPCHAT_CLIENT_ID
        if (clientId.isNotEmpty() && open(context, snapWithLink(context, image, songLink(songId), clientId))) {
            return true
        }
        return open(context, imageIntent(image).setPackage(SNAPCHAT_PACKAGE))
    }

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    /**
     * Snapchat's Creative Kit intent, see https://github.com/Snapchat/creative-kit. That guide leaves
     * out the link; "attachmentUrl" is the extra that Snapchat's own Android SDK (1.13.2) sends.
     */
    private fun snapWithLink(context: Context, image: Uri, link: String, clientId: String): Intent {
        // Snapchat reports back through this. Nothing listens, because the app doesn't use the result.
        val result = PendingIntent.getBroadcast(
            context,
            0,
            Intent("${context.packageName}.SNAPCHAT_SHARE_RESULT").setPackage(context.packageName),
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.grantUriPermission(SNAPCHAT_PACKAGE, image, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return imageIntent(image)
            .setPackage(SNAPCHAT_PACKAGE)
            .setDataAndType(Uri.parse("snapchat://creativekit/preview"), "image/*")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("CLIENT_ID", clientId)
            .putExtra("CLIENT_APP_NAME", context.getString(R.string.app_name))
            .putExtra("attachmentUrl", link)
            .putExtra("RESULT_INTENT", result)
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
