/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable.service

/**
 * Resolved audio mute/deafen state decoupling local output deafening from server self-mute.
 * Standard Mumble/Murmur servers automatically force self_mute=true whenever self_deaf=true is sent;
 * keeping server self_deaf=false while muting local audio output allows speaking while deafened.
 */
data class DecoupledAudioState(
    val selfMuted: Boolean,
    val selfDeafened: Boolean,
    val serverSelfMute: Boolean,
    val serverSelfDeaf: Boolean,
    val localOutputMuted: Boolean,
)

object MuteDeafenPolicy {
    fun resolve(wantMuted: Boolean, wantDeafened: Boolean): DecoupledAudioState {
        val serverDeaf = wantMuted && wantDeafened
        return DecoupledAudioState(
            selfMuted = wantMuted,
            selfDeafened = wantDeafened,
            serverSelfMute = wantMuted,
            serverSelfDeaf = serverDeaf,
            localOutputMuted = wantDeafened,
        )
    }

    fun toggleMute(currentMuted: Boolean, currentDeafened: Boolean): DecoupledAudioState =
        resolve(wantMuted = !currentMuted, wantDeafened = currentDeafened)

    fun toggleDeafen(currentMuted: Boolean, currentDeafened: Boolean): DecoupledAudioState =
        resolve(wantMuted = currentMuted, wantDeafened = !currentDeafened)
}
