package com.pxr.beatball

import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class RotaryCarrierTest {
    @Test fun rotatingGripKeepsExactEntryAndReleaseVelocity() {
        val initial=BallState(V2(.2,0.0),V2(2.4,-5.7))
        val r=requireNotNull(RotaryCarrier.create(1.0,1.45,initial,.17))
        val a=r.at(r.start);val b=r.at(r.end)
        assertTrue((a.p-initial.p).length<1e-8)
        assertTrue((a.v-initial.v).length<1e-8)
        assertTrue(a.v.x*b.v.x<0)
        assertTrue(b.p.y<a.p.y-.5)
        val before=GravityFlight(.65,r.start,PhysicsIntegrator.flight(initial,-.35))
        val after=GravityFlight(r.end,1.85,b)
        assertTrue((before.at(r.start).v-a.v).length<1e-8)
        assertEquals(b,after.at(r.end))
        val eps=.0001
        for(t in listOf(r.start,r.end)) {
            val p0=if(t==r.start) before.at(t-eps).p else r.at(t-eps).p
            val p1=if(t==r.start) r.at(t+eps).p else after.at(t+eps).p
            assertTrue(((p1-p0)*(1/(2*eps))-r.at(t).v).length<.03)
        }
        for(k in 0..128) {
            val t=r.start+(r.end-r.start)*k/128
            val p=r.at(t).p
            assertEquals(r.armRadius,(p-r.pivot).length,1e-8)
            assertEquals(0.0,r.gap(t),1e-8)
            assertEquals(0.0,r.clearance(p,t),1e-7)
        }
        assertTrue(r.gap(.90)>.1)
        assertTrue(r.gap(1.55)>.1)
        assertTrue((r.head(.8)-r.head(r.start)).length>.1)
        assertTrue((r.head(1.65)-r.head(r.end)).length>.1)
    }
    @Test fun generatedCourseActuallyContainsRotaryMechanisms() {
        val beats=DoubleArray(80){it*.33}
        val original=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,true,true,true)))
        assertTrue(original.carriers.isEmpty())
        val c=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,true,true,true,true)))
        assertTrue("Rotary must actually be generated",c.carriers.isNotEmpty())
        for(r in c.carriers) {
            val i=c.travels.indexOf(r)
            assertTrue(i>0 && i<c.travels.lastIndex)
            val prev=c.travels[i-1];val next=c.travels[i+1]
            assertTrue((prev.at(prev.end).p-r.at(r.start).p).length<1e-7)
            assertTrue((prev.at(prev.end).v-r.at(r.start).v).length<1e-7)
            assertTrue((next.at(next.start).v-r.at(r.end).v).length<1e-7)
            for(s in listOf(prev,r,next)) for(k in 0..96) {
                val t=s.start+(s.end-s.start)*k/96
                assertTrue(r.clearance(s.at(t).p,t)>=-.0016)
            }
            val mid=(r.start+r.end)*.5;val p=r.at(mid).p
            val frame=MechanicalRendererBridge.frame(c,mid,p.x,p.y)
            assertTrue(frame.wires.size<=64)
            assertTrue(frame.pins.size<=36)
            assertTrue(frame.pins.contains(r.pivot))
            assertTrue(frame.wires.any{it.a==r.pivot && it.b==r.head(mid)})
            assertEquals(c.spin(mid),c.spin(r.start),.001f)
        }
        for(s in c.travels) for(k in 0..96) {
            val t=s.start+(s.end-s.start)*k/96
            assertTrue("Collision with a pad at $t",c.pads.all{it.clearance(s.at(t).p,t)>=-.0016})
        }
    }
}
