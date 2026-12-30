package com.pradeep.auralis.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pradeep.auralis.R
import com.pradeep.auralis.together.ChatMessage
import com.pradeep.auralis.together.MAX_CHAT_LENGTH
import com.pradeep.auralis.together.TogetherChatState

private val QuickReactions = listOf("❤️", "🔥", "😂", "👏", "🎶", "😮")

/** Opens the chat, and shows its last message and how many are new. */
@Composable
fun TogetherChatCard(
    state: TogetherChatState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val last = state.messages.lastOrNull()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        SettingsIcon(R.drawable.chat)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(R.string.together_chat), fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
            Text(
                text = last?.let { "${nameOf(it, state)}: ${it.text}" } ?: stringResource(R.string.together_chat_empty),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (last == null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TabBadge(state.unread)
    }
}

/**
 * The chat of the current session.
 *
 * @param onSend returns false when the message wasn't sent, so that it stays in the text field
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TogetherChatSheet(
    state: TogetherChatState,
    onSend: (String) -> Boolean,
    onOpenChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    DisposableEffect(Unit) {
        onOpenChange(true)
        onDispose { onOpenChange(false) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = glassSheetColor(),
    ) {
        Column(modifier = Modifier.imePadding().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
            Text(
                text = stringResource(R.string.together_chat),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            ChatMessages(state, Modifier.weight(1f, fill = false))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                QuickReactions.forEach { emoji ->
                    TextButton(onClick = { onSend(emoji) }, modifier = Modifier.weight(1f)) {
                        Text(text = emoji, fontSize = 22.sp, maxLines = 1)
                    }
                }
            }
            ChatInput(onSend)
        }
    }
}

@Composable
private fun ChatMessages(state: TogetherChatState, modifier: Modifier) {
    val height = LocalConfiguration.current.screenHeightDp.dp * 0.5f
    if (state.messages.isEmpty()) {
        Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxWidth().heightIn(min = height)) {
            Text(
                text = stringResource(R.string.together_chat_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp),
            )
        }
        return
    }

    val messages = state.messages.asReversed()
    val listState = rememberLazyListState()
    val newest = messages.first()
    LaunchedEffect(newest.id) {
        // Don't pull someone away from older messages, unless they just wrote something.
        if (listState.firstVisibleItemIndex <= 2 || newest.participantId == state.selfParticipantId) {
            listState.animateScrollToItem(0)
        }
    }
    LazyColumn(
        state = listState,
        reverseLayout = true,
        verticalArrangement = Arrangement.Bottom,
        modifier = modifier.fillMaxWidth().heightIn(min = height),
    ) {
        itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
            val previous = messages.getOrNull(index + 1)
            ChatBubble(
                message = message,
                name = nameOf(message, state),
                isMine = message.participantId == state.selfParticipantId,
                showsName = previous?.participantId != message.participantId,
            )
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage, name: String, isMine: Boolean, showsName: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth().padding(top = if (showsName) 12.dp else 4.dp),
    ) {
        if (showsName) {
            Text(
                text = if (message.isHost) "$name · ${stringResource(R.string.together_role_host)}" else name,
                style = MaterialTheme.typography.labelMedium,
                color = if (message.isHost) colorScheme.primary else colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (isJustEmoji(message.text)) {
            Text(text = message.text, fontSize = 40.sp, lineHeight = 48.sp, modifier = Modifier.padding(horizontal = 4.dp))
        } else {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isMine) colorScheme.onPrimary else colorScheme.onSurface,
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .then(
                        if (isMine) {
                            Modifier.clip(RoundedCornerShape(22.dp)).background(colorScheme.primary)
                        } else {
                            Modifier.glassPanel(RoundedCornerShape(22.dp))
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun ChatInput(onSend: (String) -> Boolean) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = { if (onSend(text)) text = "" }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { if (it.codePointCount(0, it.length) <= MAX_CHAT_LENGTH) text = it },
            placeholder = { Text(stringResource(R.string.together_chat_hint)) },
            maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { send() }),
            shape = RoundedCornerShape(26.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                focusedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f),
                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f),
            ),
            modifier = Modifier.weight(1f),
        )
        FilledIconButton(
            onClick = send,
            enabled = text.isNotBlank(),
            shape = CircleShape,
            modifier = Modifier.size(52.dp),
        ) {
            Icon(painterResource(R.drawable.send), stringResource(R.string.together_chat_send))
        }
    }
}

@Composable
private fun nameOf(message: ChatMessage, state: TogetherChatState): String =
    if (message.participantId == state.selfParticipantId) stringResource(R.string.together_chat_you) else message.name

/** Whether a message is only a few emoji, which look better big. */
internal fun isJustEmoji(text: String): Boolean {
    val symbols = text.codePoints().toArray().filterNot { it == VARIATION_SELECTOR || it == JOINER || it in SKIN_TONES }
    return symbols.size in 1..6 && symbols.all { it in EMOJI || Character.getType(it) == Character.OTHER_SYMBOL.toInt() }
}

private val EMOJI = 0x1F000..0x1FAFF
private const val VARIATION_SELECTOR = 0xFE0F
private const val JOINER = 0x200D
private val SKIN_TONES = 0x1F3FB..0x1F3FF
