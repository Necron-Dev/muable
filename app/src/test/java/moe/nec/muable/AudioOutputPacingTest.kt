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
import org.junit.Test
import se.lublin.humla.audio.AudioOutput
import se.lublin.humla.protocol.AudioHandler

class AudioOutputPacingTest {

    private val frameDurationNanos = 20_000_000L

    @Test
    fun `instant non-blocking write sleeps remaining frame duration`() {
        val currentTick = 1_000_000_000L
        val now = currentTick + 500_000L // 0.5 ms write time

        val step = AudioOutput.computePaceStep(now, currentTick, frameDurationNanos)

        assertEquals(19_500_000L, step.sleepNanos)
        assertEquals(currentTick + frameDurationNanos, step.nextTickNanos)
    }

    @Test
    fun `sequence of 10 instant writes stays paced at 20 ms per frame`() {
        val startNanos = 1_000_000_000L
        var currentTick = startNanos
        var simulatedClock = startNanos

        repeat(10) {
            simulatedClock += 500_000L // non-blocking AudioTrack.write takes 0.5 ms
            val step = AudioOutput.computePaceStep(simulatedClock, currentTick, frameDurationNanos)
            assertEquals(19_500_000L, step.sleepNanos)
            simulatedClock += step.sleepNanos
            currentTick = step.nextTickNanos
        }

        assertEquals(10 * frameDurationNanos, simulatedClock - startNanos)
        assertEquals(startNanos + 10 * frameDurationNanos, currentTick)
    }

    @Test
    fun `minor scheduling jitter keeps target cadence and recovers on next fast frame`() {
        val currentTick = 1_000_000_000L
        val nowLate = currentTick + 23_000_000L // 3 ms past 20 ms target

        val lateStep = AudioOutput.computePaceStep(nowLate, currentTick, frameDurationNanos)
        assertEquals(0L, lateStep.sleepNanos)
        assertEquals(currentTick + frameDurationNanos, lateStep.nextTickNanos)

        val nextWriteNow = nowLate + 500_000L
        val recoveryStep = AudioOutput.computePaceStep(nextWriteNow, lateStep.nextTickNanos, frameDurationNanos)
        assertEquals(16_500_000L, recoveryStep.sleepNanos)
        assertEquals(currentTick + 2 * frameDurationNanos, recoveryStep.nextTickNanos)
    }

    @Test
    fun `large blocking write stall rebases tick without bursting to catch up`() {
        val currentTick = 1_000_000_000L
        val nowStalled = currentTick + 100_000_000L // 100 ms write stall (> 40 ms lag)

        val stallStep = AudioOutput.computePaceStep(nowStalled, currentTick, frameDurationNanos)
        assertEquals(0L, stallStep.sleepNanos)
        assertEquals(nowStalled, stallStep.nextTickNanos)

        val nextFastNow = nowStalled + 500_000L
        val nextStep = AudioOutput.computePaceStep(nextFastNow, stallStep.nextTickNanos, frameDurationNanos)
        assertEquals(19_500_000L, nextStep.sleepNanos)
        assertEquals(nowStalled + frameDurationNanos, nextStep.nextTickNanos)
    }

    @Test
    fun `computeStartThresholdFrames scales cleanly for bluetooth speaker and tiny buffers`() {
        assertEquals(AudioHandler.FRAME_SIZE * 8, AudioOutput.computeStartThresholdFrames(9620))
        assertEquals(AudioHandler.FRAME_SIZE * 4, AudioOutput.computeStartThresholdFrames(4800))
        assertEquals(1440, AudioOutput.computeStartThresholdFrames(1440))
        assertEquals(AudioHandler.FRAME_SIZE * 2, AudioOutput.computeStartThresholdFrames(480))
    }

    @Test
    fun `computeEmptyGraceTicks clamps to five through twelve paced frames`() {
        val frameSamples = AudioHandler.FRAME_SIZE * 2 // 960
        assertEquals(11, AudioOutput.computeEmptyGraceTicks(9620, frameSamples))
        assertEquals(5, AudioOutput.computeEmptyGraceTicks(3840, frameSamples))
        assertEquals(12, AudioOutput.computeEmptyGraceTicks(24000, frameSamples))
    }
}
