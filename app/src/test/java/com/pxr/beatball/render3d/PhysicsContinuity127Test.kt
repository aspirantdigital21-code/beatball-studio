package com.pxr.beatball.render3d

import com.pxr.beatball.engine.Motion
import com.pxr.beatball.theme.styles.PadShape
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PhysicsContinuity127Test {
    @Test fun productionReboundPassRepairsAndPreservesBeatAnchors(){
        val points=arrayOf(PadContact.Point(-1f,1f),PadContact.Point(0f,0f),PadContact.Point(-1f,-1f))
        val flights=Array(2){i->PadContact.Flight(points[i],points[i+1],.4f,checked=true)}
        val pads=listOf(PadContact.Pad(points[0],PadShape.PIANO_BAR,0f,.16f),
            PadContact.Pad(points[1],PadShape.PIANO_BAR,22f,.16f),PadContact.Pad(points[2],PadShape.PIANO_BAR,0f,.16f))
        val beats=doubleArrayOf(0.0,.3,.6);val original=beats.copyOf()
        val stats=ContactRebound.correctCourse(flights,beats,{false},{pads[it]},{pads.drop(1)},{null},{null})
        assertEquals(1,stats.corrected)
        assertArrayEquals(original,beats,0.0)
        assertTrue(ContactRebound.consistent(ContactRebound.velocity(flights[0],.3,true),ContactRebound.velocity(flights[1],.3,false),pads[1]))
        assertEquals(points[1],flights[1].at(0f));assertEquals(points[2],flights[1].at(1f))
    }
    @Test fun guideTimingUsesRequestedTangentSpeeds(){
        for(motion in listOf(Motion.RAIL,Motion.LADDER,Motion.CHUTE)){
            val guide=WallMechanics.Guide(motion,0,WallMechanics.Point(0f,0f),WallMechanics.Point(2f,-1f))
            val base=RealisticMotion.GuideTravel(guide,.16f,seconds=.7f)
            val travel=RealisticMotion.GuideTravel(guide,.16f,seconds=.7f,incoming=base.entryVelocity,outgoing=base.exitVelocity)
            assertTrue(travel.boundaryMatched)
            assertEquals(guide.a,travel.at(0f));assertEquals(guide.b,travel.at(1f))
            assertEquals(base.entryVelocity.x,travel.entryVelocity.x,.002f)
            assertEquals(base.exitVelocity.y,travel.exitVelocity.y,.002f)
            for(i in 1..100)assertTrue(travel.distance(i/100f)>=travel.distance((i-1)/100f))
        }
    }
    @Test fun fixedGravityMultiBounceFixtureAtThreeTempos(){
        for(bpm in listOf(70,120,165)){
            val dt=60.0/bpm
            val drop=(RealisticMotion.GRAVITY*dt*dt/8).toFloat()
            val points=Array(5){i->PadContact.Point(i*2f,-i*drop)}
            val pads=points.map{PadContact.Pad(it,PadShape.PIANO_BAR,0f,.16f)}
            val hardware=pads.flatMap{MountClearance.padHardware(it,PadShape.PIANO_BAR,0f)}
            val nearby=MountClearance.Nearby(hardware,emptyList(),.16f)
            val flights=Array(4){i->PadContact.Flight(points[i],points[i+1],WallBounceTiming.ballisticHeight(dt),checked=true)}
            for(i in flights.indices){
                val f=flights[i]
                assertEquals(points[i],f.at(0f));assertEquals(points[i+1],f.at(1f))
                assertTrue(PadContact.minClearance(f,pads,null,nearby)>=-.002f)
                assertTrue(WallBounceTiming.peakSpeed(f,dt)<20f)
                if(i>0)assertTrue(ContactRebound.consistent(ContactRebound.velocity(flights[i-1],dt,true),ContactRebound.velocity(f,dt,false),pads[i]))
            }
        }
    }
}
