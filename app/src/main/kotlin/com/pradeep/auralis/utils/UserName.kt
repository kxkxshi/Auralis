package com.pradeep.auralis.utils

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.Preferences
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.TogetherDisplayNameKey
import com.pradeep.auralis.constants.UserNameKey

/** The longest name that still fits in the greeting. */
const val MAX_USER_NAME_LENGTH = 24

/** One line without extra spaces, cut without splitting an emoji. */
fun cleanUserName(raw: String): String {
    val oneLine = raw.replace(Regex("\\s+"), " ").trim()
    if (oneLine.length <= MAX_USER_NAME_LENGTH) return oneLine
    val end = if (oneLine[MAX_USER_NAME_LENGTH - 1].isHighSurrogate()) MAX_USER_NAME_LENGTH - 1 else MAX_USER_NAME_LENGTH
    return oneLine.take(end).trim()
}

/**
 * The name that friends see in Listen Together: the one chosen there, else the name given to the
 * app, else the phone's model.
 */
fun togetherDisplayName(
    chosenThere: String?,
    userName: String?,
    phoneModel: String?,
    appName: String,
): String =
    sequenceOf(chosenThere, userName, phoneModel)
        .mapNotNull { it?.trim() }
        .firstOrNull { it.isNotEmpty() }
        ?: appName

fun Preferences?.togetherDisplayName(context: Context): String =
    togetherDisplayName(
        chosenThere = this?.get(TogetherDisplayNameKey),
        userName = this?.get(UserNameKey),
        phoneModel = Build.MODEL,
        appName = context.getString(R.string.app_name),
    )
