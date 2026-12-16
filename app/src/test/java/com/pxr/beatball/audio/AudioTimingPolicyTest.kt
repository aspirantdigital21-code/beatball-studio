package com.pxr.beatball.audio

import org.junit.Assert.*
import org.junit.Test

class AudioTimingPolicyTest {
    @Test fun durationBoundariesAreExplicit() {
        for (seconds in listOf(30.0,90.0,120.0,180.0,300.0))
            AudioDurationPolicy.requireMediaDuration(seconds)
        for (seconds in listOf(300.001,301.0)) {
            try { AudioDurationPolicy.requireMediaDuration(seconds); fail("Expected explicit rejection") }
            catch (expected: IllegalArgumentException) { }
        }
        assertEquals(300,AudioDurationPolicy.PIANO_SECONDS)
        for(rate in listOf(44100,48000))assertEquals(rate*300*2,AudioDurationPolicy.sampleCapacity(rate,300.0,2))
        assertEquals(30,AudioDurationPolicy.DEMUCS_CHUNK_SECONDS)
    }

    @Test fun framePtsAtBothSampleRates() {
        for (rate in listOf(44_100,48_000)) {
            assertEquals(rate,AudioTiming.frameIndex(1_250_000,250_000,rate))
            assertEquals(-rate/2,AudioTiming.frameIndex(0,500_000,rate))
            assertEquals(0,AudioTiming.frameIndex(250_000,250_000,rate))
        }
        assertEquals(23_220L,AudioTiming.normalizedPts(273_220,250_000))
    }

    @Test fun firstAuthoritativeAnchorLocksImmediately() {
        val c=PlaybackClock()
        c.sample(0,3.0,10.0)
        assertEquals(2.5,c.sample(20_000_000,2.5,10.0,true),0.0)
        c.reset()
        assertEquals(7.0,c.sample(30_000_000,7.0,10.0,true),0.0)
    }

    @Test fun sceneTimeClampsLookahead() {
        assertEquals(90.0,AudioTiming.sceneTime(90.025,90.0),0.0)
        assertEquals(0.0,AudioTiming.sceneTime(-0.1,90.0),0.0)
    }

    @Test fun analyzerUsesAllSuppliedPcm() {
        val rate=1024
        val duration=300
        val a=BeatDetector.analyze(FloatArray(rate*duration),rate)
        assertEquals(1+(rate*duration-BeatDetector.FFT_SIZE)/BeatDetector.HOP,a.flux.size)
    }
}
