/*
 * Copyright (C) 2015 Andrew Comminos
 * Copyright (C) 2026 Mumla Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import moe.nec.muable.R

class MumlaReconnectNotification(
    private val context: Context,
    private val listener: OnActionListener,
) {
    private var receiverRegistered = false

    private val notificationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BROADCAST_DISMISS -> listener.onReconnectNotificationDismissed()
                BROADCAST_RECONNECT -> listener.reconnect()
                BROADCAST_CANCEL_RECONNECT -> listener.cancelReconnect()
            }
        }
    }

    fun show(error: String, autoReconnect: Boolean) {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BROADCAST_DISMISS)
                addAction(BROADCAST_RECONNECT)
                addAction(BROADCAST_CANCEL_RECONNECT)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    context.registerReceiver(notificationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    context.registerReceiver(notificationReceiver, filter)
                }
                receiverRegistered = true
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        var channelId = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            channelId = "reconnecting_channel"
            val chan = NotificationChannel(channelId, "Reconnecting", NotificationManager.IMPORTANCE_DEFAULT)
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(chan)
        }

        val flags = PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val dismissIntent = Intent(BROADCAST_DISMISS).setPackage(context.packageName)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_LIGHTS)
            .setContentTitle(context.getString(R.string.mumlaDisconnected))
            .setContentText(error)
            .setDeleteIntent(PendingIntent.getBroadcast(context, 10, dismissIntent, flags))

        if (autoReconnect) {
            val cancelIntent = Intent(BROADCAST_CANCEL_RECONNECT).setPackage(context.packageName)
            builder.addAction(
                R.drawable.ic_action_delete_dark,
                context.getString(R.string.cancel_reconnect),
                PendingIntent.getBroadcast(context, 11, cancelIntent, flags),
            )
            builder.setOngoing(true)
        } else {
            val reconnectIntent = Intent(BROADCAST_RECONNECT).setPackage(context.packageName)
            builder.addAction(
                R.drawable.ic_action_move,
                context.getString(R.string.reconnect),
                PendingIntent.getBroadcast(context, 12, reconnectIntent, flags),
            )
        }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }

    fun hide() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(notificationReceiver) }
            receiverRegistered = false
        }
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    interface OnActionListener {
        fun onReconnectNotificationDismissed()
        fun reconnect()
        fun cancelReconnect()
    }

    companion object {
        private const val NOTIFICATION_ID = 2
        private const val BROADCAST_DISMISS = "b_dismiss"
        private const val BROADCAST_RECONNECT = "b_reconnect"
        private const val BROADCAST_CANCEL_RECONNECT = "b_cancel_reconnect"

        fun show(
            context: Context,
            error: String,
            autoReconnect: Boolean,
            listener: OnActionListener,
        ): MumlaReconnectNotification {
            return MumlaReconnectNotification(context, listener).apply {
                show(error, autoReconnect)
            }
        }
    }
}
