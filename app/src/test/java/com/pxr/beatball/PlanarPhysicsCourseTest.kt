package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PlanarPhysicsCourseTest {
    private fun course():PlanarPhysicsCourse {
        val notes=listOf(.2,.7,1.2,1.7,2.2,4.0,4.5,5.0).map{MusicalNote(it,.9,MusicKind.MELODY)}
        val map=MusicMap(6.0,notes,emptyList(),listOf(QuietSpan(2.3,3.6)),120)
        return requireNotNull(PlanarPhysicsCourse.build(Timeline(doubleArrayOf(.2,1.7),music=map),.17,
            PhysicsOptions(enabled=true,musicFirst=true,rails=true)))
    }
    @Test fun scoreContactsAreExactAndClearOfFloor() {
        val c=course()
        assertEquals(8,c.pads.size)
        for(p in c.pads){
            val pose=c.at(p.time)
            assertEquals(p.x,pose.x,1e-8);assertEquals(p.y,pose.y,1e-8);assertEquals(0.0,pose.lift,1e-8)
        }
        for(i in 0..600)assertTrue(c.at(i/100.0).lift>=0)
        assertEquals(c.at(5.0),c.at(6.0))
    }
    @Test fun quietHoldAndRailMotionAreDeterministic() {
        val c=course()
        val hold=c.transfers.first{it.mode==PlanarPhysicsCourse.Mode.HOLD_HOP}
        assertEquals(c.at(hold.a.time),c.at(hold.launch-.01))
        assertTrue(c.at((hold.launch+hold.b.time)/2).lift>0)
        val roll=c.transfers.first{it.mode==PlanarPhysicsCourse.Mode.ROLL}
        assertEquals(0.0,c.at((roll.a.time+roll.b.time)/2).lift,1e-9)
        assertEquals(c.at(3.8),course().at(3.8))
    }
    @Test fun trajectoriesJoinWithoutPositionJump() {
        val c=course()
        for(p in c.pads){
            val before=c.at(p.time-1e-7);val after=c.at(p.time+1e-7)
            assertTrue(hypot(before.x-after.x,before.y-after.y)<1e-4)
            assertTrue(abs(before.lift-after.lift)<1e-4)
        }
    }
}
