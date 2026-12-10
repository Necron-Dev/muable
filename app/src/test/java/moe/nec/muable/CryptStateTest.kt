/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import se.lublin.humla.net.CryptState

class CryptStateTest {

    private fun newKey(): ByteArray = ByteArray(CryptState.AES_BLOCK_SIZE) { (it + 1).toByte() }

    @Test
    fun `encrypt decrypt round trip handles packet loss across signed byte boundary and late arrival`() {
        val key = newKey()
        val ivA = ByteArray(CryptState.AES_BLOCK_SIZE).apply {
            this[0] = 0x7D.toByte()
            this[1] = 0x01
        }
        val ivB = ByteArray(CryptState.AES_BLOCK_SIZE).apply {
            this[0] = 0x00
            this[1] = 0x00
        }

        val sender = CryptState().apply { setKeys(key, ivA, ivB) }
        val receiver = CryptState().apply { setKeys(key, ivB, ivA) }

        val p1 = "packet-1".encodeToByteArray()
        val p2 = "packet-2".encodeToByteArray()
        val p3 = "packet-3".encodeToByteArray()
        val p4 = "packet-4".encodeToByteArray()
        val p5 = "packet-5".encodeToByteArray()

        val e1 = sender.encrypt(p1, p1.size) // iv 0x7E
        val e2 = sender.encrypt(p2, p2.size) // iv 0x7F
        val e3 = sender.encrypt(p3, p3.size) // iv 0x80 (negative signed byte!)
        val e4 = sender.encrypt(p4, p4.size) // iv 0x81
        val e5 = sender.encrypt(p5, p5.size) // iv 0x82

        // In-order packet 1
        assertArrayEquals(p1, receiver.decrypt(e1, e1.size))
        assertEquals(0, receiver.lostCount)

        // Drop packets 2, 3, 4; receive packet 5 across signed-byte wrap (0x7E -> 0x82)
        val dec5 = receiver.decrypt(e5, e5.size)
        assertNotNull("Expected packet 5 after loss across 0x80 boundary to decrypt cleanly", dec5)
        assertArrayEquals(p5, dec5)
        assertEquals(3, receiver.lostCount)

        // Late arrival of packet 3 should succeed and decrement lostCount / increment lateCount
        val dec3 = receiver.decrypt(e3, e3.size)
        assertNotNull("Expected late packet 3 to decrypt cleanly", dec3)
        assertArrayEquals(p3, dec3)
        assertEquals(1, receiver.lateCount)
        assertEquals(2, receiver.lostCount)

        // Duplicate replay of packets 3 and 5 must be rejected
        assertNull(receiver.decrypt(e5, e5.size))
        assertNull(receiver.decrypt(e3, e3.size))
    }

    @Test
    fun `setDecryptIV clears history and allows resynced packets`() {
        val key = newKey()
        val iv = ByteArray(CryptState.AES_BLOCK_SIZE).apply {
            this[0] = 0x10
            this[1] = 0x02
        }
        val sender = CryptState().apply { setKeys(key, iv, iv) }
        val receiver = CryptState().apply { setKeys(key, iv, iv) }

        val plain = "resync-test".encodeToByteArray()
        val enc = sender.encrypt(plain, plain.size)
        assertArrayEquals(plain, receiver.decrypt(enc, enc.size))

        // Roll decrypt IV back cleanly via setDecryptIV (simulating CryptSetup resync from server)
        receiver.setDecryptIV(iv)
        assertEquals(1, receiver.resyncCount)
        val decAfterResync = receiver.decrypt(enc, enc.size)
        assertArrayEquals(plain, decAfterResync)
    }
}
