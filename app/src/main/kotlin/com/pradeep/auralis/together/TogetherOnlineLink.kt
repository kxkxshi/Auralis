package com.pradeep.auralis.together

/** Links that join an online session: a web address to share, and the app link its page opens. */
object TogetherOnlineLink {
    private const val CODE = "([A-Za-z2-9]{10})"
    private val LINK =
        Regex("(?:https://(?:www\\.)?auralisplay\\.me/join/|auralis://join/?\\?code=)$CODE/?", RegexOption.IGNORE_CASE)

    fun encode(code: String): String = "${TogetherOnlineEndpoint.WEBSITE_URL}/join/$code"

    /** Returns the session code in [raw], or null when it isn't a join link. */
    fun decode(raw: String): String? = LINK.matchEntire(raw.trim())?.groupValues?.get(1)?.uppercase()
}
