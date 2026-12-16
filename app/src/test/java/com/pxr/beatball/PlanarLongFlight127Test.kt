package com.pxr.beatball

import com.pxr.beatball.audio.MusicKind
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.*
import org.junit.Assert.*
import org.junit.Test

class PlanarLongFlight127Test {
    @Test fun longIntervalHoldsBeforeBoundedFlightWithoutChangingContactTime(){
        val a=Pad(.4,0.0,0.0,.8,MusicKind.MELODY)
        val b=Pad(4.0,.25,-1.5,.9,MusicKind.MELODY)
        val tr=Transfer(a,b,Mode.HOP,a.time)
        assertEquals(3.15,tr.flightLaunch,1e-9)
        assertEquals(tr.center(a.time),tr.center(2.0))
        assertTrue(tr.center(3.5).z>0)
        assertEquals(b.x,tr.center(b.time).x,1e-9)
        assertEquals(b.y,tr.center(b.time).y,1e-9)
        assertEquals(0.0,tr.center(b.time).z,1e-9)
    }
}
