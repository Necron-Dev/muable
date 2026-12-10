/*
 * Copyright (C) 2014 Andrew Comminos
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.util

import se.lublin.humla.model.IChannel

object ModelUtils {
    fun getChannelList(channel: IChannel?): List<IChannel> {
        if (channel == null) return emptyList()
        val channels = mutableListOf<IChannel>()
        collectChannels(channel, channels)
        return channels
    }

    private fun collectChannels(channel: IChannel, accumulator: MutableList<IChannel>) {
        accumulator += channel
        for (subc in channel.subchannels) {
            if (subc != null) {
                collectChannels(subc, accumulator)
            }
        }
    }
}
