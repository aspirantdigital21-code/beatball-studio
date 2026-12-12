package com.pxr.beatball

import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class MusicSyncMechanicsTest {
    @Test fun releaseClockOnlyUsesRealNotesAndLeavesFlightTime() {
        val beats=DoubleArray(32){it*.125}
        val candidates=MusicContactClock.releases(beats,.5,1.75,.48,1.0,.25,1.16)
        assertTrue(candidates.isNotEmpty())
        assertEquals(1.125,candidates.first(),1e-9)
        assertTrue(candidates.all{MusicContactClock.isBeat(beats,it) && it>=.98 && it<=1.50})
        assertTrue(MusicContactClock.releases(beats,.5,.65,.48,1.0,.25,.6).isEmpty())
    }
    @Test fun compactClockRetainsExactScoredAnchorsAndPrefersStrongNotes() {
        val beats=doubleArrayOf(0.0,.20,.38,.42,.80,1.2,1.6,2.0)
        val weights=doubleArrayOf(.6,.3,.35,1.0,.5,.6,.7,.8)
        val contacts=MusicContactClock.contacts(beats,weights,.17)
        assertEquals(.42,contacts[1].t,1e-9)
        assertTrue(contacts.filter{it.beat>=0}.all{it.t==beats[it.beat]})
        assertTrue(contacts.zipWithNext().all{(a,b)->b.t>a.t})
    }
    @Test fun passiveLoopCompletesTurnWithEnergyAndTangentContinuity() {
        val initial=BallState(V2(0.0,0.0),V2(3.0,-9.0))
        val loop=requireNotNull(LoopRail.create(0.0,.5,initial,.17))
        assertEquals(initial.p.x,loop.at(0.0).p.x,1e-8)
        assertEquals(initial.v.y,loop.at(0.0).v.y,1e-8)
        val finish=loop.at(.5)
        assertTrue((finish.p-initial.p).length<.004)
        assertTrue((finish.v-initial.v).length<.03)
        assertTrue(loop.travelled(.5)>2.5)
        for(k in 0..96) {
            val state=loop.at(k*.5/96)
            assertEquals(.7*initial.v.length.pow(2),
                .7*state.v.length.pow(2)+PhysicsIntegrator.G*state.p.y,.08)
        }
    }
    @Test fun seesawContactVelocityMatchesPoweredSurface() {
        val p=ContactPad(1.0,V2(0.0,0.0),V2(0.0,1.0),.17,ElementKind.SEESAW,0,motorSpeed=.85)
        val e=1e-5
        val v=(p.centerAt(1.0+e)-p.centerAt(1.0-e))*(.5/e)
        assertEquals(.85,v.dot(p.normal),.0001)
        assertEquals(0.0,p.clearance(p.anchor,1.0),1e-8)
    }
    @Test fun syncCourseRetainsRealBeatTimesAndSharesCueClock() {
        val beats=DoubleArray(96){it*.25}
        val weights=DoubleArray(beats.size){if(it%4==0) 1.0 else .45}
        val c=requireNotNull(MechanicalCourseBuilder.build(beats,.17,2L,
            PhysicsOptions(enabled=true,rails=false,hinges=true,advanced=false,musicSync=true,compact=true),weights))
        assertTrue(c.musicCues.isNotEmpty())
        assertTrue(c.pads.size>10)
        assertTrue(c.pads.filter{it.beat>=0}.all{it.time==beats[it.beat]})
        assertTrue(c.musicCues.filter{it.scored}.all{MusicContactClock.isBeat(beats,it.t)})
        assertEquals(c.musicCues.last(),c.lastMusicCue(c.last))
        for(p in c.pads) assertTrue(c.musicCues.any{it.kind=="impact" && it.t==p.time})
    }
}
