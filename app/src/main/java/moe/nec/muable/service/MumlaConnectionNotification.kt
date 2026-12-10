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

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import moe.nec.muable.R
import moe.nec.muable.Settings
import moe.nec.muable.app.MumlaActivity

class MumlaConnectionNotification private constructor(
    private val service: Service,
    private var customContentText: String,
    private val listener: OnActionListener,
) {
    enum class ForegroundMode {
        VOICE,
        RECONNECTING,
        KEEP_ALIVE_IDLE,
    }

    private var actionsShown = false
    private var receiverRegistered = false
    private var foregroundMode = ForegroundMode.VOICE

    private val notificationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BROADCAST_MUTE -> listener.onMuteToggled()
                BROADCAST_DEAFEN -> listener.onDeafenToggled()
                BROADCAST_OVERLAY -> listener.onOverlayToggled()
                BROADCAST_CANCEL_RECONNECT -> listener.onCancelReconnectRequested()
            }
        }
    }

    fun setCustomContentText(text: String) {
        customContentText = text
    }

    fun setActionsShown(shown: Boolean) {
        actionsShown = shown
    }

    fun setForegroundMode(mode: ForegroundMode) {
        foregroundMode = mode
    }

    fun show() {
        createNotification()
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BROADCAST_DEAFEN)
                addAction(BROADCAST_MUTE)
                addAction(BROADCAST_OVERLAY)
                addAction(BROADCAST_CANCEL_RECONNECT)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    service.registerReceiver(notificationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    service.registerReceiver(notificationReceiver, filter)
                }
                receiverRegistered = true
            }
        }
    }

    fun hide() {
        if (receiverRegistered) {
            runCatching { service.unregisterReceiver(notificationReceiver) }
            receiverRegistered = false
        }
        service.stopForeground(Service.STOP_FOREGROUND_REMOVE)
    }

    private fun createNotification(): Notification {
        var channelId = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            channelId = "connected_channel"
            val channelName = service.getString(R.string.connected)
            val chan = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
            service.getSystemService(NotificationManager::class.java)?.createNotificationChannel(chan)
        }

        val builder = NotificationCompat.Builder(service, channelId)
            .setContentText(customContentText)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setPriority(
                if (foregroundMode == ForegroundMode.KEEP_ALIVE_IDLE) {
                    NotificationCompat.PRIORITY_LOW
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                },
            )
            .setCategory(
                if (foregroundMode == ForegroundMode.VOICE) {
                    NotificationCompat.CATEGORY_CALL
                } else {
                    NotificationCompat.CATEGORY_SERVICE
                },
            )
            .setShowWhen(false)
            .setOngoing(true)

        val flags = PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
        if (foregroundMode == ForegroundMode.VOICE && actionsShown) {
            val muteIntent = Intent(BROADCAST_MUTE).setPackage(service.packageName)
            val deafenIntent = Intent(BROADCAST_DEAFEN).setPackage(service.packageName)
            val overlayIntent = Intent(BROADCAST_OVERLAY).setPackage(service.packageName)

            builder.addAction(
                R.drawable.ic_action_microphone,
                service.getString(R.string.mute),
                PendingIntent.getBroadcast(service, 1, muteIntent, flags),
            )
            builder.addAction(
                R.drawable.ic_action_audio,
                service.getString(R.string.deafen),
                PendingIntent.getBroadcast(service, 2, deafenIntent, flags),
            )
            builder.addAction(
                R.drawable.ic_action_channels,
                service.getString(R.string.overlay),
                PendingIntent.getBroadcast(service, 3, overlayIntent, flags),
            )
        } else if (foregroundMode == ForegroundMode.RECONNECTING) {
            val cancelIntent = Intent(BROADCAST_CANCEL_RECONNECT).setPackage(service.packageName)
            builder.addAction(
                R.drawable.ic_action_delete_dark,
                service.getString(R.string.cancel_reconnect),
                PendingIntent.getBroadcast(service, 4, cancelIntent, flags),
            )
        }

        val channelListIntent = Intent(service, MumlaActivity::class.java).apply {
            putExtra(MumlaActivity.EXTRA_DRAWER_FRAGMENT, MumlaActivity.DRAWER_ITEM_SERVER)
        }
        val pendingIntent = PendingIntent.getActivity(
            service,
            0,
            channelListIntent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.setContentIntent(pendingIntent)

        val notification = builder.build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val hasRecordPermission = ContextCompat.checkSelfPermission(
                service,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            val silentAudioEnabled = Settings.getInstance(service).isKeepAliveSilentAudioEnabled()
            val serviceType = when (foregroundMode) {
                ForegroundMode.VOICE -> {
                    if (hasRecordPermission) {
                        if (silentAudioEnabled) {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                        } else {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        }
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    }
                }
                ForegroundMode.RECONNECTING,
                ForegroundMode.KEEP_ALIVE_IDLE,
                -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            }
            service.startForeground(NOTIFICATION_ID, notification, serviceType)
        } else {
            service.startForeground(NOTIFICATION_ID, notification)
        }
        return notification
    }

    interface OnActionListener {
        fun onMuteToggled()
        fun onDeafenToggled()
        fun onOverlayToggled()
        fun onCancelReconnectRequested()
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val BROADCAST_MUTE = "b_mute"
        private const val BROADCAST_DEAFEN = "b_deafen"
        private const val BROADCAST_OVERLAY = "b_overlay"
        private const val BROADCAST_CANCEL_RECONNECT = "b_notif_cancel_reconnect"

        fun create(
            service: Service,
            contentText: String,
            listener: OnActionListener,
        ): MumlaConnectionNotification = MumlaConnectionNotification(service, contentText, listener)
    }
}
