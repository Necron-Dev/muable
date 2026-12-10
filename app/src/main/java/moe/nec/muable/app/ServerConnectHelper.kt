/*
 * Copyright (C) 2014 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.app

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import se.lublin.humla.HumlaService
import se.lublin.humla.model.Server
import se.lublin.humla.net.HumlaConnection
import moe.nec.muable.BuildConfig
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.db.MumlaDatabase
import moe.nec.muable.service.MumlaService
import moe.nec.muable.util.MumlaTrustStore
import java.net.InetSocketAddress
import java.net.Socket

object ServerConnectHelper {

    suspend fun buildConnectIntent(
        context: Context,
        database: MumlaDatabase,
        settings: Settings,
        server: Server,
    ): Intent = withContext(Dispatchers.IO) {
        val inputMethod = settings.getHumlaInputMethod()
        val audioSource = if (settings.isHandsetMode()) {
            MediaRecorder.AudioSource.DEFAULT
        } else {
            MediaRecorder.AudioSource.MIC
        }
        val audioStream = if (settings.isHandsetMode()) {
            AudioManager.STREAM_VOICE_CALL
        } else {
            AudioManager.STREAM_MUSIC
        }

        Intent(context, MumlaService::class.java).apply {
            action = HumlaService.ACTION_CONNECT
            putExtra(HumlaService.EXTRAS_SERVER, server)
            putExtra(
                HumlaService.EXTRAS_CLIENT_NAME,
                "${context.getString(R.string.app_name)} ${BuildConfig.VERSION_NAME}",
            )
            putExtra(HumlaService.EXTRAS_TRANSMIT_MODE, inputMethod)
            putExtra(HumlaService.EXTRAS_DETECTION_THRESHOLD, settings.getDetectionThreshold())
            putExtra(HumlaService.EXTRAS_AMPLITUDE_BOOST, settings.getAmplitudeBoostMultiplier())
            putExtra(HumlaService.EXTRAS_AUTO_RECONNECT, settings.isAutoReconnectEnabled())
            putExtra(HumlaService.EXTRAS_AUTO_RECONNECT_DELAY, MumlaService.RECONNECT_DELAY)
            putExtra(HumlaService.EXTRAS_USE_OPUS, !settings.isOpusDisabled())
            putExtra(HumlaService.EXTRAS_INPUT_RATE, settings.getInputSampleRate())
            putExtra(HumlaService.EXTRAS_INPUT_QUALITY, settings.getInputQuality())
            putExtra(HumlaService.EXTRAS_FORCE_TCP, settings.isTcpForced())
            putExtra(HumlaService.EXTRAS_USE_TOR, settings.isTorEnabled())
            putStringArrayListExtra(
                HumlaService.EXTRAS_ACCESS_TOKENS,
                ArrayList(database.getAccessTokens(server.id)),
            )
            putExtra(HumlaService.EXTRAS_AUDIO_SOURCE, audioSource)
            putExtra(HumlaService.EXTRAS_AUDIO_STREAM, audioStream)
            putExtra(HumlaService.EXTRAS_FRAMES_PER_PACKET, settings.getFramesPerPacket())
            putExtra(HumlaService.EXTRAS_TRUST_STORE, MumlaTrustStore.getTrustStorePath(context))
            putExtra(HumlaService.EXTRAS_TRUST_STORE_PASSWORD, MumlaTrustStore.TRUST_STORE_PASSWORD)
            putExtra(HumlaService.EXTRAS_TRUST_STORE_FORMAT, MumlaTrustStore.TRUST_STORE_FORMAT)
            putExtra(HumlaService.EXTRAS_HALF_DUPLEX, settings.isHalfDuplex())
            putExtra(HumlaService.EXTRAS_ENABLE_PREPROCESSOR, settings.isPreprocessorEnabled())
            putExtra(HumlaService.EXTRAS_ECHO_CANCELLATION_METHOD, settings.getEchoCancellationMethod())

            if (server.isSaved) {
                putIntegerArrayListExtra(
                    HumlaService.EXTRAS_LOCAL_MUTE_HISTORY,
                    ArrayList(database.getLocalMutedUsers(server.id)),
                )
                putIntegerArrayListExtra(
                    HumlaService.EXTRAS_LOCAL_IGNORE_HISTORY,
                    ArrayList(database.getLocalIgnoredUsers(server.id)),
                )
            }

            if (settings.isUsingCertificate()) {
                val certBytes = database.getCertificateData(settings.getDefaultCertificate())
                if (certBytes != null) {
                    putExtra(HumlaService.EXTRAS_CERTIFICATE, certBytes)
                }
            }
        }
    }

    suspend fun isTorPortOpen(timeoutMs: Int = 2000): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.connect(
                    InetSocketAddress(HumlaConnection.TOR_HOST, HumlaConnection.TOR_PORT),
                    timeoutMs,
                )
                true
            }
        }.getOrDefault(false)
    }
}
