/*
 * Copyright (C) 2016 Andrew Comminos <andrew@comminos.com>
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
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import se.lublin.humla.model.IMessage
import moe.nec.muable.R
import moe.nec.muable.app.MumlaActivity
import moe.nec.muable.util.HtmlUtils

class MumlaMessageNotification(private val context: Context) {
    private val unreadMessages = mutableListOf<IMessage>()

    fun show(message: IMessage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        unreadMessages += message

        val style = NotificationCompat.InboxStyle().also { inbox ->
            inbox.setBigContentTitle(
                context.resources.getQuantityString(
                    R.plurals.notification_unread_many,
                    unreadMessages.size,
                    unreadMessages.size,
                ),
            )
            for (m in unreadMessages) {
                inbox.addLine(context.getString(R.string.notification_message, m.actorName, HtmlUtils.stripHtml(m.message)))
            }
        }

        val channelListIntent = Intent(context, MumlaActivity::class.java).apply {
            putExtra(MumlaActivity.EXTRA_DRAWER_FRAGMENT, MumlaActivity.DRAWER_ITEM_SERVER)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            channelListIntent,
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        var channelId = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            channelId = "message_channel"
            val channelName = context.getString(R.string.messageReceived)
            val chan = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(chan)
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setContentTitle(message.actorName)
            .setContentText(HtmlUtils.stripHtml(message.message))
            .setVibrate(VIBRATION_PATTERN)
            .setStyle(style)
            .apply {
                if (unreadMessages.isNotEmpty()) setNumber(unreadMessages.size)
            }
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    fun dismiss() {
        unreadMessages.clear()
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    companion object {
        private const val NOTIFICATION_ID = 2
        private val VIBRATION_PATTERN = longArrayOf(0L, 100L)
    }
}
