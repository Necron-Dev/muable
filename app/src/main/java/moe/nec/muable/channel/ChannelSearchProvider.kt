/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.channel

import android.app.SearchManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.ServiceConnection
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.IBinder
import android.util.Log
import se.lublin.humla.IHumlaService
import se.lublin.humla.model.IChannel
import se.lublin.humla.model.IUser
import moe.nec.muable.R
import moe.nec.muable.service.MumlaService
import java.util.Locale

class ChannelSearchProvider : ContentProvider() {
    @Volatile
    private var service: IHumlaService? = null
    private val serviceLock = Object()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            service = (binder as MumlaService.MumlaBinder).getService()
            synchronized(serviceLock) {
                serviceLock.notifyAll()
            }
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    override fun onCreate(): Boolean = true

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?,
    ): Cursor? {
        val ctx = context ?: return null
        if (service == null) {
            ctx.bindService(Intent(ctx, MumlaService::class.java), connection, 0)
            synchronized(serviceLock) {
                if (service == null) {
                    runCatching { serviceLock.wait(5000) }
                }
                if (service == null) {
                    Log.v(TAG, "Failed to connect to service from search provider")
                    return null
                }
            }
        }

        val boundService = service ?: return null
        if (!boundService.isConnected) return null
        val session = boundService.HumlaSession()
        val query = selectionArgs?.joinToString(" ")?.lowercase(Locale.getDefault()) ?: ""

        val cursor = MatrixCursor(
            arrayOf(
                "_ID",
                SearchManager.SUGGEST_COLUMN_INTENT_EXTRA_DATA,
                SearchManager.SUGGEST_COLUMN_TEXT_1,
                SearchManager.SUGGEST_COLUMN_ICON_1,
                SearchManager.SUGGEST_COLUMN_TEXT_2,
                SearchManager.SUGGEST_COLUMN_INTENT_DATA,
            ),
        )

        val channels = mutableListOf<IChannel>()
        collectChannels(session.rootChannel, query, channels)
        val users = mutableListOf<IUser>()
        collectUsers(session.rootChannel, query, users)

        channels.forEachIndexed { idx, channel ->
            cursor.addRow(
                arrayOf(
                    idx,
                    INTENT_DATA_CHANNEL,
                    channel.name,
                    R.drawable.ic_action_channels,
                    ctx.resources.getQuantityString(
                        R.plurals.search_channel_users,
                        channel.subchannelUserCount,
                        channel.subchannelUserCount,
                    ),
                    channel.id,
                ),
            )
        }
        users.forEachIndexed { idx, user ->
            cursor.addRow(
                arrayOf(
                    idx,
                    INTENT_DATA_USER,
                    user.name,
                    R.drawable.ic_action_user_dark,
                    ctx.getString(R.string.user),
                    user.session,
                ),
            )
        }
        return cursor
    }

    private fun collectUsers(root: IChannel?, query: String, out: MutableList<IUser>) {
        if (root == null) return
        for (user in root.users) {
            if (user?.name?.lowercase(Locale.getDefault())?.contains(query) == true) {
                out += user
            }
        }
        for (sub in root.subchannels) {
            collectUsers(sub, query, out)
        }
    }

    private fun collectChannels(root: IChannel?, query: String, out: MutableList<IChannel>) {
        if (root == null) return
        if (root.name?.lowercase(Locale.getDefault())?.contains(query) == true) {
            out += root
        }
        for (sub in root.subchannels) {
            collectChannels(sub, query, out)
        }
    }

    companion object {
        private val TAG = ChannelSearchProvider::class.java.name
        const val INTENT_DATA_CHANNEL = "channel"
        const val INTENT_DATA_USER = "user"
    }
}
