package com.pxr.beatball.render3d

import com.pxr.beatball.engine.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallSpacing3DTest {
    private fun key(x:Double,y:Double,a:Float=0f)=
        WallSpacing3D.footprint(x,y,a,.17f,.61f,.075f,.075f)

    @Test fun spaciousRouteReallySlowsByThirtyPercent(){
        val keys=listOf(key(0.0,0.0),key(1.0,-2.0,15f),key(0.0,-4.0,-15f))
        val s=WallSpacing3D.scale(keys)
        assertEquals(.70,s,1e-8)
        for(i in keys.indices)for(j in i+1 until keys.size)
            assertTrue(WallSpacing3D.separated(keys[i],keys[j],s))
    }
    @Test fun crowdedKeysAreNotCompressedIntoEachOther(){
        val keys=listOf(key(0.0,0.0),key(0.0,-.65))
        val s=WallSpacing3D.scale(keys)
        assertTrue(s>.70)
        assertTrue(WallSpacing3D.separated(keys[0],keys[1],s))
        val existing=listOf(key(0.0,0.0),key(0.0,-.25))
        assertEquals(1.0,WallSpacing3D.scale(existing),0.0)
    }
    @Test fun normalFallRouteHasRealSpeedReductionWithoutChangingBeats(){
        val beats=DoubleArray(40){.5+it*.4}
        val t=Timeline(beats,PathStyle.FALL_ZIGZAG)
        val direction=WallTrack3D.direction(t.pads.first().y,t.pads.last().y)
        val keys=t.pads.mapIndexed{i,p->
            val prev=t.pads[max(0,i-1)];val next=t.pads[min(t.pads.lastIndex,i+1)]
            key(WallTrack3D.x(p.x).toDouble(),WallTrack3D.y(p.y,direction).toDouble(),
                WallTrack3D.tilt(WallTrack3D.x(p.x-prev.x),WallTrack3D.x(next.x-p.x)))
        }
        val s=WallSpacing3D.scale(keys)
        assertTrue("spacing=$s",s<=.85)
        for(i in keys.indices)for(j in i+1 until keys.size)
            assertTrue(WallSpacing3D.separated(keys[i],keys[j],s))
        val a=Timeline.Position();val b=Timeline.Position()
        for(i in 0 until beats.lastIndex){
            val dt=beats[i+1]-beats[i]
            for(k in 1..30){
                WallFlight3D.at(t,beats[i]+dt*(k-1)/30,a)
                WallFlight3D.at(t,beats[i]+dt*k/30,b)
                val dx=WallTrack3D.x(b.x-a.x).toDouble()
                val dy=(WallTrack3D.y(b.y-a.y,direction)+WallTrack3D.lift(b.z-a.z)).toDouble()
                val before=hypot(dx,dy)/(dt/30)
                val after=hypot(dx*s,dy*s)/(dt/30)
                assertEquals(before*s,after,1e-7)
                assertTrue(after<=before*.85+1e-7)
            }
            assertEquals(beats[i],t.beats[i],0.0)
        }
    }
}
