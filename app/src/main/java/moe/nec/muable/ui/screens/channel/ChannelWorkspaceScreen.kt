/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens.channel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.service.IChatMessage
import moe.nec.muable.ui.components.HarmonyBottomSheet
import moe.nec.muable.ui.components.HarmonyDestructiveButton
import moe.nec.muable.ui.components.HarmonyDialog
import moe.nec.muable.ui.components.HarmonyDivider
import moe.nec.muable.ui.components.HarmonyIconButton
import moe.nec.muable.ui.components.HarmonyListRow
import moe.nec.muable.ui.components.HarmonyPrimaryButton
import moe.nec.muable.ui.components.HarmonySecondaryButton
import moe.nec.muable.ui.components.HarmonySubpageTopBar
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ChannelInfo
import moe.nec.muable.ui.viewmodel.ChannelTreeNode
import moe.nec.muable.ui.viewmodel.ChatTarget
import moe.nec.muable.ui.viewmodel.ConnectionUiState
import moe.nec.muable.ui.viewmodel.ServerInfoSnapshot
import moe.nec.muable.ui.viewmodel.UserInfo
import moe.nec.muable.ui.viewmodel.VoiceUiState

@Composable
fun ChannelWorkspaceScreen(
    connection: ConnectionUiState.Connected,
    channelNodes: List<ChannelTreeNode>,
    allChannels: List<ChannelInfo>,
    pinnedMode: Boolean,
    channelSearchQuery: String,
    chatMessages: List<IChatMessage>,
    chatTarget: ChatTarget?,
    voice: VoiceUiState,
    settingsState: SettingsState,
    serverInfo: ServerInfoSnapshot?,
    accessTokens: List<String>,
    isExpandedWidth: Boolean,
    isChatTab: Boolean,
    onOpenChatTab: () -> Unit,
    onViewingChatChange: (Boolean) -> Unit,
    onTogglePinnedMode: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleExpand: (Int, Boolean) -> Unit,
    onJoinChannel: (Int) -> Unit,
    onCreateChannel: (Int, String, String, Int, Boolean) -> Unit,
    onRemoveChannel: (Int) -> Unit,
    onToggleChannelLink: (Int) -> Unit,
    onUnlinkAllChannels: (Int) -> Unit,
    onConfigureShout: (Int, Boolean, Boolean) -> Unit,
    onClearWhisperTarget: () -> Unit,
    onRequestChannelDescription: (Int) -> Unit,
    onTogglePinChannel: (Int) -> Unit,
    onRequestUserComment: (Int) -> Unit,
    onSetUserComment: (Int, String) -> Unit,
    onKickBanUser: (Int, String, Boolean) -> Unit,
    onSetUserMuteDeaf: (Int, Boolean, Boolean) -> Unit,
    onMoveUser: (Int, Int) -> Unit,
    onSetPrioritySpeaker: (Int, Boolean) -> Unit,
    onToggleLocalMute: (Int) -> Unit,
    onToggleLocalIgnore: (Int) -> Unit,
    onRegisterUser: (Int) -> Unit,
    onSelectChatTarget: (ChatTarget?) -> Unit,
    onSendChatText: (String) -> Unit,
    onSendChatHtml: (String) -> Unit,
    onClearChat: () -> Unit,
    maxImageMessageLength: Int,
    onToggleMute: () -> Unit,
    onToggleDeafen: () -> Unit,
    onSelectInputMethod: (String) -> Unit,
    onToggleBluetoothSco: () -> Unit,
    onToggleOverlay: () -> Unit,
    onPttDown: () -> Unit,
    onPttUp: () -> Unit,
    onResetPttIfHolding: () -> Unit,
    onStartServerInfoPoll: () -> Unit,
    onStopServerInfoPoll: () -> Unit,
    onLoadTokens: (Long) -> Unit,
    onAddToken: (Long, String) -> Unit,
    onRemoveToken: (Long, String) -> Unit,
    onRequestDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HarmonyTheme.colors
    val typography = HarmonyTheme.typography

    var showSearchBar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showInputMethodSheet by remember { mutableStateOf(false) }

    var channelMenuTarget by remember { mutableStateOf<ChannelInfo?>(null) }
    var userMenuTarget by remember { mutableStateOf<UserInfo?>(null) }
    var channelEditParent by remember { mutableStateOf<ChannelInfo?>(null) }
    var channelDeleteConfirm by remember { mutableStateOf<ChannelInfo?>(null) }
    var shoutTargetChannel by remember { mutableStateOf<ChannelInfo?>(null) }
    var commentSheetState by remember { mutableStateOf<CommentSheetRequest?>(null) }
    var moveUserTarget by remember { mutableStateOf<UserInfo?>(null) }
    var kickBanRequest by remember { mutableStateOf<Pair<UserInfo, Boolean>?>(null) }
    var resetCommentConfirmUser by remember { mutableStateOf<UserInfo?>(null) }
    var showServerInfoSheet by remember { mutableStateOf(false) }
    var showTokensSheet by remember { mutableStateOf(false) }

    LaunchedEffect(isChatTab, isExpandedWidth) {
        onViewingChatChange(isExpandedWidth || isChatTab)
    }

    DisposableEffect(Unit) {
        onDispose {
            onViewingChatChange(false)
            onResetPttIfHolding()
        }
    }

    val horizontalPad = if (isExpandedWidth) {
        HarmonyTheme.spacing.screenHorizontalExpanded
    } else {
        HarmonyTheme.spacing.screenHorizontalCompact
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
    ) {
        HarmonySubpageTopBar(
            title = connection.serverName,
            subtitle = connection.selfChannelName.ifEmpty { stringResource(R.string.connected) },
            isScrolled = true,
            horizontalPadding = horizontalPad,
            actions = {
                Box {
                    HarmonyIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = null,
                        onClick = { showMoreMenu = true },
                    )
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        shape = HarmonyTheme.shapes.xl,
                        containerColor = colors.compBackgroundElevated,
                    ) {
                        if (!isChatTab || isExpandedWidth) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.search), color = colors.fontPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = if (showSearchBar) colors.brand else colors.fontSecondary,
                                    )
                                },
                                trailingIcon = if (showSearchBar) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand) }
                                } else null,
                                onClick = {
                                    showMoreMenu = false
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) onSearchQueryChange("")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.drawer_pinned), color = colors.fontPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        tint = if (pinnedMode) colors.brand else colors.fontSecondary,
                                    )
                                },
                                trailingIcon = if (pinnedMode) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand) }
                                } else null,
                                onClick = {
                                    showMoreMenu = false
                                    onTogglePinnedMode(!pinnedMode)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.overlay), color = colors.fontPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = if (voice.isOverlayShown) colors.brand else colors.fontSecondary,
                                )
                            },
                            trailingIcon = if (voice.isOverlayShown) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand) }
                            } else null,
                            onClick = {
                                showMoreMenu = false
                                onToggleOverlay()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.bluetooth), color = colors.fontPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (voice.usingBluetoothSco) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                                    contentDescription = null,
                                    tint = if (voice.usingBluetoothSco) colors.brand else colors.fontSecondary,
                                )
                            },
                            trailingIcon = if (voice.usingBluetoothSco) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand) }
                            } else null,
                            onClick = {
                                showMoreMenu = false
                                onToggleBluetoothSco()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.audioInputMethod), color = colors.fontPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = colors.fontSecondary,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                showInputMethodSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.information), color = colors.fontPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = colors.fontSecondary,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                showServerInfoSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.drawer_tokens), color = colors.fontPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = colors.fontSecondary,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                showTokensSheet = true
                            },
                        )
                    }
                }
                HarmonyIconButton(
                    icon = Icons.Rounded.PowerSettingsNew,
                    contentDescription = stringResource(R.string.disconnect),
                    containerColor = colors.alertContainer,
                    tint = colors.alert,
                    onClick = onRequestDisconnect,
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = horizontalPad, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            var lastWhisperName by remember { mutableStateOf("") }
            LaunchedEffect(connection.whisperTargetName) {
                if (!connection.whisperTargetName.isNullOrBlank()) {
                    lastWhisperName = connection.whisperTargetName
                }
            }
            AnimatedVisibility(
                visible = (!isChatTab || isExpandedWidth) && !connection.whisperTargetName.isNullOrBlank(),
                enter = expandVertically(tween(220, easing = HarmonyMotion.FrictionEasing)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(HarmonyTheme.shapes.lg)
                        .background(colors.warningContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shout_target, connection.whisperTargetName ?: lastWhisperName),
                        style = typography.subtitleSmall,
                        color = colors.warning,
                        modifier = Modifier.weight(1f),
                    )
                    HarmonyIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = null,
                        onClick = onClearWhisperTarget,
                        containerColor = colors.compBackgroundPrimary,
                        tint = colors.warning,
                    )
                }
            }

            if (isExpandedWidth) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ChannelTreePane(
                        nodes = channelNodes,
                        selfChannelId = connection.selfChannelId,
                        showUserCount = settingsState.showUserCount,
                        showSearchBar = showSearchBar,
                        searchQuery = channelSearchQuery,
                        pinnedMode = pinnedMode,
                        chatTarget = chatTarget,
                        onSearchQueryChange = onSearchQueryChange,
                        onToggleExpand = onToggleExpand,
                        onJoinChannel = onJoinChannel,
                        onSelectChannelTarget = { chan ->
                            val newTarget = if (chatTarget?.channelId == chan.id) {
                                null
                            } else {
                                ChatTarget(channelId = chan.id, displayName = chan.name)
                            }
                            onSelectChatTarget(newTarget)
                        },
                        onSelectUserTarget = { user ->
                            val newTarget = if (chatTarget?.userSession == user.session) {
                                null
                            } else {
                                ChatTarget(userSession = user.session, displayName = user.name)
                            }
                            onSelectChatTarget(newTarget)
                        },
                        onOpenChannelMenu = { channelMenuTarget = it },
                        onOpenUserMenu = { userMenuTarget = it },
                        modifier = Modifier.weight(0.46f),
                    )
                    ChannelChatPane(
                        messages = chatMessages,
                        selfSessionId = connection.sessionId,
                        currentChannelName = connection.selfChannelName,
                        chatTarget = chatTarget,
                        loadExternalImages = settingsState.loadExternalImages,
                        maxImageMessageLength = maxImageMessageLength,
                        onClearChatTarget = { onSelectChatTarget(null) },
                        onClearChat = onClearChat,
                        onSendText = onSendChatText,
                        onSendHtml = onSendChatHtml,
                        modifier = Modifier.weight(0.54f),
                    )
                }
                    VoiceControlDock(
                        voice = voice,
                        hidePttButton = settingsState.hidePushToTalkButton,
                        togglePtt = settingsState.togglePushToTalk,
                        pttHeightSetting = settingsState.pttButtonHeight,
                        onToggleMute = onToggleMute,
                        onToggleDeafen = onToggleDeafen,
                        onPttDown = onPttDown,
                        onPttUp = onPttUp,
                    )
                } else {
                    if (isChatTab) {
                        ChannelChatPane(
                            messages = chatMessages,
                            selfSessionId = connection.sessionId,
                            currentChannelName = connection.selfChannelName,
                            chatTarget = chatTarget,
                            loadExternalImages = settingsState.loadExternalImages,
                            maxImageMessageLength = maxImageMessageLength,
                            onClearChatTarget = { onSelectChatTarget(null) },
                            onClearChat = onClearChat,
                            onSendText = onSendChatText,
                            onSendHtml = onSendChatHtml,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                    } else {
                        ChannelTreePane(
                            nodes = channelNodes,
                            selfChannelId = connection.selfChannelId,
                            showUserCount = settingsState.showUserCount,
                            showSearchBar = showSearchBar,
                            searchQuery = channelSearchQuery,
                            pinnedMode = pinnedMode,
                            chatTarget = chatTarget,
                            onSearchQueryChange = onSearchQueryChange,
                            onToggleExpand = onToggleExpand,
                            onJoinChannel = onJoinChannel,
                            onSelectChannelTarget = { chan ->
                                val newTarget = if (chatTarget?.channelId == chan.id) {
                                    null
                                } else {
                                    ChatTarget(channelId = chan.id, displayName = chan.name)
                                }
                                onSelectChatTarget(newTarget)
                            },
                            onSelectUserTarget = { user ->
                                val newTarget = if (chatTarget?.userSession == user.session) {
                                    null
                                } else {
                                    ChatTarget(userSession = user.session, displayName = user.name)
                                }
                                onSelectChatTarget(newTarget)
                            },
                            onOpenChannelMenu = { channelMenuTarget = it },
                            onOpenUserMenu = { userMenuTarget = it },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        )
                        VoiceControlDock(
                            voice = voice,
                            hidePttButton = settingsState.hidePushToTalkButton,
                            togglePtt = settingsState.togglePushToTalk,
                            pttHeightSetting = settingsState.pttButtonHeight,
                            onToggleMute = onToggleMute,
                            onToggleDeafen = onToggleDeafen,
                            onPttDown = onPttDown,
                            onPttUp = onPttUp,
                        )
                    }
                }
        }
    }

    // ---- Sheets & Dialogs ----

    channelMenuTarget?.let { chan ->
        ChannelActionSheet(
            channel = chan,
            selfPermissions = connection.selfPermissions,
            onDismiss = { channelMenuTarget = null },
            onJoin = { onJoinChannel(chan.id) },
            onAddSubchannel = { channelEditParent = chan },
            onEditChannel = { channelEditParent = chan },
            onRemoveChannel = { channelDeleteConfirm = chan },
            onToggleLink = { onToggleChannelLink(chan.id) },
            onUnlinkAll = { onUnlinkAllChannels(chan.id) },
            onConfigureShout = { shoutTargetChannel = chan },
            onViewDescription = {
                if (chan.description == null) onRequestChannelDescription(chan.id)
                commentSheetState = CommentSheetRequest(
                    title = chan.name,
                    html = chan.description,
                    editable = false,
                    userSession = null,
                )
            },
            onTogglePin = { onTogglePinChannel(chan.id) },
        )
    }

    userMenuTarget?.let { user ->
        UserActionSheet(
            user = user,
            selfPermissions = connection.selfPermissions,
            onDismiss = { userMenuTarget = null },
            onSendDirectMessage = {
                onSelectChatTarget(ChatTarget(userSession = user.session, displayName = user.name))
                if (!isExpandedWidth) onOpenChatTab()
            },
            onKick = { kickBanRequest = user to false },
            onBan = { kickBanRequest = user to true },
            onToggleMute = {
                onSetUserMuteDeaf(user.session, !(user.isMuted || user.isSuppressed), user.isDeafened)
            },
            onToggleDeafen = {
                onSetUserMuteDeaf(user.session, user.isMuted, !user.isDeafened)
            },
            onMove = { moveUserTarget = user },
            onTogglePriority = { onSetPrioritySpeaker(user.session, !user.isPrioritySpeaker) },
            onToggleLocalMute = { onToggleLocalMute(user.session) },
            onToggleIgnoreMessages = { onToggleLocalIgnore(user.session) },
            onViewComment = {
                if (user.comment == null) onRequestUserComment(user.session)
                commentSheetState = CommentSheetRequest(
                    title = user.name,
                    html = user.comment,
                    editable = false,
                    userSession = user.session,
                )
            },
            onChangeComment = {
                if (user.comment == null) onRequestUserComment(user.session)
                commentSheetState = CommentSheetRequest(
                    title = user.name,
                    html = user.comment,
                    editable = true,
                    userSession = user.session,
                )
            },
            onResetComment = { resetCommentConfirmUser = user },
            onRegisterUser = { onRegisterUser(user.session) },
        )
    }

    channelEditParent?.let { parent ->
        ChannelEditSheet(
            parentChannel = parent,
            selfPermissions = connection.selfPermissions,
            onDismiss = { channelEditParent = null },
            onCreate = { name, desc, pos, temp ->
                onCreateChannel(parent.id, name, desc, pos, temp)
                channelEditParent = null
            },
        )
    }

    channelDeleteConfirm?.let { chan ->
        HarmonyDialog(
            title = stringResource(R.string.confirm),
            onDismiss = { channelDeleteConfirm = null },
            buttons = {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { channelDeleteConfirm = null },
                    modifier = Modifier.weight(1f),
                )
                HarmonyDestructiveButton(
                    text = stringResource(R.string.remove),
                    onClick = {
                        onRemoveChannel(chan.id)
                        channelDeleteConfirm = null
                    },
                    modifier = Modifier.weight(1f),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.confirm_delete_channel),
                style = typography.bodyMedium,
                color = colors.fontSecondary,
            )
        }
    }

    shoutTargetChannel?.let { chan ->
        ShoutConfigureSheet(
            channelName = chan.name,
            onDismiss = { shoutTargetChannel = null },
            onConfirm = { sub, linked ->
                onConfigureShout(chan.id, sub, linked)
                shoutTargetChannel = null
            },
        )
    }

    commentSheetState?.let { req ->
        CommentSheet(
            title = req.title,
            initialHtml = req.html,
            isEditable = req.editable,
            onDismiss = { commentSheetState = null },
            onSave = { html ->
                req.userSession?.let { onSetUserComment(it, html) }
                commentSheetState = null
            },
        )
    }

    moveUserTarget?.let { user ->
        MoveUserSheet(
            userName = user.name,
            channels = allChannels,
            onDismiss = { moveUserTarget = null },
            onSelectChannel = { chanId ->
                onMoveUser(user.session, chanId)
                moveUserTarget = null
            },
        )
    }

    kickBanRequest?.let { (user, isBan) ->
        KickBanDialog(
            userName = user.name,
            isBan = isBan,
            onDismiss = { kickBanRequest = null },
            onConfirm = { reason ->
                onKickBanUser(user.session, reason, isBan)
                kickBanRequest = null
            },
        )
    }

    resetCommentConfirmUser?.let { user ->
        HarmonyDialog(
            title = stringResource(R.string.user_menu_reset_comment),
            onDismiss = { resetCommentConfirmUser = null },
            buttons = {
                HarmonySecondaryButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { resetCommentConfirmUser = null },
                    modifier = Modifier.weight(1f),
                )
                HarmonyPrimaryButton(
                    text = stringResource(R.string.confirm),
                    onClick = {
                        onSetUserComment(user.session, "")
                        resetCommentConfirmUser = null
                    },
                    modifier = Modifier.weight(1f),
                )
            },
        ) {
            Text(
                text = stringResource(R.string.confirm_reset_comment, user.name),
                style = typography.bodyMedium,
                color = colors.fontSecondary,
            )
        }
    }

    if (showServerInfoSheet) {
        ServerInfoSheet(
            serverName = connection.serverName,
            info = serverInfo,
            onStartPolling = onStartServerInfoPoll,
            onStopPolling = onStopServerInfoPoll,
            onDismiss = { showServerInfoSheet = false },
        )
    }

    if (showTokensSheet) {
        AccessTokensSheet(
            serverId = connection.server.id,
            serverName = connection.serverName,
            tokens = accessTokens,
            onLoadTokens = onLoadTokens,
            onAddToken = onAddToken,
            onRemoveToken = onRemoveToken,
            onDismiss = { showTokensSheet = false },
        )
    }

    if (showInputMethodSheet) {
        HarmonyBottomSheet(
            title = stringResource(R.string.audioInputMethod),
            onDismiss = { showInputMethodSheet = false },
        ) {
            val options = listOf(
                Triple(Settings.ARRAY_INPUT_METHOD_VOICE, stringResource(R.string.inputMethodVoice), Icons.Rounded.GraphicEq),
                Triple(Settings.ARRAY_INPUT_METHOD_PTT, stringResource(R.string.inputMethodPtt), Icons.Rounded.TouchApp),
                Triple(Settings.ARRAY_INPUT_METHOD_CONTINUOUS, stringResource(R.string.inputMethodContinuous), Icons.Rounded.RecordVoiceOver),
            )
            options.forEachIndexed { idx, (key, title, icon) ->
                val selected = voice.inputMethod == key
                HarmonyListRow(
                    title = title,
                    leadingIcon = icon,
                    leadingIconTint = if (selected) colors.brand else colors.fontSecondary,
                    leadingIconBackground = if (selected) colors.brandContainer else colors.compBackgroundSecondary,
                    trailingContent = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.brand,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        onSelectInputMethod(key)
                        showInputMethodSheet = false
                    },
                )
                if (idx < options.lastIndex) {
                    HarmonyDivider(startIndent = 64.dp)
                }
            }
        }
    }
}

private data class CommentSheetRequest(
    val title: String,
    val html: String?,
    val editable: Boolean,
    val userSession: Int?,
)
