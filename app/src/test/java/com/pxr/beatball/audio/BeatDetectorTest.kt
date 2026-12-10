package com.pxr.beatball.audio

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class BeatDetectorTest {
    @Test fun syntheticClickTrack() {
        val rate = 44100
        val expected = DoubleArray(19) { 0.5 + it * 0.5 }
        val pcm = FloatArray(rate * 10)
        for (time in expected) pcm[(time * rate).toInt()] = 1f
        val result = BeatDetector.pick(BeatDetector.analyze(pcm, rate))
        assertEquals(expected.size, result.beats.size)
        expected.forEachIndexed { i, t -> assertTrue(abs(t - result.beats[i]) <= 0.04) }
        assertTrue(result.bpm in 118..122)
    }

    @Test fun silenceHasNoBeats() {
        val result = BeatDetector.pick(BeatDetector.analyze(FloatArray(44100), 44100))
        assertEquals(0, result.beats.size)
        assertEquals(0, result.bpm)
    }
}
