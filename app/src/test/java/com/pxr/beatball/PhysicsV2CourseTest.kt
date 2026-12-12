package com.pxr.beatball

import com.pxr.beatball.mechanicsv2.*
import com.pxr.beatball.theme.styles.StudioOptions
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PhysicsV2CourseTest {
    @Test fun gravityIsConstantAndMomentumImpulseIsPassive() {
        val incoming=V2(2.7,-6.8)
        val result=requireNotNull(SurfaceContactSolver.solve(incoming,V2(-2.4,.75)))
        assertTrue(result.normal.y>0)
        assertTrue(result.out.length<incoming.length)
        assertEquals(-result.restitution*incoming.dot(result.normal),result.out.dot(result.normal),1e-9)
        val tangent=V2(result.normal.y,-result.normal.x)
        assertEquals(incoming.dot(tangent),result.out.dot(tangent),1e-9)
        val start=BallState(V2(0.0,0.0),result.out)
        val a=PhysicsIntegrator.flight(start,.12);val b=PhysicsIntegrator.flight(start,.28)
        assertEquals(0.0,b.v.x-a.v.x,1e-9)
        assertEquals(-PhysicsIntegrator.G*.16,b.v.y-a.v.y,1e-9)
        assertEquals(.5*(a.v.y+b.v.y)*.16,b.p.y-a.p.y,1e-9)
    }
    @Test fun railHasGravityDrivenSpeedAndContinuousEntryExit() {
        val start=BallState(V2(0.0,0.0),V2(2.4,-5.7))
        val rail=requireNotNull(CurvedRail.create(0.0,.55,start))
        val entry=rail.at(0.0);val exit=rail.at(.55)
        assertEquals(start.p.x,entry.p.x,1e-9);assertEquals(start.p.y,entry.p.y,1e-9)
        assertEquals(start.v.x,entry.v.x,1e-9);assertEquals(start.v.y,entry.v.y,1e-9)
        assertTrue(exit.p.y<entry.p.y)
        assertTrue(exit.v.length>entry.v.length)
        // Rolling solid sphere: translational plus rotational energy is conserved.
        assertEquals(.7*entry.v.length.pow(2)+PhysicsIntegrator.G*entry.p.y,
            .7*exit.v.length.pow(2)+PhysicsIntegrator.G*exit.p.y,.025)
        val flight=GravityFlight(.55,1.0,exit)
        assertEquals(exit,flight.at(.55))
        val eps=.0001
        val v=(flight.at(.55+eps).p-rail.at(.55-eps).p)*(1.0/(2*eps))
        assertEquals(exit.v.x,v.x,.025);assertEquals(exit.v.y,v.y,.025)
    }
    @Test fun independentCourseActuallyGeneratesAllThreeElementTypes() {
        val beats=DoubleArray(96){it*.25}
        assertNull(MechanicalCourseBuilder.build(beats,.17,2L,PhysicsOptions()))
        assertFalse(StudioOptions().needs3d)
        val o=PhysicsOptions(true,true,true)
        val c=requireNotNull(MechanicalCourseBuilder.build(beats,.17,2L,o))
        val repeat=requireNotNull(MechanicalCourseBuilder.build(beats,.17,2L,o))
        assertTrue(c.pads.size>12)
        assertTrue("Hinges must be generated, not merely selectable",c.pads.any{it.kind==ElementKind.HINGE_PAD && abs(it.hingeAmplitude)>.01})
        assertTrue("At least one curved rail must be generated",c.rails.isNotEmpty())
        assertTrue(c.pads.any{it.kind==ElementKind.ANGLED_PAD})
        assertTrue(c.scoredContacts<beats.size)
        for(i in 0 until c.travels.lastIndex) {
            val a=c.travels[i];val b=c.travels[i+1]
            val before=a.at(a.end);val after=b.at(b.start)
            assertEquals(a.end,b.start,1e-9)
            assertEquals(before.p.x,after.p.x,1e-7);assertEquals(before.p.y,after.p.y,1e-7)
            if(a is CurvedRail || b is CurvedRail) {
                assertEquals(before.v.x,after.v.x,1e-7);assertEquals(before.v.y,after.v.y,1e-7)
            }
        }
        for(p in c.pads) {
            assertEquals(0.0,p.clearance(p.anchor,p.time),1e-7)
            if(p.beat>=0) assertEquals(beats[p.beat],p.time,1e-9)
        }
        for(s in c.travels) for(k in 0..96) {
            val t=s.start+(s.end-s.start)*k/96
            val p=s.at(t).p
            assertTrue(p.x.isFinite()&&p.y.isFinite())
            assertTrue("Physical ball intersects pad at $t",c.pads.all{it.clearance(p,t)>=-.0016})
            assertEquals(p.x,repeat.at(t).p.x,1e-6)
            assertEquals(p.y,repeat.at(t).p.y,1e-6)
        }
    }
    @Test fun denseAndIrregularBeatsCanProduceARealGravityCourse() {
        for(interval in listOf(.12,.18,.24,.33,.48,.70)) {
            val beats=DoubleArray(80){i->i*interval+(i%3)*.008}
            val c=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,false,true)))
            assertTrue(c.pads.size>=5)
            assertTrue(c.pads.zipWithNext().all{(a,b)->b.anchor.y<a.anchor.y})
        }
    }
}
