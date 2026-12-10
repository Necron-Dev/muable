/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import se.lublin.humla.HumlaService
import se.lublin.humla.protobuf.Mumble
import se.lublin.humla.util.HumlaException

class ReconnectPolicyTest {

    @Test
    fun `shouldAutoReconnect retries on transient errors and ghost session rejections`() {
        val connErr = HumlaException("timeout", HumlaException.HumlaDisconnectReason.CONNECTION_ERROR)
        val otherErr = HumlaException("io", HumlaException.HumlaDisconnectReason.OTHER_ERROR)
        val ghostReject = HumlaException(
            Mumble.Reject.newBuilder()
                .setType(Mumble.Reject.RejectType.UsernameInUse)
                .setReason("That username is already in use")
                .build(),
        )
        val fullReject = HumlaException(
            Mumble.Reject.newBuilder()
                .setType(Mumble.Reject.RejectType.ServerFull)
                .build(),
        )
        val badPwReject = HumlaException(
            Mumble.Reject.newBuilder()
                .setType(Mumble.Reject.RejectType.WrongServerPW)
                .build(),
        )
        val kicked = HumlaException(
            Mumble.UserRemove.newBuilder()
                .setSession(1)
                .setBan(false)
                .setReason("kicked")
                .build(),
        )

        assertTrue(HumlaService.shouldAutoReconnect(connErr, true, false))
        assertTrue(HumlaService.shouldAutoReconnect(otherErr, true, false))
        assertTrue(HumlaService.shouldAutoReconnect(null, true, false))
        assertTrue(HumlaService.shouldAutoReconnect(ghostReject, true, false))
        assertTrue(HumlaService.shouldAutoReconnect(fullReject, true, false))

        assertFalse(HumlaService.shouldAutoReconnect(badPwReject, true, false))
        assertFalse(HumlaService.shouldAutoReconnect(kicked, true, false))
        assertFalse(HumlaService.shouldAutoReconnect(connErr, false, false))
        assertFalse(HumlaService.shouldAutoReconnect(connErr, true, true))
    }

    @Test
    fun `getReconnectDelayMs uses progressive backoff capped by max delay`() {
        assertEquals(1500, HumlaService.getReconnectDelayMs(0, 10000))
        assertEquals(3000, HumlaService.getReconnectDelayMs(1, 10000))
        assertEquals(5000, HumlaService.getReconnectDelayMs(2, 10000))
        assertEquals(8000, HumlaService.getReconnectDelayMs(3, 10000))
        assertEquals(10000, HumlaService.getReconnectDelayMs(4, 10000))
        assertEquals(10000, HumlaService.getReconnectDelayMs(20, 10000))
        assertEquals(4000, HumlaService.getReconnectDelayMs(4, 4000))
    }
}
