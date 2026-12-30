/*
 * Auralis - by Pradeep A V A
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import com.pradeep.auralis.ui.component.glassPanel
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.size
import com.pradeep.auralis.ui.utils.resize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import com.pradeep.auralis.R
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import com.pradeep.auralis.together.TogetherParticipant
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import coil3.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.liveRegion
import androidx.annotation.DrawableRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.Box
import androidx.annotation.StringRes
import com.pradeep.auralis.ui.component.PillButton
import com.pradeep.auralis.models.MediaMetadata
import androidx.compose.runtime.key
import com.pradeep.auralis.ui.component.GlassIconButton
import com.pradeep.auralis.ui.component.SettingsGroup
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Spacer
import com.pradeep.auralis.ui.component.RowWhen
import androidx.compose.ui.res.pluralStringResource
import com.pradeep.auralis.ui.component.PreferenceEntry
import androidx.compose.foundation.layout.Column
import com.pradeep.auralis.ui.component.glassBorder
import androidx.compose.ui.layout.ContentScale
import com.pradeep.auralis.ui.component.SwitchRow
import com.pradeep.auralis.ui.component.AuralisLoader
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.pradeep.auralis.ui.component.SettingsLink
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable

/** What everyone in the session hears, with a circle for each person. */
@Composable
internal fun TogetherSongCard(
    song: MediaMetadata,
    participants: List<TogetherParticipant>,
) {
    Box(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(172.dp)
            .clip(RoundedCornerShape(26.dp))
            .border(glassBorder(Color.White), RoundedCornerShape(26.dp)),
    ) {
        AsyncImage(
            model = song.thumbnailUrl?.resize(1080, 1080),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Spacer(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.2f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f))),
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = pluralStringResource(R.plurals.together_listening_to, participants.size, participants.size),
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.86f),
                )
                Text(
                    text = song.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                participants.take(MAX_CIRCLES).forEach { ParticipantCircle(it) }
                val more = participants.size - MAX_CIRCLES
                if (more > 0) LetterCircle("+$more", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

private const val MAX_CIRCLES = 4

@Composable
private fun ParticipantCircle(participant: TogetherParticipant) {
    val letter = participant.name.trim().firstOrNull()?.uppercase() ?: "?"
    val colorScheme = MaterialTheme.colorScheme
    if (participant.isHost) {
        LetterCircle(letter, colorScheme.primary, colorScheme.onPrimary)
    } else {
        LetterCircle(letter, colorScheme.secondary, colorScheme.onSecondary)
    }
}

@Composable
private fun LetterCircle(
    text: String,
    color: Color,
    textColor: Color,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(color)
            .border(2.dp, Color.Black.copy(alpha = 0.45f), CircleShape),
    ) {
        Text(text = text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textColor)
    }
}

/** Says what is going on while there is no session to show yet, or what went wrong. */
@Composable
internal fun TogetherStatusPanel(
    text: String,
    isError: Boolean,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(26.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        if (isError) {
            Icon(
                painter = painterResource(R.drawable.error),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        } else {
            AuralisLoader(size = 22.dp)
        }
        Text(text = text, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
    }
}

/** The code or link of the session and the ways to pass it on. */
@Composable
internal fun TogetherInvitePanel(
    label: String,
    value: String,
    isCode: Boolean,
    onCopy: () -> Unit,
    primaryText: String,
    onPrimary: () -> Unit,
    secondaryText: String,
    onSecondary: () -> Unit,
) {
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .glassPanel(RoundedCornerShape(26.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(text = label, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = value,
                    fontSize = if (isCode) 21.sp else 14.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = if (isCode) 2.4.sp else 0.sp,
                    maxLines = if (isCode) 1 else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            GlassIconButton(
                icon = R.drawable.copy,
                contentDescription = stringResource(R.string.copy),
                onClick = onCopy,
                size = 42.dp,
                iconSize = 18.dp,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 14.dp),
        ) {
            PillButton(primaryText, onPrimary, Modifier.weight(1f), icon = R.drawable.share, filled = true)
            PillButton(secondaryText, onSecondary, Modifier.weight(1f))
        }
    }
}

/** Everyone in the session. The host also gets the buttons to let people in or send them away. */
@Composable
internal fun TogetherParticipantsPanel(
    participants: List<TogetherParticipant>,
    canManage: Boolean,
    needsApproval: Boolean,
    onApprove: (participantId: String, approved: Boolean) -> Unit,
    onKick: (participantId: String) -> Unit,
    onBan: (participantId: String) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.together_participants)) {
        participants.forEach { participant ->
            key(participant.id) {
                val isWaiting = participant.isPending && needsApproval
                PreferenceEntry(
                    title = { Text(participant.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    description =
                        stringResource(
                            when {
                                participant.isHost -> R.string.together_role_host
                                isWaiting -> R.string.together_pending_approval
                                else -> R.string.together_role_guest
                            },
                        ),
                    icon = { ParticipantCircle(participant) },
                    trailingContent =
                        if (!canManage || participant.isHost) {
                            null
                        } else {
                            {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (isWaiting) {
                                        ManageButton(R.drawable.check, R.string.together_let_in) { onApprove(participant.id, true) }
                                        ManageButton(R.drawable.close, R.string.together_turn_away) { onApprove(participant.id, false) }
                                    }
                                    ManageButton(R.drawable.kick, R.string.together_kick) { onKick(participant.id) }
                                    ManageButton(R.drawable.block, R.string.together_ban) { onBan(participant.id) }
                                }
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun ManageButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
) = GlassIconButton(
    icon = icon,
    contentDescription = stringResource(label),
    onClick = onClick,
    size = 40.dp,
    iconSize = 18.dp,
    tint = MaterialTheme.colorScheme.onSurface,
)

/** Two ways to do the same thing, side by side. */
@Composable
private fun TwoChoices(
    first: String,
    second: String,
    isFirst: Boolean,
    onChange: (isFirst: Boolean) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp).selectableGroup(),
    ) {
        PillButton(first, { onChange(true) }, Modifier.weight(1f).semantics { selected = isFirst }, filled = isFirst)
        PillButton(second, { onChange(false) }, Modifier.weight(1f).semantics { selected = !isFirst }, filled = !isFirst)
    }
}

/** Starting a session, and what guests may do in it. */
@Composable
internal fun TogetherHostGroup(
    isOnline: Boolean,
    onOnlineChange: (Boolean) -> Unit,
    canChangeMode: Boolean,
    displayName: String,
    port: Int,
    allowAddTracks: Boolean,
    allowControlPlayback: Boolean,
    requireApproval: Boolean,
    onNameClick: () -> Unit,
    onPortClick: () -> Unit,
    onAllowAddTracksChange: (Boolean) -> Unit,
    onAllowControlPlaybackChange: (Boolean) -> Unit,
    onRequireApprovalChange: (Boolean) -> Unit,
    startButton: (@Composable () -> Unit)?,
) {
    SettingsGroup(title = stringResource(if (startButton != null) R.string.together_welcome_host_title else R.string.together_guest_rules)) {
        if (canChangeMode) {
            TwoChoices(
                first = stringResource(R.string.together_online),
                second = stringResource(R.string.together_lan),
                isFirst = isOnline,
                onChange = onOnlineChange,
            )
            SettingsLink(
                title = stringResource(R.string.together_display_name),
                value = displayName,
                icon = R.drawable.person,
                onClick = onNameClick,
            )
            RowWhen(!isOnline) {
                SettingsLink(
                    title = stringResource(R.string.together_port),
                    value = port.toString(),
                    icon = R.drawable.link,
                    onClick = onPortClick,
                )
            }
        }
        SwitchRow(stringResource(R.string.together_allow_guests_add), allowAddTracks, onAllowAddTracksChange)
        SwitchRow(stringResource(R.string.together_allow_guests_control), allowControlPlayback, onAllowControlPlaybackChange)
        SwitchRow(stringResource(R.string.together_require_approval), requireApproval, onRequireApprovalChange)
        if (startButton != null) {
            Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) { startButton() }
        }
    }
}

/** Joining someone else's session with a code or a link. */
@Composable
internal fun TogetherJoinGroup(
    isCode: Boolean,
    onCodeChange: (Boolean) -> Unit,
    input: String,
    canJoin: Boolean,
    isJoining: Boolean,
    onInputClick: () -> Unit,
    onJoin: () -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.join_session)) {
        TwoChoices(
            first = stringResource(R.string.together_join_code),
            second = stringResource(R.string.together_join_link),
            isFirst = isCode,
            onChange = onCodeChange,
        )
        SettingsLink(
            title = input.trim().ifBlank {
                stringResource(if (isCode) R.string.together_join_code_hint else R.string.together_join_link_hint)
            },
            icon = R.drawable.input,
            onClick = { if (!isJoining) onInputClick() },
        )
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            PillButton(
                text = stringResource(if (isJoining) R.string.connecting else R.string.join),
                icon = R.drawable.join,
                onClick = onJoin,
                enabled = canJoin && !isJoining,
                filled = canJoin && !isJoining,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
