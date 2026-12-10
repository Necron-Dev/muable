/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service.ipc

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import se.lublin.humla.IHumlaService

class TalkBroadcastReceiver(
    private val service: IHumlaService,
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == BROADCAST_TALK) {
            if (!service.isConnected) return
            val session = service.HumlaSession()
            when (intent.getStringExtra(EXTRA_TALK_STATUS) ?: TALK_STATUS_TOGGLE) {
                TALK_STATUS_ON -> session.setTalkingState(true)
                TALK_STATUS_OFF -> session.setTalkingState(false)
                TALK_STATUS_TOGGLE -> session.setTalkingState(!session.isTalking)
            }
        } else {
            throw UnsupportedOperationException("Unsupported action: ${intent.action}")
        }
    }

    companion object {
        const val BROADCAST_TALK = "moe.nec.muable.action.TALK"
        const val EXTRA_TALK_STATUS = "status"
        const val TALK_STATUS_ON = "on"
        const val TALK_STATUS_OFF = "off"
        const val TALK_STATUS_TOGGLE = "toggle"
    }
}
