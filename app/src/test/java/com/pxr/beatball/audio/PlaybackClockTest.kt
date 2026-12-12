package com.pxr.beatball.audio

import org.junit.Assert.*
import org.junit.Test

class PlaybackClockTest {
    @Test fun coarseTimestampDoesNotMakeMarbleMoveBackwards() {
        val c=PlaybackClock()
        var prev=c.sample(0L,0.0,20.0)
        for(i in 1..600) {
            val ns=i*16_666_667L
            val actual=ns/1e9
            val coarse=kotlin.math.floor(actual*10)/10
            val pos=c.sample(ns,coarse,20.0)
            assertTrue(pos>=prev)
            assertTrue("error ${pos-actual}",kotlin.math.abs(pos-actual)<.14)
            prev=pos
        }
    }
    @Test fun exactAudioClockAndSeekReset() {
        val c=PlaybackClock()
        assertEquals(3.0,c.sample(1L,3.0,8.0),0.0)
        assertEquals(3.02,c.sample(20_000_001L,3.02,8.0),1e-8)
        c.reset()
        assertEquals(0.0,c.sample(30_000_001L,0.0,8.0),0.0)
        assertEquals(8.0,c.sample(9_000_000_001L,8.0,8.0),0.0)
    }
    @Test fun audioAnchorReacquiredAfterStall() {
        val c=PlaybackClock()
        c.sample(0L,1.0,20.0)
        assertEquals(2.0,c.sample(1_000_000_000L,2.0,20.0),0.0)
        assertTrue(c.sample(1_016_000_000L,1.95,20.0)>=2.0)
    }
}
