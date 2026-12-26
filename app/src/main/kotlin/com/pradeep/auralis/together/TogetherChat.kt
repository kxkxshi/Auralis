package com.pradeep.auralis.together

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The longest chat message, in characters. The server has the same limit. */
const val MAX_CHAT_LENGTH = 300

/** Returns the text as it can be sent, or null when it is empty or too long. */
fun chatTextOrNull(text: String): String? =
    text.trim().takeIf { it.isNotEmpty() && it.codePointCount(0, it.length) <= MAX_CHAT_LENGTH }

@Immutable
data class TogetherChatState(
    /** Null while there is no session, or when the server or the host can't pass messages on. */
    val sessionId: String? = null,
    val selfParticipantId: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val unread: Int = 0,
) {
    val isAvailable: Boolean get() = sessionId != null
}

/** The chat of the current session. Messages are only kept here, and are gone when the session ends. */
class TogetherChat {
    private val _state = MutableStateFlow(TogetherChatState())
    val state: StateFlow<TogetherChatState> = _state.asStateFlow()

    @Volatile
    private var isOpen = false

    fun start(sessionId: String, selfParticipantId: String) {
        _state.value = TogetherChatState(sessionId, selfParticipantId)
    }

    fun add(message: ChatMessage) {
        _state.update { state ->
            if (message.sessionId != state.sessionId) return@update state
            val isUnread = !isOpen && message.participantId != state.selfParticipantId
            state.copy(
                messages = (state.messages + message).takeLast(MAX_MESSAGES),
                unread = if (isUnread) state.unread + 1 else state.unread,
            )
        }
    }

    /** While the chat is on screen, new messages count as read. */
    fun setOpen(open: Boolean) {
        isOpen = open
        if (open) _state.update { it.copy(unread = 0) }
    }

    fun clear() {
        _state.value = TogetherChatState()
    }

    private companion object {
        const val MAX_MESSAGES = 300
    }
}

/** Allows [maximum] messages in any [windowMs]. */
class ChatRateLimiter(
    private val maximum: Int,
    private val windowMs: Long = 10_000L,
) {
    private val sentAt = ArrayDeque<Long>()

    @Synchronized
    fun tryAcquire(nowMs: Long): Boolean {
        while (sentAt.isNotEmpty() && nowMs - sentAt.first() >= windowMs) sentAt.removeFirst()
        if (sentAt.size >= maximum) return false
        sentAt.addLast(nowMs)
        return true
    }
}
