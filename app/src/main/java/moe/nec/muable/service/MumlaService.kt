/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.AudioManager
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.util.Log
import android.widget.Toast
import androidx.preference.PreferenceManager
import se.lublin.humla.Constants
import se.lublin.humla.HumlaService
import se.lublin.humla.exception.AudioException
import se.lublin.humla.model.IChannel
import se.lublin.humla.model.IMessage
import se.lublin.humla.model.IUser
import se.lublin.humla.model.Message
import se.lublin.humla.model.Server
import se.lublin.humla.model.TalkState
import se.lublin.humla.util.HumlaException
import se.lublin.humla.util.HumlaObserver
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.service.ipc.TalkBroadcastReceiver
import moe.nec.muable.util.HtmlUtils
import java.util.Collections

class MumlaService :
    HumlaService(),
    SharedPreferences.OnSharedPreferenceChangeListener,
    MumlaConnectionNotification.OnActionListener,
    MumlaReconnectNotification.OnActionListener,
    IMumlaService {

    private lateinit var settings: Settings
    private lateinit var keepAliveManager: KeepAliveManager
    private var connectionNotification: MumlaConnectionNotification? = null
    private lateinit var messageNotification: MumlaMessageNotification
    private var reconnectNotification: MumlaReconnectNotification? = null
    private lateinit var channelOverlay: MumlaOverlay
    private lateinit var hotCorner: MumlaHotCorner
    private var proximityLock: PowerManager.WakeLock? = null
    private var pttSoundEnabled = false
    private var shortTtsMessagesEnabled = false
    private var errorShown = false
    private var suppressNotifications = false
    private var effectiveSelfDeafened = false
    private var localAudioStateListener: (() -> Unit)? = null
    private var lastConnectedServerKey: String? = null
    private var lastJoinedChannelId: Int = -1
    private val messageLog: MutableList<IChatMessage> = Collections.synchronizedList(mutableListOf())
    private var tts: TextToSpeech? = null
    private lateinit var talkReceiver: BroadcastReceiver

    private val ttsInitListener = TextToSpeech.OnInitListener { status ->
        if (status == TextToSpeech.ERROR) {
            logWarning(getString(R.string.tts_failed))
        }
    }

    private val hotCornerListener = object : MumlaHotCorner.MumlaHotCornerListener {
        override fun onHotCornerDown() = onTalkKeyDown()
        override fun onHotCornerUp() = onTalkKeyUp()
    }

    private val observer = object : HumlaObserver() {
        override fun onConnecting() {
            reconnectNotification?.hide()
            reconnectNotification = null
            keepAliveManager.onSessionActiveChanged(true)
            val tor = if (settings.isTorEnabled()) " (Tor)" else ""
            val notif = connectionNotification ?: MumlaConnectionNotification.create(
                this@MumlaService,
                getString(R.string.mumlaConnecting) + tor,
                this@MumlaService,
            ).also { connectionNotification = it }
            notif.setForegroundMode(MumlaConnectionNotification.ForegroundMode.VOICE)
            notif.setActionsShown(false)
            notif.setCustomContentText(getString(R.string.mumlaConnecting) + tor)
            notif.show()
            errorShown = false
        }

        override fun onConnected() {
            keepAliveManager.onSessionActiveChanged(true)
            lastConnectedServerKey = targetServer?.let { "${it.host}:${it.port}:${it.username}" }
            val currentChannelId = runCatching { sessionChannel?.id }.getOrNull()
            if (lastJoinedChannelId >= 0 && currentChannelId != null && currentChannelId != lastJoinedChannelId) {
                runCatching { joinChannel(lastJoinedChannelId) }
            } else if (currentChannelId != null) {
                lastJoinedChannelId = currentChannelId
            }

            connectionNotification?.let { notif ->
                notif.setForegroundMode(MumlaConnectionNotification.ForegroundMode.VOICE)
                notif.setActionsShown(true)
                val muted = settings.isMuted()
                val deafened = effectiveSelfDeafened || settings.isDeafened()
                updateConnectionNotificationAudioState(muted, deafened)
            }
        }

        override fun onDisconnected(e: HumlaException?) {
            keepAliveManager.onSessionActiveChanged(false)
            updateForegroundNotificationForIdleOrReconnect()
            if (isReconnecting) {
                reconnectNotification?.hide()
                reconnectNotification = null
            } else if (e != null && !suppressNotifications) {
                val tor = if (settings.isTorEnabled()) " (Tor)" else ""
                reconnectNotification = MumlaReconnectNotification.show(
                    this@MumlaService,
                    (e.message ?: getString(R.string.unknown)) + tor,
                    false,
                    this@MumlaService,
                )
            }
        }

        override fun onUserJoinedChannel(user: IUser, newChannel: IChannel?, oldChannel: IChannel?) {
            val selfSession = runCatching { sessionId }.getOrNull() ?: return
            if (user.session == selfSession && newChannel != null) {
                lastJoinedChannelId = newChannel.id
            }
        }

        override fun onUserConnected(user: IUser) {
            if (user.textureHash != null && user.texture == null) {
                requestAvatar(user.session)
            }
        }

        override fun onUserStateUpdated(user: IUser?) {
            if (user == null) return
            val selfSession = runCatching { sessionId }.getOrNull() ?: return
            if (user.session == selfSession) {
                val deafened = effectiveSelfDeafened
                settings.setMutedAndDeafened(user.isSelfMuted, deafened)
                updateConnectionNotificationAudioState(user.isSelfMuted, deafened)
                localAudioStateListener?.invoke()
            }
            if (user.textureHash != null && user.texture == null) {
                requestAvatar(user.session)
            }
        }

        override fun onMessageLogged(message: IMessage) {
            val ttsText = HtmlUtils.formatTtsText(
                message.message,
                shortTtsMessagesEnabled,
            ) { host -> getString(R.string.chat_message_tts_short_link, host) }
            val formattedTts = getString(R.string.notification_message, message.actorName, ttsText)

            val selfUser = runCatching { sessionUser }.getOrNull()
            if (settings.isTextToSpeechEnabled() &&
                tts != null &&
                formattedTts.length <= TTS_THRESHOLD &&
                selfUser != null &&
                !effectiveSelfDeafened &&
                !selfUser.isSelfDeafened
            ) {
                tts?.speak(formattedTts, TextToSpeech.QUEUE_ADD, null, "msg_${System.nanoTime()}")
            }

            if (settings.isChatNotifyEnabled()) {
                messageNotification.show(message)
            }
            messageLog.add(IChatMessage.TextMessage(message))
        }

        override fun onLogInfo(message: String) {
            messageLog.add(IChatMessage.InfoMessage(IChatMessage.InfoMessage.Type.INFO, message))
        }

        override fun onLogWarning(message: String) {
            messageLog.add(IChatMessage.InfoMessage(IChatMessage.InfoMessage.Type.WARNING, message))
        }

        override fun onLogError(message: String) {
            messageLog.add(IChatMessage.InfoMessage(IChatMessage.InfoMessage.Type.ERROR, message))
        }

        override fun onPermissionDenied(reason: String) {
            if (!suppressNotifications) {
                connectionNotification?.show()
            }
        }

        override fun onUserTalkStateUpdated(user: IUser) {
            val selfSession = runCatching { sessionId }.getOrNull() ?: return
            if (isConnectionEstablished &&
                user.session == selfSession &&
                transmitMode == Constants.TRANSMIT_PUSH_TO_TALK &&
                user.talkState == TalkState.TALKING &&
                pttSoundEnabled
            ) {
                val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
                audioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, -1f)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerObserver(observer)

        settings = Settings.getInstance(this)
        keepAliveManager = KeepAliveManager.getInstance(this)
        keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
        pttSoundEnabled = settings.isPttSoundEnabled()
        shortTtsMessagesEnabled = settings.isShortTextToSpeechMessagesEnabled()
        PreferenceManager.getDefaultSharedPreferences(this)
            .registerOnSharedPreferenceChangeListener(this)

        messageNotification = MumlaMessageNotification(this)
        channelOverlay = MumlaOverlay(this)
        hotCorner = MumlaHotCorner(this, settings.getHotCornerGravity(), hotCornerListener)

        if (settings.isTextToSpeechEnabled()) {
            tts = TextToSpeech(this, ttsInitListener)
        }
        talkReceiver = TalkBroadcastReceiver(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CONNECT) {
            val newServer = androidx.core.content.IntentCompat.getParcelableExtra(
                intent,
                EXTRAS_SERVER,
                Server::class.java,
            )
            val newKey = newServer?.let { "${it.host}:${it.port}:${it.username}" }
            if (newKey != null && newKey != lastConnectedServerKey) {
                lastJoinedChannelId = -1
                lastConnectedServerKey = newKey
            }
        }
        if (intent?.action == ACTION_SYNC_KEEP_ALIVE) {
            keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
            updateForegroundNotificationForIdleOrReconnect()
        } else if (intent == null) {
            keepAliveManager.syncWithSettings(applyPrivilegedNow = true)
            updateForegroundNotificationForIdleOrReconnect()
        } else {
            super.onStartCommand(intent, flags, startId)
        }
        return if (isConnectionEstablished ||
            isReconnecting ||
            connectionState == ConnectionState.CONNECTING ||
            keepAliveManager.hasAnyKeepAliveEnabled()
        ) {
            START_STICKY
        } else {
            START_NOT_STICKY
        }
    }

    override fun onBind(intent: Intent): IBinder = MumlaBinder(this)

    override fun disconnect() {
        lastJoinedChannelId = -1
        lastConnectedServerKey = null
        super.disconnect()
    }

    override fun onDestroy() {
        keepAliveManager.onSessionActiveChanged(false)
        keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
        connectionNotification?.hide()
        connectionNotification = null
        reconnectNotification?.hide()
        reconnectNotification = null

        PreferenceManager.getDefaultSharedPreferences(this)
            .unregisterOnSharedPreferenceChangeListener(this)
        runCatching { unregisterReceiver(talkReceiver) }
        unregisterObserver(observer)
        tts?.shutdown()
        messageNotification.dismiss()
        super.onDestroy()
    }

    override fun onConnectionSynchronized() {
        try {
            super.onConnectionSynchronized()
        } catch (e: RuntimeException) {
            Log.d(TAG, "exception in onConnectionSynchronized: $e")
            return
        }

        if (settings.isMuted() || settings.isDeafened()) {
            setDecoupledMuteDeafState(settings.isMuted(), settings.isDeafened())
        }

        val filter = IntentFilter(TalkBroadcastReceiver.BROADCAST_TALK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            registerReceiver(talkReceiver, filter, RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(talkReceiver, filter)
        }

        if (settings.isHotCornerEnabled()) {
            hotCorner.setShown(true)
        }
        if (settings.isHandsetMode()) {
            setProximitySensorOn(true)
        }
    }

    override fun onConnectionDisconnected(e: HumlaException?) {
        super.onConnectionDisconnected(e)
        effectiveSelfDeafened = false
        keepAliveManager.onSessionActiveChanged(false)
        runCatching { unregisterReceiver(talkReceiver) }
        channelOverlay.hide()
        hotCorner.setShown(false)
        setProximitySensorOn(false)
        clearMessageLog()
        messageNotification.dismiss()
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences, key: String?) {
        if (key == null) return
        val changedExtras = Bundle()
        var requiresReconnect = false
        when (key) {
            Settings.PREF_INPUT_METHOD -> {
                val inputMethod = settings.getHumlaInputMethod()
                changedExtras.putInt(EXTRAS_TRANSMIT_MODE, inputMethod)
                channelOverlay.setPushToTalkShown(inputMethod == Constants.TRANSMIT_PUSH_TO_TALK)
            }
            Settings.PREF_HANDSET_MODE -> {
                setProximitySensorOn(isConnectionEstablished && settings.isHandsetMode())
                changedExtras.putInt(
                    EXTRAS_AUDIO_STREAM,
                    if (settings.isHandsetMode()) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_MUSIC,
                )
            }
            Settings.PREF_THRESHOLD ->
                changedExtras.putFloat(EXTRAS_DETECTION_THRESHOLD, settings.getDetectionThreshold())
            Settings.PREF_HOT_CORNER_KEY -> {
                hotCorner.setGravity(settings.getHotCornerGravity())
                hotCorner.setShown(isConnectionEstablished && settings.isHotCornerEnabled())
            }
            Settings.PREF_USE_TTS -> {
                if (tts == null && settings.isTextToSpeechEnabled()) {
                    tts = TextToSpeech(this, ttsInitListener)
                } else if (tts != null && !settings.isTextToSpeechEnabled()) {
                    tts?.shutdown()
                    tts = null
                }
            }
            Settings.PREF_SHORT_TTS_MESSAGES ->
                shortTtsMessagesEnabled = settings.isShortTextToSpeechMessagesEnabled()
            Settings.PREF_AMPLITUDE_BOOST ->
                changedExtras.putFloat(EXTRAS_AMPLITUDE_BOOST, settings.getAmplitudeBoostMultiplier())
            Settings.PREF_HALF_DUPLEX ->
                changedExtras.putBoolean(EXTRAS_HALF_DUPLEX, settings.isHalfDuplex())
            Settings.PREF_PREPROCESSOR_ENABLED ->
                changedExtras.putBoolean(EXTRAS_ENABLE_PREPROCESSOR, settings.isPreprocessorEnabled())
            Settings.PREF_ECHO_CANCELLATION_METHOD ->
                changedExtras.putString(EXTRAS_ECHO_CANCELLATION_METHOD, settings.getEchoCancellationMethod())
            Settings.PREF_PTT_SOUND ->
                pttSoundEnabled = settings.isPttSoundEnabled()
            Settings.PREF_INPUT_QUALITY ->
                changedExtras.putInt(EXTRAS_INPUT_QUALITY, settings.getInputQuality())
            Settings.PREF_INPUT_RATE ->
                changedExtras.putInt(EXTRAS_INPUT_RATE, settings.getInputSampleRate())
            Settings.PREF_FRAMES_PER_PACKET ->
                changedExtras.putInt(EXTRAS_FRAMES_PER_PACKET, settings.getFramesPerPacket())
            Settings.PREF_KEEP_ALIVE_SILENT_AUDIO,
            Settings.PREF_KEEP_ALIVE_WAKE_LOCK,
            Settings.PREF_KEEP_ALIVE_SHIZUKU,
            Settings.PREF_KEEP_ALIVE_ROOT -> {
                keepAliveManager.syncWithSettings(applyPrivilegedNow = false)
                updateForegroundNotificationForIdleOrReconnect()
            }
            Settings.PREF_CERT_ID,
            Settings.PREF_FORCE_TCP,
            Settings.PREF_USE_TOR,
            Settings.PREF_DISABLE_OPUS -> requiresReconnect = true
        }
        if (changedExtras.size() > 0) {
            try {
                requiresReconnect = requiresReconnect or configureExtras(changedExtras)
            } catch (e: AudioException) {
                e.printStackTrace()
            }
        }
        if (requiresReconnect && isConnectionEstablished) {
            Toast.makeText(this, R.string.change_requires_reconnect, Toast.LENGTH_LONG).show()
        }
    }

    @SuppressLint("WakelockTimeout")
    private fun setProximitySensorOn(on: Boolean) {
        if (on) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            proximityLock = pm.newWakeLock(PROXIMITY_SCREEN_OFF_WAKE_LOCK, "Mumla:Proximity").apply {
                acquire()
            }
        } else {
            proximityLock?.let { if (it.isHeld) it.release() }
            proximityLock = null
        }
    }

    private fun updateForegroundNotificationForIdleOrReconnect() {
        if (isConnectionEstablished ||
            connectionState == ConnectionState.CONNECTED ||
            connectionState == ConnectionState.CONNECTING
        ) {
            return
        }
        val tor = if (settings.isTorEnabled()) " (Tor)" else ""
        when {
            isReconnecting -> {
                val text = getString(R.string.status_notify_reconnecting) + tor
                val notif = connectionNotification ?: MumlaConnectionNotification.create(
                    this@MumlaService,
                    text,
                    this@MumlaService,
                ).also { connectionNotification = it }
                notif.setForegroundMode(MumlaConnectionNotification.ForegroundMode.RECONNECTING)
                notif.setActionsShown(false)
                notif.setCustomContentText(text)
                notif.show()
            }
            keepAliveManager.hasAnyKeepAliveEnabled() -> {
                val text = getString(R.string.keep_alive_idle_notify)
                val notif = connectionNotification ?: MumlaConnectionNotification.create(
                    this@MumlaService,
                    text,
                    this@MumlaService,
                ).also { connectionNotification = it }
                notif.setForegroundMode(MumlaConnectionNotification.ForegroundMode.KEEP_ALIVE_IDLE)
                notif.setActionsShown(false)
                notif.setCustomContentText(text)
                notif.show()
            }
            else -> {
                connectionNotification?.hide()
                connectionNotification = null
            }
        }
    }

    private fun updateConnectionNotificationAudioState(muted: Boolean, deafened: Boolean) {
        connectionNotification?.let { notif ->
            val tor = if (settings.isTorEnabled()) " (Tor)" else ""
            val contentText = when {
                muted && deafened -> getString(R.string.status_notify_muted_and_deafened)
                muted -> getString(R.string.status_notify_muted)
                deafened -> getString(R.string.status_notify_deafened)
                else -> getString(R.string.connected) + tor
            }
            notif.setCustomContentText(contentText)
            notif.show()
        }
    }

    override fun setDecoupledMuteDeafState(muted: Boolean, deafened: Boolean) {
        if (!isConnectionEstablished) return
        val state = MuteDeafenPolicy.resolve(wantMuted = muted, wantDeafened = deafened)
        effectiveSelfDeafened = state.selfDeafened
        setOutputMuted(state.localOutputMuted)
        setSelfMuteDeafState(state.serverSelfMute, state.serverSelfDeaf)
        settings.setMutedAndDeafened(state.selfMuted, state.selfDeafened)
        updateConnectionNotificationAudioState(state.selfMuted, state.selfDeafened)
        channelOverlay.refresh()
        localAudioStateListener?.invoke()
    }

    override fun toggleSelfMuteDecoupled() {
        val user = runCatching { sessionUser }.getOrNull() ?: return
        val next = MuteDeafenPolicy.toggleMute(user.isSelfMuted, effectiveSelfDeafened)
        setDecoupledMuteDeafState(next.selfMuted, next.selfDeafened)
    }

    override fun toggleSelfDeafenDecoupled() {
        val user = runCatching { sessionUser }.getOrNull() ?: return
        val next = MuteDeafenPolicy.toggleDeafen(user.isSelfMuted, effectiveSelfDeafened)
        setDecoupledMuteDeafState(next.selfMuted, next.selfDeafened)
    }

    override fun isLocalDeafened(): Boolean = effectiveSelfDeafened || isOutputMuted

    override fun setLocalAudioStateListener(listener: (() -> Unit)?) {
        localAudioStateListener = listener
    }

    override fun onMuteToggled() {
        if (isConnectionEstablished) {
            toggleSelfMuteDecoupled()
        }
    }

    override fun onDeafenToggled() {
        if (isConnectionEstablished) {
            toggleSelfDeafenDecoupled()
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun closeSystemDialogsLegacy() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            runCatching {
                applicationContext.sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
            }
        }
    }

    override fun onOverlayToggled() {
        closeSystemDialogsLegacy()
        if (!channelOverlay.isShown()) {
            if (!android.provider.Settings.canDrawOverlays(applicationContext)) {
                val intent = Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName"),
                ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                startActivity(intent)
                Toast.makeText(this, R.string.grant_perm_draw_over_apps, Toast.LENGTH_LONG).show()
                return
            }
            channelOverlay.show()
        } else {
            channelOverlay.hide()
        }
    }

    override fun onReconnectNotificationDismissed() {
        errorShown = true
    }

    override fun reconnect() {
        connect()
    }

    override fun onCancelReconnectRequested() {
        cancelReconnect()
    }

    override fun cancelReconnect() {
        reconnectNotification?.hide()
        reconnectNotification = null
        super.cancelReconnect()
        updateForegroundNotificationForIdleOrReconnect()
    }

    override fun setOverlayShown(showOverlay: Boolean) {
        if (showOverlay) {
            if (!channelOverlay.isShown()) {
                if (!android.provider.Settings.canDrawOverlays(applicationContext)) {
                    val intent = Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName"),
                    ).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK }
                    startActivity(intent)
                    Toast.makeText(this, R.string.grant_perm_draw_over_apps, Toast.LENGTH_LONG).show()
                    return
                }
                channelOverlay.show()
            }
        } else {
            channelOverlay.hide()
        }
    }

    override fun isOverlayShown(): Boolean = channelOverlay.isShown()

    override fun clearChatNotifications() {
        messageNotification.dismiss()
    }

    override fun markErrorShown() {
        errorShown = true
        if (reconnectNotification != null && !isReconnecting) {
            reconnectNotification?.hide()
            reconnectNotification = null
        }
    }

    override fun isErrorShown(): Boolean = errorShown

    override fun onTalkKeyDown() {
        if (isConnectionEstablished && settings.getInputMethod() == Settings.ARRAY_INPUT_METHOD_PTT) {
            if (!settings.isPushToTalkToggle() && !isTalking) {
                setTalkingState(true)
            }
        }
    }

    override fun onTalkKeyUp() {
        if (isConnectionEstablished && settings.getInputMethod() == Settings.ARRAY_INPUT_METHOD_PTT) {
            if (settings.isPushToTalkToggle()) {
                setTalkingState(!isTalking)
            } else if (isTalking) {
                setTalkingState(false)
            }
        }
    }

    override fun getMessageLog(): List<IChatMessage> =
        synchronized(messageLog) { messageLog.toList() }

    override fun clearMessageLog() {
        messageLog.clear()
    }

    override fun setSuppressNotifications(suppressNotifications: Boolean) {
        this.suppressNotifications = suppressNotifications
    }

    override fun sendUserTextMessage(session: Int, message: String): Message {
        val msg = super.sendUserTextMessage(session, message)
        messageLog.add(IChatMessage.TextMessage(msg))
        return msg
    }

    override fun sendChannelTextMessage(channel: Int, message: String, tree: Boolean): Message {
        val msg = super.sendChannelTextMessage(channel, message, tree)
        messageLog.add(IChatMessage.TextMessage(msg))
        return msg
    }

    class MumlaBinder(private val service: MumlaService) : Binder() {
        fun getService(): IMumlaService = service
    }

    companion object {
        private val TAG = MumlaService::class.java.name
        const val ACTION_SYNC_KEEP_ALIVE = "moe.nec.muable.SYNC_KEEP_ALIVE"
        const val PROXIMITY_SCREEN_OFF_WAKE_LOCK = 32
        const val TTS_THRESHOLD = 250
        const val RECONNECT_DELAY = 10000
    }
}
