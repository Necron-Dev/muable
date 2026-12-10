/*
 * Copyright (C) 2026 Muable Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package moe.nec.muable

import kotlin.math.abs
import moe.nec.muable.service.KeepAliveManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepAlivePcmTest {

    @Test
    fun `generated keep-alive PCM is non-zero sub-audible and periodic`() {
        val samples = KeepAliveManager.generateSubAudibleKeepAlivePcm()
        assertEquals(24_000, samples.size)

        val nonZeroCount = samples.count { it != 0.toShort() }
        assertTrue("Expected > 85% non-zero samples, got $nonZeroCount/${samples.size}", nonZeroCount > samples.size * 0.85)

        val peak = samples.maxOf { abs(it.toInt()) }
        assertEquals(KeepAliveManager.KEEP_ALIVE_AUDIO_AMPLITUDE, peak)
        assertTrue("Peak amplitude should stay sub-audible <= 8, got $peak", peak <= 8)

        val dcOffset = abs(samples.map { it.toDouble() }.average())
        assertTrue("Expected zero DC offset, got $dcOffset", dcOffset < 0.01)

        assertEquals(0.toShort(), samples.first())
        assertTrue(abs(samples.last().toInt()) <= 1)
    }
}
