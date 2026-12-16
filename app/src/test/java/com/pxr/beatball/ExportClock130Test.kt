package com.pxr.beatball
import com.pxr.beatball.export.*
import org.junit.Assert.*
import org.junit.Test

class ExportClock130Test {
    @Test fun fiveMinuteFrameClockHasNoAccumulatedDrift(){
        for(fps in listOf(24,30,60,120)){
            val clock=ExportFrameClock(300.0,fps,0.0)
            assertEquals(300*fps,clock.count)
            var last=-1L
            for(i in 0 until clock.count){
                val pts=clock.ptsNanos(i)
                assertTrue(pts>last);last=pts
                assertEquals(i.toDouble()/fps,clock.sceneTime(i),1e-12)
            }
            assertEquals((clock.count-1L)*1_000_000_000L/fps,last)
        }
    }
    @Test fun signedOffsetClampsSceneNotVideoPts(){
        val negative=ExportFrameClock(1.01,60,-.2)
        assertEquals(61,negative.count)
        assertEquals(0.0,negative.sceneTime(0),0.0)
        assertEquals(0L,negative.ptsNanos(0))
        val positive=ExportFrameClock(1.01,60,.3)
        assertEquals(1.01,positive.sceneTime(60),0.0)
        assertEquals(1_000_000_000L,positive.ptsNanos(60))
    }
    @Test fun watchdogResetsOnlyOnProgress(){
        var now=0L
        val watchdog=ExportWatchdog(100){now}
        now=99;watchdog.check("codec");watchdog.progress()
        now=198;watchdog.check("codec")
        now=199
        try{watchdog.check("codec");fail("Stall not detected")}catch(e:IllegalStateException){assertTrue(e.message!!.contains("codec"))}
    }
}
