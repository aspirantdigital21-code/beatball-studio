package com.pxr.beatball

import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class AdvancedMechanicsTest {
    @Test fun movingSurfaceImpulseUsesRelativeVelocity() {
        val incoming=V2(2.5,-7.0)
        val result=requireNotNull(PoweredContact.solve(incoming,V2(-2.4,2.1),.85))
        val surface=result.normal*.85
        assertEquals(-result.restitution*(incoming-surface).dot(result.normal),
            (result.velocity-surface).dot(result.normal),1e-9)
        val eps=1e-5
        for(kind in listOf(ElementKind.SPRING,ElementKind.FLIPPER)) {
            val p=ContactPad(1.0,V2(0.0,0.0),result.normal,.17,kind,0,motorSpeed=.85)
            assertEquals(0.0,p.clearance(p.anchor,1.0),1e-8)
            val velocity=(p.centerAt(1.0+eps)-p.centerAt(1.0-eps))*(1.0/(2*eps))
            assertEquals(.85,velocity.dot(result.normal),.0001)
            assertTrue((p.centerAt(1.05)-p.center).length>.01)
        }
    }
    @Test fun bothNewRailProfilesRetainEntryAndExitVelocity() {
        for(profile in GuideProfile.entries) {
            val initial=BallState(V2(0.0,0.0),V2(2.4,-5.7))
            val rail=requireNotNull(ShapedRail.create(0.0,.40,initial,profile))
            assertEquals(initial,rail.at(0.0))
            val exit=rail.at(.40)
            assertTrue(exit.p.y<initial.p.y)
            assertTrue(rail.travelled(.40)>0)
            assertEquals(.7*initial.v.length.pow(2)+PhysicsIntegrator.G*initial.p.y,
                .7*exit.v.length.pow(2)+PhysicsIntegrator.G*exit.p.y,.05)
            val next=GravityFlight(.40,.8,exit)
            assertEquals(exit,next.at(.40))
            val eps=.0001
            val velocity=(next.at(.40+eps).p-rail.at(.40-eps).p)*(1.0/(2*eps))
            assertEquals(exit.v.x,velocity.x,.08)
            assertEquals(exit.v.y,velocity.y,.08)
        }
    }
    @Test fun advancedCourseContainsPoweredContactsAndShapedTracks() {
        val beats=DoubleArray(80){it*.33}
        val c=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,true,true,true)))
        assertTrue(c.advanced)
        assertTrue(c.pads.any{it.kind==ElementKind.SPRING})
        assertTrue(c.pads.any{it.kind==ElementKind.FLIPPER})
        assertTrue(c.rails.any{it is ShapedRail})
        for(i in 0 until c.travels.lastIndex) {
            val a=c.travels[i];val b=c.travels[i+1]
            assertTrue((a.at(a.end).p-b.at(b.start).p).length<1e-7)
            if(a is RollingGuide || b is RollingGuide)
                assertTrue((a.at(a.end).v-b.at(b.start).v).length<1e-7)
        }
        for(s in c.travels) for(k in 0..96) {
            val t=s.start+(s.end-s.start)*k/96
            assertTrue("Ball intersects moving surface at $t",c.pads.all{it.clearance(s.at(t).p,t)>=-.0016})
        }
        val standard=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,false,true)))
        assertFalse(standard.advanced)
        assertTrue(standard.pads.none{it.kind==ElementKind.SPRING || it.kind==ElementKind.FLIPPER})
    }
}
