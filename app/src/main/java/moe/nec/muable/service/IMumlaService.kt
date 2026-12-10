/*
 * Copyright (C) 2017 Andrew Comminos <andrew@comminos.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

import se.lublin.humla.IHumlaService
import se.lublin.humla.model.Message

interface IMumlaService : IHumlaService {
    fun setOverlayShown(showOverlay: Boolean)
    fun isOverlayShown(): Boolean
    fun clearChatNotifications()
    fun markErrorShown()
    fun isErrorShown(): Boolean
    fun onTalkKeyDown()
    fun onTalkKeyUp()
    fun getMessageLog(): List<IChatMessage>
    fun clearMessageLog()
    fun setSuppressNotifications(suppressNotifications: Boolean)
    fun sendUserTextMessage(session: Int, message: String): Message
    fun sendChannelTextMessage(channel: Int, message: String, tree: Boolean): Message
    fun setDecoupledMuteDeafState(muted: Boolean, deafened: Boolean)
    fun toggleSelfMuteDecoupled()
    fun toggleSelfDeafenDecoupled()
    fun isLocalDeafened(): Boolean
    fun setLocalAudioStateListener(listener: (() -> Unit)?)
}
