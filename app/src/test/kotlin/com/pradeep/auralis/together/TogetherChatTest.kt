package com.pradeep.auralis.together

import com.pradeep.auralis.ui.component.isJustEmoji
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TogetherChatTest {
    private fun message(id: String, from: String = "guest", sessionId: String = "session") =
        ChatMessage(sessionId, id, participantId = from, name = "Asha", isHost = false, text = "Hi")

    @Test
    fun countsUnreadMessagesOfOthersWhileClosed() {
        val chat = TogetherChat()
        chat.start("session", selfParticipantId = "me")
        chat.add(message("1"))
        chat.add(message("2", from = "me"))
        assertEquals(1, chat.state.value.unread)
        chat.setOpen(true)
        chat.add(message("3"))
        assertEquals(0, chat.state.value.unread)
        chat.setOpen(false)
        chat.add(message("4"))
        assertEquals(1, chat.state.value.unread)
        assertEquals(listOf("1", "2", "3", "4"), chat.state.value.messages.map { it.id })
    }

    @Test
    fun forgetsEverythingWhenTheSessionEnds() {
        val chat = TogetherChat()
        chat.start("session", selfParticipantId = "me")
        chat.add(message("1", sessionId = "another"))
        assertTrue(chat.state.value.messages.isEmpty())
        chat.add(message("2"))
        chat.clear()
        assertFalse(chat.state.value.isAvailable)
        chat.add(message("3"))
        assertTrue(chat.state.value.messages.isEmpty())
    }

    @Test
    fun limitsHowFastMessagesAreSent() {
        val limiter = ChatRateLimiter(maximum = 2, windowMs = 100)
        assertTrue(limiter.tryAcquire(0))
        assertTrue(limiter.tryAcquire(50))
        assertFalse(limiter.tryAcquire(99))
        assertTrue(limiter.tryAcquire(100))
        assertFalse(limiter.tryAcquire(149))
    }

    @Test
    fun checksTheTextBeforeSending() {
        assertEquals("Hi", chatTextOrNull(" Hi\n"))
        assertNull(chatTextOrNull("  "))
        assertEquals(MAX_CHAT_LENGTH * 2, chatTextOrNull("🎶".repeat(MAX_CHAT_LENGTH))?.length)
        assertNull(chatTextOrNull("x".repeat(MAX_CHAT_LENGTH + 1)))
    }

    @Test
    fun understandsTheServersMessages() {
        val json = """{"type":"chat_message","sessionId":"s","id":"1","participantId":"p","name":"Ravi","isHost":true,"text":"Hello"}"""
        assertEquals(
            ChatMessage("s", "1", "p", "Ravi", isHost = true, text = "Hello"),
            TogetherJson.json.decodeFromString(TogetherMessage.serializer(), json),
        )
        // A server from before the chat doesn't say anything about it.
        val welcome =
            """{"type":"server_welcome","protocolVersion":1,"sessionId":"s","participantId":"p","role":"GUEST","isPending":false,"settings":{}}"""
        assertFalse((TogetherJson.json.decodeFromString(TogetherMessage.serializer(), welcome) as ServerWelcome).supportsChat)
    }

    @Test
    fun showsAFewEmojiBig() {
        for (text in listOf("❤️", "🔥🔥", "👏🏽", "👩‍🎤")) assertTrue(text, isJustEmoji(text))
        for (text in listOf("Hi 🔥", "नमस्ते", "123", "𠮷", "🔥".repeat(7))) assertFalse(text, isJustEmoji(text))
    }
}
