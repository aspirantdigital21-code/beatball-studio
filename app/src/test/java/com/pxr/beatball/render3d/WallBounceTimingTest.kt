package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallBounceTimingTest {
    @Test fun noPauseAtMusicalContact() {
        for(dt in listOf(.145,.20,.25,.48,.8)) {
            assertEquals(0f,WallBounceTiming.progress(2.0,2.0,2.0+dt),0f)
            assertTrue(WallBounceTiming.progress(2.0+1.0/60,2.0,2.0+dt)>0f)
            assertEquals(.5f,WallBounceTiming.progress(2.0+dt*.5,2.0,2.0+dt),.00001f)
            assertEquals(1f,WallBounceTiming.progress(2.0+dt,2.0,2.0+dt),0f)
        }
    }
    @Test fun fastFallbackHasLessUnnecessaryApexAndRetainsCheckedContact() {
        val a=PadContact.Point(-1f,0f)
        val b=PadContact.Point(1f,-1f)
        val source=PadContact.Pad(a,PadShape.PIANO_BAR,-20f,.16f)
        val target=PadContact.Pad(b,PadShape.PIANO_BAR,20f,.16f)
        val pads=listOf(source,target)
        for(dt in listOf(.145,.20,.25)) {
            val old=PadContact.Flight(a,b,WallMechanics.normalHeight(-1f,dt))
            val f=PadContact.plan(a,b,dt,source,target,pads,null)
            assertTrue(f.checked)
            assertEquals(a,f.at(0f));assertEquals(b,f.at(1f))
            assertTrue(PadContact.minClearance(f,pads,null)>=-.002f)
            assertTrue(WallBounceTiming.peakSpeed(f,dt)<WallBounceTiming.peakSpeed(old,dt))
        }
    }
    @Test fun heightAccountsForPadNormalInBothDirections() {
        for(direction in listOf(-1f,1f)) {
            val a=PadContact.Point(0f,0f)
            val b=PadContact.Point(direction*1.5f,-.8f)
            val source=PadContact.Pad(a,PadShape.PIANO_BAR,20f*direction,.16f)
            val target=PadContact.Pad(b,PadShape.PIANO_BAR,-20f*direction,.16f)
            val h=WallBounceTiming.preferredHeight(a,b,.20,source,target)
            val dx=b.x-a.x;val dy=b.y-a.y
            assertTrue(dx*source.nx+(dy+4*h)*source.ny>0f)
            assertTrue(dx*target.nx+(dy-4*h)*target.ny<0f)
        }
    }
}
