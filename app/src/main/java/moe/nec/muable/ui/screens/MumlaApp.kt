/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import se.lublin.humla.model.Server
import moe.nec.muable.R
import moe.nec.muable.ui.components.HarmonyBottomNavBar
import moe.nec.muable.ui.components.HarmonyMiniVoiceBar
import moe.nec.muable.ui.components.HarmonyNavDestination
import moe.nec.muable.ui.components.HarmonySideRail
import moe.nec.muable.ui.screens.channel.AccessTokensSheet
import moe.nec.muable.ui.screens.channel.ChannelWorkspaceScreen
import moe.nec.muable.ui.screens.dialogs.ConnectionDialogs
import moe.nec.muable.ui.screens.servers.FavouriteServersScreen
import moe.nec.muable.ui.screens.servers.ServerEditMode
import moe.nec.muable.ui.screens.servers.ServerEditSheet
import moe.nec.muable.ui.screens.settings.SettingsScreen
import moe.nec.muable.ui.theme.HarmonyMotion
import moe.nec.muable.ui.theme.HarmonyTheme
import moe.nec.muable.ui.viewmodel.ConnectionUiState
import moe.nec.muable.ui.viewmodel.MumlaViewModel
import moe.nec.muable.ui.viewmodel.TopDestination

@Composable
fun MumlaApp(
    viewModel: MumlaViewModel,
    pendingUriServer: Server?,
    onDismissPendingUriServer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = HarmonyTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()

    var tokensModalServer by remember { mutableStateOf<Server?>(null) }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.clearToast()
    }

    val connectedState = uiState.connection as? ConnectionUiState.Connected
    val isConnected = connectedState != null

    var lastMiniVoice by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(connectedState) {
        if (connectedState != null) {
            lastMiniVoice = connectedState.serverName to connectedState.selfChannelName
        }
    }
    val showMiniVoiceBar = connectedState != null &&
        uiState.currentTab != TopDestination.CHANNEL &&
        uiState.currentTab != TopDestination.CHAT

    BackHandler(enabled = isConnected && (uiState.currentTab == TopDestination.CHANNEL || uiState.currentTab == TopDestination.CHAT)) {
        viewModel.requestDisconnectConfirm()
    }

    val destinations = listOf(
        HarmonyNavDestination(
            id = TopDestination.FAVOURITES.route,
            label = stringResource(R.string.drawer_header_servers),
            icon = Icons.Rounded.Dns,
        ),
        HarmonyNavDestination(
            id = TopDestination.CHANNEL.route,
            label = stringResource(R.string.channel),
            icon = Icons.Rounded.GraphicEq,
            enabled = isConnected,
            isLiveConnected = isConnected,
        ),
        HarmonyNavDestination(
            id = TopDestination.CHAT.route,
            label = stringResource(R.string.chat),
            icon = Icons.AutoMirrored.Rounded.Chat,
            enabled = isConnected,
            showDot = uiState.unreadChatCount > 0,
        ),
        HarmonyNavDestination(
            id = TopDestination.SETTINGS.route,
            label = stringResource(R.string.action_settings),
            icon = Icons.Rounded.Settings,
        ),
    )

    val onSelectRoute: (String) -> Unit = { route ->
        TopDestination.entries.firstOrNull { it.route == route }?.let { dest ->
            if ((dest != TopDestination.CHANNEL && dest != TopDestination.CHAT) || isConnected) {
                viewModel.selectTab(dest)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundPrimary),
    ) {
        val isExpandedWidth = maxWidth >= 600.dp

        if (isExpandedWidth) {
            Row(modifier = Modifier.fillMaxSize()) {
                HarmonySideRail(
                    destinations = destinations,
                    selectedId = uiState.currentTab.route,
                    onSelect = onSelectRoute,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedContent(
                        targetState = uiState.currentTab,
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            HarmonyMotion.tabTransition(dir)
                        },
                        label = "mainTabTransitionExpanded",
                    ) { targetTab ->
                        MumlaTabContent(
                            tab = targetTab,
                            isExpandedWidth = true,
                            viewModel = viewModel,
                            onOpenTokensForServer = { tokensModalServer = it },
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showMiniVoiceBar,
                        enter = fadeIn(tween(200, easing = HarmonyMotion.FrictionEasing)) +
                            slideInVertically(tween(240, easing = HarmonyMotion.FrictionEasing)) { it },
                        exit = fadeOut(tween(150, easing = HarmonyMotion.SmoothEasing)) +
                            slideOutVertically(tween(200, easing = HarmonyMotion.SmoothEasing)) { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 460.dp)
                            .padding(bottom = 12.dp),
                    ) {
                        val voiceInfo = connectedState?.let { it.serverName to it.selfChannelName } ?: lastMiniVoice
                        if (voiceInfo != null) {
                            HarmonyMiniVoiceBar(
                                serverName = voiceInfo.first,
                                channelName = voiceInfo.second,
                                isTalking = uiState.voice.isTalking,
                                isMuted = uiState.voice.selfMuted,
                                isDeafened = uiState.voice.selfDeafened,
                                onOpenChannel = { viewModel.selectTab(TopDestination.CHANNEL) },
                                onToggleMute = viewModel::toggleSelfMute,
                                onToggleDeafen = viewModel::toggleSelfDeafen,
                            )
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    AnimatedContent(
                        targetState = uiState.currentTab,
                        transitionSpec = {
                            val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            HarmonyMotion.tabTransition(dir)
                        },
                        label = "mainTabTransitionCompact",
                    ) { targetTab ->
                        MumlaTabContent(
                            tab = targetTab,
                            isExpandedWidth = false,
                            viewModel = viewModel,
                            onOpenTokensForServer = { tokensModalServer = it },
                        )
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showMiniVoiceBar,
                        enter = fadeIn(tween(200, easing = HarmonyMotion.FrictionEasing)) +
                            slideInVertically(tween(240, easing = HarmonyMotion.FrictionEasing)) { it },
                        exit = fadeOut(tween(150, easing = HarmonyMotion.SmoothEasing)) +
                            slideOutVertically(tween(200, easing = HarmonyMotion.SmoothEasing)) { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp),
                    ) {
                        val voiceInfo = connectedState?.let { it.serverName to it.selfChannelName } ?: lastMiniVoice
                        if (voiceInfo != null) {
                            HarmonyMiniVoiceBar(
                                serverName = voiceInfo.first,
                                channelName = voiceInfo.second,
                                isTalking = uiState.voice.isTalking,
                                isMuted = uiState.voice.selfMuted,
                                isDeafened = uiState.voice.selfDeafened,
                                onOpenChannel = { viewModel.selectTab(TopDestination.CHANNEL) },
                                onToggleMute = viewModel::toggleSelfMute,
                                onToggleDeafen = viewModel::toggleSelfDeafen,
                            )
                        }
                    }
                }
                HarmonyBottomNavBar(
                    destinations = destinations,
                    selectedId = uiState.currentTab.route,
                    onSelect = onSelectRoute,
                )
            }
        }
    }

    ConnectionDialogs(
        connection = uiState.connection,
        activeDialog = uiState.activeDialog,
        onDismissDialog = viewModel::dismissDialog,
        onTrustCertificate = viewModel::trustCertificate,
        onConfirmSwitchServer = viewModel::confirmSwitchServer,
        onDisconnect = viewModel::disconnect,
        onConfirmFirstRunGenerateCert = viewModel::confirmFirstRunGenerateCert,
        onSkipFirstRunCert = viewModel::skipFirstRunCert,
        onSubmitCertPassword = viewModel::retryImportCertificateWithPassword,
        onCancelConnectingOrReconnect = viewModel::cancelConnectingOrReconnect,
        onDismissConnectionError = viewModel::dismissConnectionError,
        onRetryWithPassword = viewModel::retryWithPassword,
    )

    if (pendingUriServer != null) {
        ServerEditSheet(
            mode = ServerEditMode.QUICK_CONNECT,
            initialServer = pendingUriServer,
            defaultUsername = settingsState.defaultUsername,
            onDismiss = onDismissPendingUriServer,
            onSubmit = { server ->
                onDismissPendingUriServer()
                viewModel.connectToServer(server)
            },
        )
    }

    val modalServer = tokensModalServer
    if (modalServer != null) {
        AccessTokensSheet(
            serverId = modalServer.id,
            serverName = modalServer.name?.takeIf { it.isNotBlank() } ?: modalServer.host,
            tokens = uiState.accessTokens,
            onLoadTokens = viewModel::loadAccessTokens,
            onAddToken = viewModel::addAccessToken,
            onRemoveToken = viewModel::removeAccessToken,
            onDismiss = { tokensModalServer = null },
        )
    }
}

@Composable
private fun MumlaTabContent(
    tab: TopDestination,
    isExpandedWidth: Boolean,
    viewModel: MumlaViewModel,
    onOpenTokensForServer: (Server) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val connectedState = uiState.connection as? ConnectionUiState.Connected

    when (tab) {
        TopDestination.FAVOURITES -> FavouriteServersScreen(
            servers = uiState.favouriteServers,
            pings = uiState.favouritePings,
            connection = uiState.connection,
            defaultUsername = settingsState.defaultUsername,
            isExpandedWidth = isExpandedWidth,
            onConnect = viewModel::connectToServer,
            onSaveServer = viewModel::saveServer,
            onDeleteServer = viewModel::deleteServer,
            onRefreshPings = { viewModel.pingFavouriteServers() },
            onOpenTokensForServer = onOpenTokensForServer,
        )

        TopDestination.CHANNEL, TopDestination.CHAT -> {
            if (connectedState != null) {
                ChannelWorkspaceScreen(
                    connection = connectedState,
                    channelNodes = uiState.channelNodes,
                    allChannels = uiState.allChannels,
                    pinnedMode = uiState.pinnedMode,
                    channelSearchQuery = uiState.channelSearchQuery,
                    chatMessages = uiState.chatMessages,
                    chatTarget = uiState.chatTarget,
                    voice = uiState.voice,
                    settingsState = settingsState,
                    serverInfo = uiState.serverInfo,
                    accessTokens = uiState.accessTokens,
                    isExpandedWidth = isExpandedWidth,
                    isChatTab = tab == TopDestination.CHAT,
                    onOpenChatTab = { viewModel.selectTab(TopDestination.CHAT) },
                    onViewingChatChange = viewModel::setViewingChat,
                    onTogglePinnedMode = viewModel::setPinnedMode,
                    onSearchQueryChange = viewModel::setChannelSearchQuery,
                    onToggleExpand = viewModel::toggleChannelExpanded,
                    onJoinChannel = viewModel::joinChannel,
                    onCreateChannel = viewModel::createChannel,
                    onRemoveChannel = viewModel::removeChannel,
                    onToggleChannelLink = viewModel::toggleChannelLink,
                    onUnlinkAllChannels = viewModel::unlinkAllChannels,
                    onConfigureShout = viewModel::configureShoutTarget,
                    onClearWhisperTarget = viewModel::clearWhisperTarget,
                    onRequestChannelDescription = viewModel::requestChannelDescription,
                    onTogglePinChannel = viewModel::togglePinChannel,
                    onRequestUserComment = viewModel::requestUserComment,
                    onSetUserComment = viewModel::setUserComment,
                    onKickBanUser = viewModel::kickBanUser,
                    onSetUserMuteDeaf = viewModel::setUserMuteDeaf,
                    onMoveUser = viewModel::moveUserToChannel,
                    onSetPrioritySpeaker = viewModel::setPrioritySpeaker,
                    onToggleLocalMute = viewModel::toggleLocalMute,
                    onToggleLocalIgnore = viewModel::toggleLocalIgnore,
                    onRegisterUser = viewModel::registerUser,
                    onSelectChatTarget = viewModel::selectChatTarget,
                    onSendChatText = { viewModel.sendChatMessage(it, isHtmlAlready = false) },
                    onSendChatHtml = { viewModel.sendChatMessage(it, isHtmlAlready = true) },
                    onClearChat = viewModel::clearChat,
                    maxImageMessageLength = viewModel.getMaxImageMessageLength(),
                    onToggleMute = viewModel::toggleSelfMute,
                    onToggleDeafen = viewModel::toggleSelfDeafen,
                    onSelectInputMethod = { viewModel.settings.setInputMethod(it) },
                    onToggleBluetoothSco = viewModel::toggleBluetoothSco,
                    onToggleOverlay = viewModel::toggleOverlay,
                    onPttDown = viewModel::onPttDown,
                    onPttUp = viewModel::onPttUp,
                    onResetPttIfHolding = viewModel::resetPttIfHolding,
                    onStartServerInfoPoll = viewModel::startServerInfoPolling,
                    onStopServerInfoPoll = viewModel::stopServerInfoPolling,
                    onLoadTokens = viewModel::loadAccessTokens,
                    onAddToken = viewModel::addAccessToken,
                    onRemoveToken = viewModel::removeAccessToken,
                    onRequestDisconnect = viewModel::requestDisconnectConfirm,
                )
            } else {
                FavouriteServersScreen(
                    servers = uiState.favouriteServers,
                    pings = uiState.favouritePings,
                    connection = uiState.connection,
                    defaultUsername = settingsState.defaultUsername,
                    isExpandedWidth = isExpandedWidth,
                    onConnect = viewModel::connectToServer,
                    onSaveServer = viewModel::saveServer,
                    onDeleteServer = viewModel::deleteServer,
                    onRefreshPings = { viewModel.pingFavouriteServers() },
                    onOpenTokensForServer = onOpenTokensForServer,
                )
            }
        }

        TopDestination.SETTINGS -> SettingsScreen(
            settingsState = settingsState,
            settings = viewModel.settings,
            certificates = uiState.certificates,
            isGeneratingCert = uiState.isGeneratingCert,
            isExpandedWidth = isExpandedWidth,
            onGenerateCertificate = viewModel::generateCertificate,
            onImportCertificate = { uri -> viewModel.importCertificate(uri) },
            onExportCertificate = viewModel::exportCertificate,
            onDeleteCertificate = viewModel::deleteCertificate,
            onClearTrustedServers = viewModel::clearTrustedServerCertificates,
        )
    }
}
