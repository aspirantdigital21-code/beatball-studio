package com.pxr.beatball.render3d

import org.junit.Assert.*
import org.junit.Test

class PreviewPerformanceTest {
    @Test fun unchangedTransformDoesNotResubmit() {
        val s=TransformStamp()
        assertTrue(s.changed(1f,2f,3f,0f,0f,0f,1f,1f,1f))
        assertFalse(s.changed(1f,2f,3f,0f,0f,0f,1f,1f,1f))
        assertTrue(s.changed(1f,2f,3f,0f,0f,1f,1f,1f,1f))
        assertTrue(s.changed(1f,2f,3f,0f,0f,0f,1f,1f,1f))
    }
    @Test fun frameStatsDistinguishRejectedSubmissions() {
        val s=PreviewStats()
        assertNull(s.record(1L,10_000_000L,true))
        assertNull(s.record(1_000_000_001L,20_000_000L,false))
        val line=s.record(2_000_000_001L,6_000_000L,true)!!
        assertTrue(line.contains("attempts=3 accepted=2 rejected=1"))
        assertTrue(line.contains("cpuOver16ms=1"))
    }
}
