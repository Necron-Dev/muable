/*
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.ui.viewmodel

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import info.guardianproject.netcipher.proxy.OrbotHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.spongycastle.util.encoders.Hex
import se.lublin.humla.Constants
import se.lublin.humla.HumlaService
import se.lublin.humla.model.IChannel
import se.lublin.humla.model.IMessage
import se.lublin.humla.model.IUser
import se.lublin.humla.model.Server
import se.lublin.humla.model.TalkState
import se.lublin.humla.model.WhisperTargetChannel
import se.lublin.humla.net.HumlaConnection
import se.lublin.humla.net.HumlaUDPMessageType
import se.lublin.humla.protobuf.Mumble
import se.lublin.humla.util.HumlaException
import se.lublin.humla.util.HumlaObserver
import se.lublin.humla.util.VoiceTargetMode
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.SettingsState
import moe.nec.muable.app.ServerConnectHelper
import moe.nec.muable.db.DatabaseCertificate
import moe.nec.muable.db.MumlaDatabase
import moe.nec.muable.db.MumlaSQLiteDatabase
import moe.nec.muable.preference.CertificateImportResult
import moe.nec.muable.preference.CertificateManager
import moe.nec.muable.servers.ServerInfoResponse
import moe.nec.muable.servers.ServerPingClient
import moe.nec.muable.service.IChatMessage
import moe.nec.muable.service.IMumlaService
import moe.nec.muable.service.MumlaService
import moe.nec.muable.util.HtmlUtils
import moe.nec.muable.util.MumlaTrustStore
import java.security.MessageDigest
import java.security.cert.X509Certificate

enum class TopDestination(val route: String) {
    FAVOURITES("favourites"),
    CHANNEL("channel"),
    CHAT("chat"),
    SETTINGS("settings"),
}

sealed interface ConnectionUiState {
    data object Disconnected : ConnectionUiState
    data class Connecting(val serverName: String, val host: String, val isTor: Boolean) : ConnectionUiState
    data class Connected(
        val server: Server,
        val serverName: String,
        val sessionId: Int,
        val selfChannelId: Int,
        val selfChannelName: String,
        val selfPermissions: Int,
        val whisperTargetName: String?,
    ) : ConnectionUiState
    data class ConnectionError(
        val server: Server?,
        val serverName: String,
        val message: String,
        val isReconnecting: Boolean,
        val isPasswordReject: Boolean,
        val isTor: Boolean,
    ) : ConnectionUiState
}

data class ChatTarget(
    val channelId: Int? = null,
    val userSession: Int? = null,
    val displayName: String,
)

data class VoiceUiState(
    val selfMuted: Boolean = false,
    val selfDeafened: Boolean = false,
    val isTalking: Boolean = false,
    val inputMethod: String = Settings.ARRAY_INPUT_METHOD_VOICE,
    val usingBluetoothSco: Boolean = false,
    val isOverlayShown: Boolean = false,
)

data class ServerInfoSnapshot(
    val release: String,
    val osName: String,
    val osVersion: String,
    val tcpLatencyMs: Double,
    val udpLatencyMs: Double,
    val host: String,
    val port: Int,
    val codecName: String,
    val maxBandwidthKbps: Double,
    val currentBandwidthKbps: Double,
    val welcomeText: String?,
)

sealed interface AppDialogState {
    data class UntrustedCertificate(
        val server: Server,
        val certificate: X509Certificate,
        val subject: String,
        val validFrom: String,
        val validTo: String,
        val sha1: String,
        val sha256: String,
    ) : AppDialogState

    data class PermissionDenied(val reason: String) : AppDialogState
    data class ReconnectConfirm(val targetServer: Server) : AppDialogState
    data class DisconnectConfirm(val serverName: String) : AppDialogState
    data class Notice(val title: String, val message: String) : AppDialogState
    data object FirstRunCertificate : AppDialogState
    data class CertPasswordPrompt(val fileName: String, val rawBytes: ByteArray) : AppDialogState
}

data class MumlaUiState(
    val currentTab: TopDestination = TopDestination.FAVOURITES,
    val connection: ConnectionUiState = ConnectionUiState.Disconnected,
    val channelNodes: List<ChannelTreeNode> = emptyList(),
    val allChannels: List<ChannelInfo> = emptyList(),
    val pinnedMode: Boolean = false,
    val channelSearchQuery: String = "",
    val chatMessages: List<IChatMessage> = emptyList(),
    val chatTarget: ChatTarget? = null,
    val unreadChatCount: Int = 0,
    val isViewingChat: Boolean = false,
    val voice: VoiceUiState = VoiceUiState(),
    val favouriteServers: List<Server> = emptyList(),
    val favouritePings: Map<Long, ServerInfoResponse> = emptyMap(),
    val certificates: List<DatabaseCertificate> = emptyList(),
    val serverInfo: ServerInfoSnapshot? = null,
    val accessTokens: List<String> = emptyList(),
    val isGeneratingCert: Boolean = false,
    val activeDialog: AppDialogState? = null,
    val toastMessage: String? = null,
    val permissionRequestedSignal: Boolean = false,
)

class MumlaViewModel(application: Application) : AndroidViewModel(application) {

    val settings: Settings = Settings.getInstance(application)
    val settingsState: StateFlow<SettingsState> = settings.state
    private val database: MumlaDatabase = MumlaSQLiteDatabase(application).apply { open() }

    private val _uiState = MutableStateFlow(MumlaUiState())
    val uiState: StateFlow<MumlaUiState> = _uiState.asStateFlow()

    private var service: IMumlaService? = null
    private var serviceBound = false
    private val expandedOverrides = mutableMapOf<Int, Boolean>()
    private var serverInfoPollJob: Job? = null
    private var pendingServerConnect: Server? = null
    private var pendingPostNotificationsAsked = false
    private var permissionCallback: ((List<String>) -> Unit)? = null

    private val serviceObserver = object : HumlaObserver() {
        override fun onConnecting() {
            syncFromService()
        }

        override fun onConnected() {
            val pinnedStart = settings.shouldStartUpInPinnedMode()
            _uiState.update {
                it.copy(
                    pinnedMode = pinnedStart,
                    currentTab = TopDestination.CHANNEL,
                )
            }
            syncFromService()
            refreshAccessTokensForActiveServer()
        }

        override fun onDisconnected(e: HumlaException?) {
            expandedOverrides.clear()
            _uiState.update {
                it.copy(
                    chatTarget = null,
                    unreadChatCount = 0,
                    channelNodes = emptyList(),
                    allChannels = emptyList(),
                    currentTab = if (it.currentTab == TopDestination.CHANNEL || it.currentTab == TopDestination.CHAT) {
                        TopDestination.FAVOURITES
                    } else {
                        it.currentTab
                    },
                )
            }
            syncFromService()
        }

        override fun onTLSHandshakeFailed(chain: Array<X509Certificate>) {
            val s = service ?: return
            val targetServer = s.targetServer ?: return
            val x509 = chain.firstOrNull() ?: return
            val encoded = runCatching { x509.encoded }.getOrNull() ?: return
            val sha1 = runCatching {
                val hex = String(Hex.encode(MessageDigest.getInstance("SHA-1").digest(encoded)))
                hex.replace(Regex("(..)"), "$1:").dropLast(1)
            }.getOrDefault("")
            val sha256 = runCatching {
                val hex = String(Hex.encode(MessageDigest.getInstance("SHA-256").digest(encoded)))
                hex.replace(Regex("(..)"), "$1:").dropLast(1)
            }.getOrDefault("")

            _uiState.update {
                it.copy(
                    activeDialog = AppDialogState.UntrustedCertificate(
                        server = targetServer,
                        certificate = x509,
                        subject = x509.subjectDN?.name.orEmpty(),
                        validFrom = x509.notBefore.toString(),
                        validTo = x509.notAfter.toString(),
                        sha1 = sha1,
                        sha256 = sha256,
                    ),
                )
            }
        }

        override fun onPermissionDenied(reason: String) {
            _uiState.update { it.copy(activeDialog = AppDialogState.PermissionDenied(reason)) }
        }

        override fun onChannelAdded(channel: IChannel) = refreshChannelTree()
        override fun onChannelRemoved(channel: IChannel) = refreshChannelTree()
        override fun onChannelStateUpdated(channel: IChannel) = refreshChannelTree()
        override fun onChannelPermissionsUpdated(channel: IChannel) = refreshChannelTree()
        override fun onUserConnected(user: IUser) = refreshChannelTree()
        override fun onUserRemoved(user: IUser, reason: String?) = refreshChannelTree()

        override fun onUserJoinedChannel(user: IUser, newChannel: IChannel?, oldChannel: IChannel?) {
            syncFromService()
        }

        override fun onUserStateUpdated(user: IUser?) {
            syncFromService()
        }

        override fun onUserTalkStateUpdated(user: IUser) {
            syncFromService()
        }

        override fun onVoiceTargetChanged(mode: VoiceTargetMode) {
            syncFromService()
        }

        override fun onMessageLogged(message: IMessage) {
            val s = service
            _uiState.update { state ->
                val isChatActive = state.currentTab == TopDestination.CHAT || state.isViewingChat
                state.copy(
                    chatMessages = s?.getMessageLog().orEmpty(),
                    unreadChatCount = if (isChatActive) 0 else state.unreadChatCount + 1,
                )
            }
        }

        override fun onLogInfo(message: String) = syncMessages()
        override fun onLogWarning(message: String) = syncMessages()
        override fun onLogError(message: String) = syncMessages()
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val bound = (binder as MumlaService.MumlaBinder).getService()
            service = bound
            serviceBound = true
            bound.setSuppressNotifications(true)
            bound.registerObserver(serviceObserver)
            bound.setLocalAudioStateListener { syncFromService() }
            bound.clearChatNotifications()
            syncFromService()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service?.setLocalAudioStateListener(null)
            service = null
            serviceBound = false
            syncFromService()
        }
    }

    init {
        loadFavouriteServers()
        loadCertificates()
    }

    fun bindToService(context: Context) {
        if (!serviceBound) {
            val intent = Intent(context, MumlaService::class.java)
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        } else {
            service?.setSuppressNotifications(true)
            service?.setLocalAudioStateListener { syncFromService() }
            service?.clearChatNotifications()
            syncFromService()
        }
    }

    fun unbindFromService(context: Context) {
        service?.let {
            it.unregisterObserver(serviceObserver)
            it.setLocalAudioStateListener(null)
            it.setSuppressNotifications(false)
        }
        if (serviceBound) {
            runCatching { context.unbindService(serviceConnection) }
            serviceBound = false
        }
    }

    fun selectTab(tab: TopDestination) {
        _uiState.update { state ->
            val clearUnread = tab == TopDestination.CHAT || state.isViewingChat
            state.copy(
                currentTab = tab,
                unreadChatCount = if (clearUnread) 0 else state.unreadChatCount,
            )
        }
    }

    fun setViewingChat(viewing: Boolean) {
        _uiState.update { state ->
            state.copy(
                isViewingChat = viewing,
                unreadChatCount = if (viewing) 0 else state.unreadChatCount,
            )
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun dismissDialog() {
        _uiState.update { it.copy(activeDialog = null) }
    }

    fun showFirstRunCertificatePrompt() {
        if (settings.isUsingCertificate()) {
            settings.setFirstRun(false)
            return
        }
        _uiState.update { it.copy(activeDialog = AppDialogState.FirstRunCertificate) }
    }

    fun confirmFirstRunGenerateCert() {
        settings.setFirstRun(false)
        dismissDialog()
        generateCertificate()
    }

    fun skipFirstRunCert() {
        settings.setFirstRun(false)
        dismissDialog()
    }

    fun registerPermissionRequester(requester: (List<String>) -> Unit) {
        permissionCallback = requester
    }

    fun onPermissionsResult(grantedMap: Map<String, Boolean>) {
        if (grantedMap.containsKey(Manifest.permission.POST_NOTIFICATIONS)) {
            pendingPostNotificationsAsked = true
        }
        val audioGranted = ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!audioGranted) {
            pendingServerConnect = null
            showToast(getApplication<Application>().getString(R.string.grant_perm_microphone))
            return
        }
        pendingServerConnect?.let {
            pendingServerConnect = null
            connectToServer(it)
        }
    }

    fun connectToServer(server: Server) {
        val app = getApplication<Application>()
        val missingPerms = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            missingPerms += Manifest.permission.RECORD_AUDIO
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !pendingPostNotificationsAsked &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            missingPerms += Manifest.permission.POST_NOTIFICATIONS
        }
        if (missingPerms.isNotEmpty()) {
            pendingServerConnect = server
            permissionCallback?.invoke(missingPerms)
            return
        }

        val currentService = service
        if (currentService != null) {
            if (currentService.isConnected) {
                _uiState.update { it.copy(activeDialog = AppDialogState.ReconnectConfirm(server)) }
                return
            }
            if (currentService.connectionState == HumlaService.ConnectionState.CONNECTING) {
                currentService.disconnect()
            } else if (currentService.isReconnecting) {
                currentService.cancelReconnect()
            }
        }

        viewModelScope.launch {
            if (settings.isTorEnabled()) {
                if (!OrbotHelper.isOrbotInstalled(app)) {
                    settings.disableTor()
                    _uiState.update {
                        it.copy(
                            activeDialog = AppDialogState.Notice(
                                title = app.getString(R.string.useTor),
                                message = app.getString(R.string.orbot_not_installed),
                            ),
                        )
                    }
                    return@launch
                }
                if (!ServerConnectHelper.isTorPortOpen()) {
                    _uiState.update {
                        it.copy(
                            activeDialog = AppDialogState.Notice(
                                title = app.getString(R.string.useTor),
                                message = app.getString(R.string.orbot_tor_failed, HumlaConnection.TOR_PORT),
                            ),
                        )
                    }
                    return@launch
                }
            }

            val connectIntent = ServerConnectHelper.buildConnectIntent(app, database, settings, server)
            app.startService(connectIntent)
        }
    }

    fun confirmSwitchServer(server: Server) {
        dismissDialog()
        val s = service ?: return
        val switchObserver = object : HumlaObserver() {
            override fun onDisconnected(e: HumlaException?) {
                s.unregisterObserver(this)
                connectToServer(server)
            }
        }
        s.registerObserver(switchObserver)
        s.disconnect()
    }

    fun disconnect() {
        service?.disconnect()
    }

    fun requestDisconnectConfirm() {
        val conn = _uiState.value.connection
        if (conn is ConnectionUiState.Connected) {
            _uiState.update {
                it.copy(activeDialog = AppDialogState.DisconnectConfirm(conn.serverName))
            }
        }
    }

    fun cancelConnectingOrReconnect() {
        service?.let {
            if (it.connectionState == HumlaService.ConnectionState.CONNECTING) {
                it.disconnect()
                showToast(getApplication<Application>().getString(R.string.cancelled))
            } else {
                it.cancelReconnect()
                it.markErrorShown()
            }
        }
        syncFromService()
    }

    fun dismissConnectionError() {
        service?.markErrorShown()
        syncFromService()
    }

    fun retryWithPassword(server: Server, password: String) {
        viewModelScope.launch {
            server.password = password
            if (server.isSaved) {
                withContext(Dispatchers.IO) { database.updateServer(server) }
                loadFavouriteServers()
            }
            service?.markErrorShown()
            connectToServer(server)
        }
    }

    fun trustCertificate(server: Server, certificate: X509Certificate) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val trustStore = MumlaTrustStore.getTrustStore(app)
                    trustStore.setCertificateEntry(server.host, certificate)
                    MumlaTrustStore.saveTrustStore(app, trustStore)
                    true
                }.getOrDefault(false)
            }
            dismissDialog()
            if (saved) {
                showToast(app.getString(R.string.trust_added))
                connectToServer(server)
            } else {
                showToast(app.getString(R.string.trust_add_failed))
            }
        }
    }

    // ---- Favourites ----

    fun loadFavouriteServers() {
        viewModelScope.launch {
            val servers = withContext(Dispatchers.IO) { database.getServers() }
            _uiState.update { it.copy(favouriteServers = servers) }
            pingFavouriteServers(servers)
        }
    }

    fun pingFavouriteServers(servers: List<Server> = _uiState.value.favouriteServers) {
        servers.forEach { server ->
            viewModelScope.launch {
                val res = ServerPingClient.ping(server)
                _uiState.update { state ->
                    state.copy(favouritePings = state.favouritePings + (server.id to res))
                }
            }
        }
    }

    fun saveServer(server: Server, isEdit: Boolean) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (isEdit && server.isSaved) {
                    database.updateServer(server)
                } else {
                    database.addServer(server)
                }
            }
            loadFavouriteServers()
        }
    }

    fun deleteServer(server: Server) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { database.removeServer(server) }
            loadFavouriteServers()
        }
    }

    // ---- Channels & Users ----

    fun toggleChannelExpanded(channelId: Int, currentExpanded: Boolean) {
        expandedOverrides[channelId] = !currentExpanded
        refreshChannelTree()
    }

    fun setPinnedMode(enabled: Boolean) {
        _uiState.update { it.copy(pinnedMode = enabled) }
        refreshChannelTree()
    }

    fun setChannelSearchQuery(query: String) {
        _uiState.update { it.copy(channelSearchQuery = query) }
        refreshChannelTree()
    }

    fun joinChannel(channelId: Int) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().joinChannel(channelId)
    }

    fun createChannel(parentId: Int, name: String, description: String, position: Int, temporary: Boolean) {
        val s = service ?: return
        if (s.isConnected) {
            s.HumlaSession().createChannel(parentId, name, description, position, temporary)
        }
    }

    fun removeChannel(channelId: Int) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().removeChannel(channelId)
    }

    fun toggleChannelLink(channelId: Int) {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        val ourChan = runCatching { session.sessionChannel }.getOrNull() ?: return
        val target = runCatching { session.getChannel(channelId) }.getOrNull() ?: return
        if (target.links.contains(ourChan)) {
            session.unlinkChannels(ourChan, target)
        } else {
            session.linkChannels(ourChan, target)
        }
    }

    fun unlinkAllChannels(channelId: Int) {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        val target = runCatching { session.getChannel(channelId) }.getOrNull() ?: return
        session.unlinkAllChannels(target)
    }

    fun togglePinChannel(channelId: Int) {
        val s = service ?: return
        val server = s.targetServer ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (database.isChannelPinned(server.id, channelId)) {
                    database.removePinnedChannel(server.id, channelId)
                } else {
                    database.addPinnedChannel(server.id, channelId)
                }
            }
            refreshChannelTree()
        }
    }

    fun configureShoutTarget(channelId: Int, includeSubchannels: Boolean, includeLinked: Boolean) {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        val channel = session.getChannel(channelId) ?: return
        if (session.voiceTargetMode == VoiceTargetMode.WHISPER) {
            session.unregisterWhisperTarget(session.voiceTargetId)
        }
        val target = WhisperTargetChannel(channel, includeLinked, includeSubchannels, null)
        val id = session.registerWhisperTarget(target)
        if (id > 0) {
            session.voiceTargetId = id
        } else {
            showToast(getApplication<Application>().getString(R.string.shout_failed))
        }
        syncFromService()
    }

    fun clearWhisperTarget() {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        if (session.voiceTargetMode == VoiceTargetMode.WHISPER) {
            val id = session.voiceTargetId
            session.voiceTargetId = 0
            session.unregisterWhisperTarget(id)
        }
        syncFromService()
    }

    fun requestChannelDescription(channelId: Int) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().requestChannelDescription(channelId)
    }

    fun requestUserComment(sessionId: Int) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().requestComment(sessionId)
    }

    fun setUserComment(sessionId: Int, comment: String) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().setUserComment(sessionId, comment)
    }

    fun kickBanUser(sessionId: Int, reason: String, ban: Boolean) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().kickBanUser(sessionId, reason, ban)
    }

    fun setUserMuteDeaf(sessionId: Int, mute: Boolean, deaf: Boolean) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().setMuteDeafState(sessionId, mute, deaf)
    }

    fun moveUserToChannel(sessionId: Int, channelId: Int) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().moveUserToChannel(sessionId, channelId)
    }

    fun setPrioritySpeaker(sessionId: Int, priority: Boolean) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().setPrioritySpeaker(sessionId, priority)
    }

    fun registerUser(sessionId: Int) {
        val s = service ?: return
        if (s.isConnected) s.HumlaSession().registerUser(sessionId)
    }

    fun toggleLocalMute(userSession: Int) {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        val user = session.getUser(userSession) ?: return
        user.isLocalMuted = !user.isLocalMuted
        persistLocalUserFlags(user)
        refreshChannelTree()
    }

    fun toggleLocalIgnore(userSession: Int) {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        val user = session.getUser(userSession) ?: return
        user.isLocalIgnored = !user.isLocalIgnored
        persistLocalUserFlags(user)
        refreshChannelTree()
    }

    private fun persistLocalUserFlags(user: IUser) {
        val server = service?.targetServer ?: return
        if (user.userId >= 0 && server.isSaved) {
            viewModelScope.launch(Dispatchers.IO) {
                if (user.isLocalMuted) {
                    database.addLocalMutedUser(server.id, user.userId)
                } else {
                    database.removeLocalMutedUser(server.id, user.userId)
                }
                if (user.isLocalIgnored) {
                    database.addLocalIgnoredUser(server.id, user.userId)
                } else {
                    database.removeLocalIgnoredUser(server.id, user.userId)
                }
            }
        }
    }

    // ---- Voice & Chat ----

    fun toggleSelfMute() {
        val s = service ?: return
        if (!s.isConnected) return
        s.toggleSelfMuteDecoupled()
        syncFromService()
    }

    fun toggleSelfDeafen() {
        val s = service ?: return
        if (!s.isConnected) return
        s.toggleSelfDeafenDecoupled()
        syncFromService()
    }

    fun toggleBluetoothSco() {
        val s = service ?: return
        if (!s.isConnected) return
        val session = s.HumlaSession()
        if (session.usingBluetoothSco()) {
            session.disableBluetoothSco()
        } else {
            session.enableBluetoothSco()
        }
        syncFromService()
    }

    fun toggleOverlay() {
        val s = service ?: return
        s.setOverlayShown(!s.isOverlayShown())
        syncFromService()
    }

    fun onPttDown() {
        service?.onTalkKeyDown()
    }

    fun onPttUp() {
        service?.onTalkKeyUp()
    }

    fun resetPttIfHolding() {
        val s = service ?: return
        if (s.isConnected && !settings.isPushToTalkToggle()) {
            val session = s.HumlaSession()
            if (session.isTalking) {
                session.setTalkingState(false)
            }
        }
    }

    fun selectChatTarget(target: ChatTarget?) {
        _uiState.update { it.copy(chatTarget = target) }
    }

    fun sendChatMessage(rawText: String, isHtmlAlready: Boolean = false) {
        val s = service ?: return
        if (!s.isConnected || rawText.isBlank()) return
        val session = s.HumlaSession()
        val formatted = if (isHtmlAlready) rawText else HtmlUtils.markupOutgoingMessage(rawText)
        val target = _uiState.value.chatTarget
        when {
            target?.userSession != null -> s.sendUserTextMessage(target.userSession, formatted)
            target?.channelId != null -> s.sendChannelTextMessage(target.channelId, formatted, false)
            else -> session.sessionChannel?.id?.let { chanId ->
                s.sendChannelTextMessage(chanId, formatted, false)
            }
        }
        syncMessages()
    }

    fun clearChat() {
        service?.clearMessageLog()
        syncMessages()
    }

    fun getMaxImageMessageLength(): Int {
        val s = service ?: return 0
        if (!s.isConnected) return 0
        return runCatching { s.HumlaSession().serverSettings?.imageMessageLength ?: 0 }.getOrDefault(0)
    }

    // ---- Server Info & Access Tokens ----

    fun startServerInfoPolling() {
        serverInfoPollJob?.cancel()
        serverInfoPollJob = viewModelScope.launch {
            while (isActive) {
                updateServerInfoSnapshot()
                delay(1000L)
            }
        }
    }

    fun stopServerInfoPolling() {
        serverInfoPollJob?.cancel()
        serverInfoPollJob = null
    }

    private fun updateServerInfoSnapshot() {
        val s = service
        if (s == null || !s.isConnected) {
            _uiState.update { it.copy(serverInfo = null) }
            return
        }
        runCatching {
            val session = s.HumlaSession()
            val target = s.targetServer
            val codecName = when (session.codec) {
                HumlaUDPMessageType.UDPVoiceOpus -> "Opus"
                HumlaUDPMessageType.UDPVoiceCELTBeta -> "CELT 0.11.0"
                HumlaUDPMessageType.UDPVoiceCELTAlpha -> "CELT 0.7.0"
                HumlaUDPMessageType.UDPVoiceSpeex -> "Speex"
                else -> "Unknown"
            }
            val snap = ServerInfoSnapshot(
                release = session.serverRelease ?: "-",
                osName = session.serverOSName ?: "-",
                osVersion = session.serverOSVersion ?: "-",
                tcpLatencyMs = session.tcpLatency * 1e-3,
                udpLatencyMs = session.udpLatency * 1e-3,
                host = target?.srvHost ?: target?.host.orEmpty(),
                port = target?.srvPort ?: target?.port ?: Constants.DEFAULT_PORT,
                codecName = codecName,
                maxBandwidthKbps = session.maxBandwidth / 1000.0,
                currentBandwidthKbps = session.currentBandwidth / 1000.0,
                welcomeText = session.serverSettings?.welcomeText,
            )
            _uiState.update { it.copy(serverInfo = snap) }
        }
    }

    fun refreshAccessTokensForActiveServer() {
        val server = service?.targetServer ?: return
        loadAccessTokens(server.id)
    }

    fun loadAccessTokens(serverId: Long) {
        viewModelScope.launch {
            val tokens = withContext(Dispatchers.IO) { database.getAccessTokens(serverId) }
            _uiState.update { it.copy(accessTokens = tokens) }
        }
    }

    fun addAccessToken(serverId: Long, rawToken: String) {
        val token = rawToken.trim()
        if (token.isEmpty()) return
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                database.addAccessToken(serverId, token)
                database.getAccessTokens(serverId)
            }
            _uiState.update { it.copy(accessTokens = updated) }
            val s = service
            if (s != null && s.isConnected && s.targetServer?.id == serverId) {
                s.HumlaSession().sendAccessTokens(updated)
            }
        }
    }

    fun removeAccessToken(serverId: Long, token: String) {
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                database.removeAccessToken(serverId, token)
                database.getAccessTokens(serverId)
            }
            _uiState.update { it.copy(accessTokens = updated) }
            val s = service
            if (s != null && s.isConnected && s.targetServer?.id == serverId) {
                s.HumlaSession().sendAccessTokens(updated)
            }
        }
    }

    // ---- Certificates ----

    fun loadCertificates() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { database.getCertificates() }
            _uiState.update { it.copy(certificates = list) }
        }
    }

    fun generateCertificate() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingCert = true) }
            val cert = CertificateManager.generateCertificate(app, database = database, setAsDefault = true)
            _uiState.update { it.copy(isGeneratingCert = false) }
            if (cert != null) {
                loadCertificates()
                showToast(app.getString(R.string.generateCertSuccess, cert.name))
            } else {
                showToast(app.getString(R.string.generateCertFailure))
            }
        }
    }

    fun importCertificate(uri: android.net.Uri, password: CharArray = CharArray(0)) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            when (val res = CertificateManager.importCertificateFromUri(app, uri, password, database)) {
                is CertificateImportResult.Success -> {
                    loadCertificates()
                    showToast(app.getString(R.string.certificate_import_success, res.certificate.name))
                }
                is CertificateImportResult.PasswordRequired -> {
                    _uiState.update {
                        it.copy(activeDialog = AppDialogState.CertPasswordPrompt(res.fileName, res.rawBytes))
                    }
                }
                is CertificateImportResult.Error -> {
                    showToast(app.getString(res.messageRes))
                }
            }
        }
    }

    fun retryImportCertificateWithPassword(fileName: String, rawBytes: ByteArray, password: String) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            when (
                val res = CertificateManager.importCertificateBytes(
                    app, fileName, rawBytes, password.toCharArray(), database,
                )
            ) {
                is CertificateImportResult.Success -> {
                    dismissDialog()
                    loadCertificates()
                    showToast(app.getString(R.string.certificate_import_success, res.certificate.name))
                }
                is CertificateImportResult.PasswordRequired -> {
                    showToast(app.getString(R.string.invalid_password))
                }
                is CertificateImportResult.Error -> {
                    dismissDialog()
                    showToast(app.getString(res.messageRes))
                }
            }
        }
    }

    fun exportCertificate(certificate: DatabaseCertificate, uri: android.net.Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = CertificateManager.exportCertificateToUri(app, certificate.id, uri, database)
            if (ok) {
                showToast(app.getString(R.string.export_success, certificate.name))
            } else {
                showToast(app.getString(R.string.error_writing_to_storage))
            }
        }
    }

    fun deleteCertificate(id: Long) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { database.removeCertificate(id) }
            if (settings.getDefaultCertificate() == id) {
                settings.disableCertificate()
            }
            loadCertificates()
        }
    }

    fun clearTrustedServerCertificates() {
        val app = getApplication<Application>()
        CertificateManager.clearTrustedServerCertificates(app)
        showToast(app.getString(R.string.trust_cleared))
    }

    // ---- Sync Helpers ----

    private fun syncMessages() {
        val s = service ?: return
        _uiState.update { it.copy(chatMessages = s.getMessageLog()) }
    }

    private fun syncFromService() {
        val s = service
        if (s == null) {
            _uiState.update {
                it.copy(
                    connection = ConnectionUiState.Disconnected,
                    channelNodes = emptyList(),
                    allChannels = emptyList(),
                    voice = VoiceUiState(inputMethod = settings.getInputMethod()),
                )
            }
            return
        }

        val targetServer = s.targetServer
        val serverDisplayName = targetServer?.let {
            it.name?.takeIf { n -> n.isNotBlank() } ?: it.host
        }.orEmpty()
        val isTor = settings.isTorEnabled()

        val connState: ConnectionUiState = when (s.connectionState) {
            HumlaService.ConnectionState.DISCONNECTED -> ConnectionUiState.Disconnected
            HumlaService.ConnectionState.CONNECTING -> ConnectionUiState.Connecting(
                serverName = serverDisplayName,
                host = targetServer?.host.orEmpty(),
                isTor = isTor,
            )
            HumlaService.ConnectionState.CONNECTION_LOST -> {
                if (s.isErrorShown()) {
                    ConnectionUiState.Disconnected
                } else {
                    val err = s.connectionError
                    val isPwReject = err?.reason == HumlaException.HumlaDisconnectReason.REJECT &&
                        (err.reject?.type == Mumble.Reject.RejectType.WrongUserPW ||
                            err.reject?.type == Mumble.Reject.RejectType.WrongServerPW)
                    val msg = if (s.isReconnecting) {
                        getApplication<Application>().getString(
                            R.string.attempting_reconnect,
                            err?.cause?.message ?: err?.message ?: "unknown",
                        )
                    } else {
                        err?.message ?: getApplication<Application>().getString(R.string.unknown)
                    }
                    ConnectionUiState.ConnectionError(
                        server = targetServer,
                        serverName = serverDisplayName,
                        message = msg,
                        isReconnecting = s.isReconnecting,
                        isPasswordReject = isPwReject,
                        isTor = isTor,
                    )
                }
            }
            HumlaService.ConnectionState.CONNECTED -> {
                val session = runCatching { s.HumlaSession() }.getOrNull()
                val selfUser = runCatching { session?.sessionUser }.getOrNull()
                val selfChan = runCatching { session?.sessionChannel }.getOrNull()
                val whisperName = runCatching {
                    if (session?.voiceTargetMode == VoiceTargetMode.WHISPER) {
                        session.whisperTarget?.name
                    } else {
                        null
                    }
                }.getOrNull()

                if (session != null && targetServer != null) {
                    ConnectionUiState.Connected(
                        server = targetServer,
                        serverName = serverDisplayName,
                        sessionId = runCatching { session.sessionId }.getOrDefault(-1),
                        selfChannelId = selfChan?.id ?: 0,
                        selfChannelName = selfChan?.name.orEmpty(),
                        selfPermissions = runCatching { session.permissions }.getOrDefault(0),
                        whisperTargetName = whisperName,
                    )
                } else {
                    ConnectionUiState.Disconnected
                }
            }
            null -> ConnectionUiState.Disconnected
        }

        val voiceState = if (s.isConnected) {
            runCatching {
                val session = s.HumlaSession()
                val self = session.sessionUser
                VoiceUiState(
                    selfMuted = self?.isSelfMuted == true,
                    selfDeafened = s.isLocalDeafened(),
                    isTalking = session.isTalking || (self?.talkState != null && self.talkState != TalkState.PASSIVE),
                    inputMethod = settings.getInputMethod(),
                    usingBluetoothSco = session.usingBluetoothSco(),
                    isOverlayShown = s.isOverlayShown(),
                )
            }.getOrDefault(VoiceUiState(inputMethod = settings.getInputMethod()))
        } else {
            VoiceUiState(inputMethod = settings.getInputMethod())
        }

        _uiState.update {
            it.copy(
                connection = connState,
                voice = voiceState,
                chatMessages = s.getMessageLog(),
            )
        }
        refreshChannelTree()
    }

    fun refreshChannelTree() {
        val s = service
        if (s == null || !s.isConnected) {
            _uiState.update { it.copy(channelNodes = emptyList(), allChannels = emptyList()) }
            return
        }
        viewModelScope.launch {
            val serverId = s.targetServer?.id ?: -1L
            val pinnedIds = withContext(Dispatchers.IO) {
                if (serverId != -1L) database.getPinnedChannels(serverId).toSet() else emptySet()
            }
            val (nodes, all) = runCatching {
                val session = s.HumlaSession()
                val root = session.rootChannel ?: return@runCatching emptyList<ChannelTreeNode>() to emptyList<ChannelInfo>()
                val selfSessionId = session.sessionId
                val selfChan = session.sessionChannel
                val snapshot = ChannelTreeBuilder.snapshotFromHumla(
                    rootChannel = root,
                    selfSessionId = selfSessionId,
                    selfChannel = selfChan,
                    pinnedIds = pinnedIds,
                    selfLocalDeafened = s.isLocalDeafened(),
                )
                val built = ChannelTreeBuilder.buildFlatList(
                    root = snapshot,
                    expandedOverrides = expandedOverrides,
                    pinnedOnly = _uiState.value.pinnedMode,
                    pinnedIds = pinnedIds,
                    searchQuery = _uiState.value.channelSearchQuery,
                )
                val allList = ChannelTreeBuilder.flattenAllChannels(snapshot)
                built to allList
            }.getOrDefault(emptyList<ChannelTreeNode>() to emptyList())

            _uiState.update { it.copy(channelNodes = nodes, allChannels = all) }
        }
    }

    override fun onCleared() {
        stopServerInfoPolling()
        database.close()
        super.onCleared()
    }
}
