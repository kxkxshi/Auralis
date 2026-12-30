/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */

package com.pradeep.auralis.ui.screens.settings

import androidx.compose.ui.unit.sp
import com.pradeep.auralis.ui.component.PillButton
import com.pradeep.auralis.ui.component.PageTitle
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pradeep.auralis.LocalPlayerAwareWindowInsets
import com.pradeep.auralis.LocalPlayerConnection
import com.pradeep.auralis.R
import com.pradeep.auralis.constants.TogetherAllowGuestsToAddTracksKey
import com.pradeep.auralis.constants.TogetherAllowGuestsToControlPlaybackKey
import com.pradeep.auralis.constants.TogetherDefaultPortKey
import com.pradeep.auralis.constants.TogetherDisplayNameKey
import com.pradeep.auralis.constants.TogetherLastJoinLinkKey
import com.pradeep.auralis.constants.TogetherRequireHostApprovalToJoinKey
import com.pradeep.auralis.constants.TogetherWelcomeShownKey
import com.pradeep.auralis.constants.UserNameKey
import com.pradeep.auralis.together.TogetherChatState
import com.pradeep.auralis.together.TogetherLink
import com.pradeep.auralis.together.TogetherOnlineLink
import com.pradeep.auralis.together.TogetherRole
import com.pradeep.auralis.together.TogetherRoomSettings
import com.pradeep.auralis.together.TogetherSessionState
import com.pradeep.auralis.ui.component.LocalMainTab
import com.pradeep.auralis.ui.component.ScrollToTopEffect
import com.pradeep.auralis.ui.component.TextFieldDialog
import com.pradeep.auralis.ui.component.TogetherChatCard
import com.pradeep.auralis.ui.component.TogetherChatSheet
import com.pradeep.auralis.utils.RemoteFeature
import com.pradeep.auralis.utils.RemoteSettings
import com.pradeep.auralis.utils.rememberPreference
import com.pradeep.auralis.utils.togetherDisplayName
import kotlinx.coroutines.flow.MutableStateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicTogetherScreen(navController: NavController) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current

    val (welcomeShown, setWelcomeShown) = rememberPreference(TogetherWelcomeShownKey, false)
    var welcomeDismissedThisSession by rememberSaveable { mutableStateOf(false) }
    // The tab is composed before anyone opens it.
    val showWelcome = LocalMainTab.current.isVisible && !welcomeShown && !welcomeDismissedThisSession

    if (showWelcome) {
        WelcomeDialog(
            onGotIt = { dontShowAgain ->
                welcomeDismissedThisSession = true
                if (dontShowAgain) setWelcomeShown(true)
            },
            onDismiss = { welcomeDismissedThisSession = true },
        )
    }

    val (chosenName, setChosenName) = rememberPreference(TogetherDisplayNameKey, defaultValue = "")
    val userName by rememberPreference(UserNameKey, defaultValue = "")
    val displayName = togetherDisplayName(chosenName, userName, Build.MODEL, stringResource(R.string.app_name))
    val (port, setPort) = rememberPreference(TogetherDefaultPortKey, defaultValue = 42117)
    val (allowAddTracks, setAllowAddTracksRaw) = rememberPreference(TogetherAllowGuestsToAddTracksKey, defaultValue = true)
    val (allowControlPlayback, setAllowControlPlaybackRaw) = rememberPreference(TogetherAllowGuestsToControlPlaybackKey, defaultValue = false)
    val (requireApproval, setRequireApprovalRaw) = rememberPreference(TogetherRequireHostApprovalToJoinKey, defaultValue = false)
    val (lastJoinLink, setLastJoinLink) = rememberPreference(TogetherLastJoinLinkKey, defaultValue = "")

    val sessionStateFlow =
        remember(playerConnection) {
            playerConnection?.service?.togetherSessionState ?: MutableStateFlow(TogetherSessionState.Idle)
        }
    val sessionState by sessionStateFlow.collectAsState()

    val isHosting = sessionState is TogetherSessionState.Hosting || sessionState is TogetherSessionState.HostingOnline
    val isJoining = sessionState is TogetherSessionState.Joining || sessionState is TogetherSessionState.JoiningOnline
    val isHostRole =
        when (val state = sessionState) {
            is TogetherSessionState.Hosting,
            is TogetherSessionState.HostingOnline,
                -> true
            is TogetherSessionState.Joined -> state.role is TogetherRole.Host
            else -> false
        }
    val isCreatingSessionLoading =
        when (val state = sessionState) {
            TogetherSessionState.StartingOnline -> true
            is TogetherSessionState.Hosting -> state.roomState == null
            is TogetherSessionState.HostingOnline -> state.roomState == null
            else -> false
        }
    val isJoinedAsGuest =
        when (val state = sessionState) {
            is TogetherSessionState.Joined -> state.role is TogetherRole.Guest
            else -> false
        }
    val isWaitingApproval =
        when (val state = sessionState) {
            is TogetherSessionState.Joined -> {
                state.role is TogetherRole.Guest &&
                    state.roomState.participants
                        .firstOrNull { it.id == state.selfParticipantId }
                        ?.isPending == true
            }
            else -> false
        }
    val disableJoinUi = isHostRole || isCreatingSessionLoading || isJoinedAsGuest

    var showNameDialog by rememberSaveable { mutableStateOf(false) }
    var showPortDialog by rememberSaveable { mutableStateOf(false) }
    var showJoinDialog by rememberSaveable { mutableStateOf(false) }

    val hostingOnline = sessionState as? TogetherSessionState.HostingOnline
    val onlineParticipants = hostingOnline?.roomState?.participants.orEmpty()
    var confirmKickParticipantId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmBanParticipantId by rememberSaveable { mutableStateOf<String?>(null) }
    val confirmKickName = onlineParticipants.firstOrNull { it.id == confirmKickParticipantId }?.name
    val confirmBanName = onlineParticipants.firstOrNull { it.id == confirmBanParticipantId }?.name

    LaunchedEffect(disableJoinUi, isJoining, isHosting) {
        if (disableJoinUi || isJoining || isHosting) showJoinDialog = false
    }

    var hostModeOnline by rememberSaveable { mutableStateOf(true) }
    var joinModeOnline by rememberSaveable { mutableStateOf(true) }

    fun pushSettingsToActiveSession(
        addTracks: Boolean = allowAddTracks,
        controlPlayback: Boolean = allowControlPlayback,
        approval: Boolean = requireApproval,
    ) {
        if (isHosting) {
            playerConnection?.service?.updateTogetherSettings(
                TogetherRoomSettings(
                    allowGuestsToAddTracks = addTracks,
                    allowGuestsToControlPlayback = controlPlayback,
                    requireHostApprovalToJoin = approval,
                ),
            )
        }
    }

    val setAllowAddTracks: (Boolean) -> Unit = { value ->
        setAllowAddTracksRaw(value)
        pushSettingsToActiveSession(addTracks = value)
    }
    val setAllowControlPlayback: (Boolean) -> Unit = { value ->
        setAllowControlPlaybackRaw(value)
        pushSettingsToActiveSession(controlPlayback = value)
    }
    val setRequireApproval: (Boolean) -> Unit = { value ->
        setRequireApprovalRaw(value)
        pushSettingsToActiveSession(approval = value)
    }

    if (showNameDialog) {
        TextFieldDialog(
            title = { Text(text = stringResource(R.string.together_display_name)) },
            initialTextFieldValue = TextFieldValue(displayName, TextRange(displayName.length)),
            // Without a name of its own, Listen Together uses the one from the rest of the app.
            placeholder = { Text(text = togetherDisplayName(null, userName, Build.MODEL, stringResource(R.string.app_name))) },
            isInputValid = { true },
            onDone = { name -> setChosenName(name.trim().takeIf { it != userName }.orEmpty()) },
            onDismiss = { showNameDialog = false },
        )
    }

    if (showPortDialog) {
        TextFieldDialog(
            title = { Text(text = stringResource(R.string.together_port)) },
            placeholder = { Text(text = "42117") },
            isInputValid = { it.trim().toIntOrNull() in 1..65535 },
            onDone = { setPort(it.trim().toInt()) },
            onDismiss = { showPortDialog = false },
        )
    }

    var joinInput by rememberSaveable { mutableStateOf(lastJoinLink) }
    val canJoin =
        remember(joinInput, joinModeOnline) {
            if (joinModeOnline) joinInput.trim().isNotBlank() else TogetherLink.decode(joinInput) != null
        }

    if (showJoinDialog) {
        val placeholder =
            if (joinModeOnline) {
                stringResource(R.string.together_join_code_hint)
            } else {
                stringResource(R.string.together_join_link_hint)
            }
        TextFieldDialog(
            title = { Text(text = stringResource(R.string.join_session)) },
            placeholder = { Text(text = placeholder) },
            singleLine = false,
            maxLines = 8,
            isInputValid = { if (joinModeOnline) it.trim().isNotBlank() else TogetherLink.decode(it) != null },
            onDone = { raw ->
                val trimmed = raw.trim()
                joinInput = trimmed
                setLastJoinLink(trimmed)
                if (joinModeOnline) {
                    playerConnection?.service?.joinTogetherOnline(trimmed, displayName)
                } else {
                    playerConnection?.service?.joinTogether(trimmed, displayName)
                }
            },
            onDismiss = { showJoinDialog = false },
        )
    }

    if (confirmKickParticipantId != null) {
        AlertDialog(
            onDismissRequest = { confirmKickParticipantId = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text(text = stringResource(R.string.together_kick)) },
            text = {
                Text(
                    text = stringResource(R.string.together_kick_confirm, confirmKickName ?: stringResource(R.string.unknown)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pid = confirmKickParticipantId ?: return@Button
                        confirmKickParticipantId = null
                        playerConnection?.service?.kickTogetherParticipant(pid)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(text = stringResource(R.string.together_kick), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmKickParticipantId = null },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(text = stringResource(R.string.dismiss))
                }
            },
        )
    }

    if (confirmBanParticipantId != null) {
        AlertDialog(
            onDismissRequest = { confirmBanParticipantId = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text(text = stringResource(R.string.together_ban)) },
            text = {
                Text(
                    text = stringResource(R.string.together_ban_confirm, confirmBanName ?: stringResource(R.string.unknown)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pid = confirmBanParticipantId ?: return@Button
                        confirmBanParticipantId = null
                        playerConnection?.service?.banTogetherParticipant(pid)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(text = stringResource(R.string.together_ban), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmBanParticipantId = null },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(text = stringResource(R.string.dismiss))
                }
            },
        )
    }

    val service = playerConnection?.service
    val chatState by remember(service) { service?.togetherChat?.state ?: MutableStateFlow(TogetherChatState()) }
        .collectAsState()
    val isChatOn by remember { RemoteSettings.isOnFlow(RemoteFeature.TogetherChat) }.collectAsState(initial = true)
    val canChat = isChatOn && chatState.isAvailable && !isWaitingApproval
    var showChat by rememberSaveable { mutableStateOf(false) }
    if (showChat && canChat && service != null) {
        TogetherChatSheet(
            state = chatState,
            onSend = service::sendTogetherChat,
            onOpenChange = service.togetherChat::setOpen,
            onDismiss = { showChat = false },
        )
    }

    fun copy(@StringRes label: Int, value: String) {
        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(context.getString(label), value))
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    fun share(text: String) {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        context.startActivity(Intent.createChooser(intent, null))
    }

    val mediaMetadata by remember(playerConnection) {
        playerConnection?.mediaMetadata ?: MutableStateFlow(null)
    }.collectAsState()

    val scrollState = rememberScrollState()
    ScrollToTopEffect(navController) { scrollState.animateScrollTo(0) }

    Column(
        Modifier
            .verticalScroll(scrollState)
            .padding(LocalPlayerAwareWindowInsets.current.asPaddingValues()),
    ) {
        PageTitle(stringResource(R.string.listen_together)) {
            if (sessionState !is TogetherSessionState.Idle) {
                PillButton(
                    text = stringResource(R.string.leave),
                    icon = R.drawable.leave,
                    onClick = { service?.leaveTogether() },
                )
            }
        }

        val roomState =
            when (val state = sessionState) {
                is TogetherSessionState.Hosting -> state.roomState
                is TogetherSessionState.HostingOnline -> state.roomState
                is TogetherSessionState.Joined -> state.roomState.takeUnless { isWaitingApproval }
                else -> null
            }
        val people = roomState?.participants.orEmpty().filter { !it.isPending && it.isConnected }
        val song = mediaMetadata
        if (song != null && people.isNotEmpty()) TogetherSongCard(song, people)

        when (val state = sessionState) {
            TogetherSessionState.Idle ->
                Text(
                    text = stringResource(R.string.together_welcome_body),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

            TogetherSessionState.StartingOnline ->
                TogetherStatusPanel(stringResource(R.string.together_starting_online), isError = false)

            is TogetherSessionState.Joining ->
                TogetherStatusPanel(stringResource(R.string.together_joining), isError = false)

            is TogetherSessionState.JoiningOnline ->
                TogetherStatusPanel(stringResource(R.string.together_joining_online), isError = false)

            is TogetherSessionState.Joined ->
                if (isWaitingApproval) {
                    TogetherStatusPanel(stringResource(R.string.together_waiting_approval), isError = false)
                }

            is TogetherSessionState.Error -> TogetherStatusPanel(state.message, isError = true)

            is TogetherSessionState.Hosting ->
                TogetherInvitePanel(
                    label = stringResource(R.string.session_link),
                    value = state.joinLink,
                    isCode = false,
                    onCopy = { copy(R.string.session_link, state.joinLink) },
                    primaryText = stringResource(R.string.share_link),
                    onPrimary = { share(state.joinLink) },
                    secondaryText = stringResource(R.string.copy_link),
                    onSecondary = { copy(R.string.session_link, state.joinLink) },
                )

            is TogetherSessionState.HostingOnline ->
                TogetherInvitePanel(
                    label = stringResource(R.string.session_code),
                    value = state.code,
                    isCode = true,
                    onCopy = { copy(R.string.session_code, state.code) },
                    primaryText = stringResource(R.string.share_link),
                    onPrimary = { share(TogetherOnlineLink.encode(state.code)) },
                    secondaryText = stringResource(R.string.share_code),
                    onSecondary = { share(state.code) },
                )
        }

        if (canChat) {
            TogetherChatCard(
                state = chatState,
                onClick = { showChat = true },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (roomState != null) {
            TogetherParticipantsPanel(
                participants = roomState.participants,
                canManage = hostingOnline != null && isHostRole,
                needsApproval = roomState.settings.requireHostApprovalToJoin,
                onApprove = { participantId, approved -> service?.approveTogetherParticipant(participantId, approved) },
                onKick = { confirmKickParticipantId = it },
                onBan = { confirmBanParticipantId = it },
            )
        }

        if (!isJoinedAsGuest) {
            val canStart = !isJoining && !isHosting && sessionState !is TogetherSessionState.Joined
            TogetherHostGroup(
                isOnline = hostModeOnline,
                onOnlineChange = { hostModeOnline = it },
                canChangeMode = canStart,
                displayName = displayName,
                port = port,
                allowAddTracks = allowAddTracks,
                allowControlPlayback = allowControlPlayback,
                requireApproval = requireApproval,
                onNameClick = { showNameDialog = true },
                onPortClick = { showPortDialog = true },
                onAllowAddTracksChange = setAllowAddTracks,
                onAllowControlPlaybackChange = setAllowControlPlayback,
                onRequireApprovalChange = setRequireApproval,
                startButton =
                    if (!canStart) {
                        null
                    } else {
                        {
                            PillButton(
                                text = stringResource(if (isCreatingSessionLoading) R.string.loading else R.string.start_session),
                                icon = R.drawable.fire,
                                filled = !isCreatingSessionLoading,
                                enabled = !isCreatingSessionLoading,
                                onClick = {
                                    val settings =
                                        TogetherRoomSettings(
                                            allowGuestsToAddTracks = allowAddTracks,
                                            allowGuestsToControlPlayback = allowControlPlayback,
                                            requireHostApprovalToJoin = requireApproval,
                                        )
                                    if (hostModeOnline) {
                                        service?.startTogetherOnlineHost(displayName = displayName, settings = settings)
                                    } else {
                                        service?.startTogetherHost(port = port, displayName = displayName, settings = settings)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
            )
        }

        if (!disableJoinUi) {
            TogetherJoinGroup(
                isCode = joinModeOnline,
                onCodeChange = { joinModeOnline = it },
                input = joinInput,
                canJoin = canJoin,
                isJoining = isJoining,
                onInputClick = { showJoinDialog = true },
                onJoin = {
                    val trimmed = joinInput.trim()
                    setLastJoinLink(trimmed)
                    if (joinModeOnline) {
                        service?.joinTogetherOnline(trimmed, displayName)
                    } else {
                        service?.joinTogether(trimmed, displayName)
                    }
                },
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun WelcomeDialog(
    onGotIt: (dontShowAgain: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var dontShowAgain by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                ),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.fire),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.together_welcome_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.together_welcome_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        InstructionRow(
                            icon = R.drawable.fire,
                            accentColor = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.together_welcome_host_title),
                            body = stringResource(R.string.together_welcome_host_body),
                        )
                        InstructionRow(
                            icon = R.drawable.link,
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            title = stringResource(R.string.together_welcome_join_title),
                            body = stringResource(R.string.together_welcome_join_body),
                        )
                        InstructionRow(
                            icon = R.drawable.lock,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            title = stringResource(R.string.together_welcome_permissions_title),
                            body = stringResource(R.string.together_welcome_permissions_body),
                        )
                    }
                }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .toggleable(
                                value = dontShowAgain,
                                role = Role.Checkbox,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onValueChange = { dontShowAgain = it },
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Checkbox(
                        checked = dontShowAgain,
                        onCheckedChange = null,
                    )
                    Text(
                        text = stringResource(R.string.together_dont_show_again),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGotIt(dontShowAgain) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.check),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.got_it),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}

@Composable
private fun InstructionRow(
    icon: Int,
    accentColor: androidx.compose.ui.graphics.Color,
    title: String,
    body: String,
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accentColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
