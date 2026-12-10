/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable

import moe.nec.muable.service.MuteDeafenPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MuteDeafenPolicyTest {

    @Test
    fun `resolve neither muted nor deafened`() {
        val state = MuteDeafenPolicy.resolve(wantMuted = false, wantDeafened = false)
        assertFalse(state.selfMuted)
        assertFalse(state.selfDeafened)
        assertFalse(state.serverSelfMute)
        assertFalse(state.serverSelfDeaf)
        assertFalse(state.localOutputMuted)
    }

    @Test
    fun `resolve muted only`() {
        val state = MuteDeafenPolicy.resolve(wantMuted = true, wantDeafened = false)
        assertTrue(state.selfMuted)
        assertFalse(state.selfDeafened)
        assertTrue(state.serverSelfMute)
        assertFalse(state.serverSelfDeaf)
        assertFalse(state.localOutputMuted)
    }

    @Test
    fun `resolve deafened without muted keeps server mic unmuted`() {
        val state = MuteDeafenPolicy.resolve(wantMuted = false, wantDeafened = true)
        assertFalse(state.selfMuted)
        assertTrue(state.selfDeafened)
        assertFalse(state.serverSelfMute)
        assertFalse(state.serverSelfDeaf)
        assertTrue(state.localOutputMuted)
    }

    @Test
    fun `resolve both muted and deafened syncs server deaf`() {
        val state = MuteDeafenPolicy.resolve(wantMuted = true, wantDeafened = true)
        assertTrue(state.selfMuted)
        assertTrue(state.selfDeafened)
        assertTrue(state.serverSelfMute)
        assertTrue(state.serverSelfDeaf)
        assertTrue(state.localOutputMuted)
    }

    @Test
    fun `toggle mute never changes deafen state`() {
        val fromNeither = MuteDeafenPolicy.toggleMute(currentMuted = false, currentDeafened = false)
        assertEquals(MuteDeafenPolicy.resolve(true, false), fromNeither)

        val fromMuted = MuteDeafenPolicy.toggleMute(currentMuted = true, currentDeafened = false)
        assertEquals(MuteDeafenPolicy.resolve(false, false), fromMuted)

        val fromDeafenedOnly = MuteDeafenPolicy.toggleMute(currentMuted = false, currentDeafened = true)
        assertEquals(MuteDeafenPolicy.resolve(true, true), fromDeafenedOnly)

        val fromBoth = MuteDeafenPolicy.toggleMute(currentMuted = true, currentDeafened = true)
        assertEquals(MuteDeafenPolicy.resolve(false, true), fromBoth)
    }

    @Test
    fun `toggle deafen never changes mute state`() {
        val fromNeither = MuteDeafenPolicy.toggleDeafen(currentMuted = false, currentDeafened = false)
        assertEquals(MuteDeafenPolicy.resolve(false, true), fromNeither)

        val fromDeafenedOnly = MuteDeafenPolicy.toggleDeafen(currentMuted = false, currentDeafened = true)
        assertEquals(MuteDeafenPolicy.resolve(false, false), fromDeafenedOnly)

        val fromMutedOnly = MuteDeafenPolicy.toggleDeafen(currentMuted = true, currentDeafened = false)
        assertEquals(MuteDeafenPolicy.resolve(true, true), fromMutedOnly)

        val fromBoth = MuteDeafenPolicy.toggleDeafen(currentMuted = true, currentDeafened = true)
        assertEquals(MuteDeafenPolicy.resolve(true, false), fromBoth)
    }
}
