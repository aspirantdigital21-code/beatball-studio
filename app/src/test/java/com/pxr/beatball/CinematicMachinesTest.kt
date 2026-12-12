package com.pxr.beatball

import com.pxr.beatball.mechanicsv2.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class CinematicMachinesTest {
    @Test fun allThreeLinearMachinesBrakeCarryAndRelease() {
        val entry=BallState(V2(0.0,0.0),V2(2.4,-5.7))
        for(kind in TransferKind.entries) {
            val c=requireNotNull(LinearCarrier.create(0.0,.7,entry,.17,kind))
            assertEquals(entry,c.at(0.0))
            val stop=c.at(c.brake)
            val dock=c.at(c.brake+c.hold)
            assertTrue(stop.v.length<1e-7 && dock.v.length<1e-7)
            when(kind) {
                TransferKind.GATE -> assertTrue((dock.p-stop.p).length<1e-7)
                TransferKind.ELEVATOR -> assertEquals(.36,dock.p.y-stop.p.y,1e-7)
                TransferKind.CONVEYOR -> assertEquals(.75,abs(dock.p.x-stop.p.x),1e-7)
            }
            val end=c.at(c.end);val flight=GravityFlight(c.end,1.2,end)
            assertEquals(end,flight.at(c.end))
            for(k in 0..192) {
                val t=c.start+(c.end-c.start)*k/192
                val p=c.at(t).p
                assertTrue("Grip intersects ball in $kind at $t",c.clearance(p,t)>=-.0016)
            }
            val eps=.00001
            for(t in listOf(c.brake,c.brake+c.hold)) {
                val v=(c.at(t+eps).p-c.at(t-eps).p)*(1/(2*eps))
                assertTrue(v.length<.002)
            }
        }
    }
    @Test fun wheelCompletesFullTurnAndPreservesTangents() {
        val incoming=BallState(V2(0.0,0.0),V2(2.4,-5.7))
        val r=requireNotNull(RotaryCarrier.create(0.0,1.15,incoming,.17,fullTurn=true))
        assertTrue(r.fullTurn)
        assertTrue((r.at(0.0).v-incoming.v).length<1e-8)
        var sweep=0.0;var prev=r.at(0.0).p-r.pivot
        for(k in 1..256) {
            val t=r.end*k/256;val p=r.at(t).p-r.pivot
            sweep+=atan2(prev.x*p.y-prev.y*p.x,prev.dot(p))
            prev=p
            assertTrue(r.clearance(r.at(t).p,t)>=-.0016)
        }
        assertTrue(abs(sweep)>2*PI)
        assertTrue(r.geometry(.5).size>20)
        val next=GravityFlight(r.end,r.end+.4,r.at(r.end))
        assertEquals(r.at(r.end),next.at(r.end))
    }
    @Test fun optionalModesAndStableCameraAreDeterministic() {
        val beats=DoubleArray(80){it*.33}
        val c=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,true,true,true,true)))
        val steady=requireNotNull(MechanicalCourseBuilder.build(beats,.195,7L,PhysicsOptions(true,true,true,true,true,steady=true)))
        assertTrue(c.linear.isEmpty())
        assertTrue(c.carriers.none{it.fullTurn})
        assertEquals(c.travels.size,steady.travels.size)
        val camera=SteadyPhysicsCamera()
        fun sample(t:Double,out:FloatArray) {
            val p=c.at(t).p;out[0]=p.x.toFloat();out[1]=p.y.toFloat();out[2]=.52f
        }
        val a=camera.at(c,c.first,1f,1f,9.0/16,.195f,::sample)
        for(i in 0..80) {
            val t=c.first+(c.last-c.first)*i/80
            val p=camera.at(c,t,1f,1f,9.0/16,.195f,::sample)
            assertEquals(a.distance,p.distance,1e-9)
            assertTrue(p.x.isFinite()&&p.y.isFinite())
            assertEquals(c.at(t),steady.at(t))
        }
    }
    @Test fun atLeastOneNewLinearMachineIsAdmitted() {
        val courses=listOf(.25,.33,.50).mapNotNull { interval->
            MechanicalCourseBuilder.build(DoubleArray(100){it*interval},.195,7L,PhysicsOptions(true,true,true,true,true,true))
        }
        assertTrue(courses.any{it.linear.isNotEmpty()})
        for(c in courses) for(m in c.linear) {
            val i=c.travels.indexOf(m)
            assertTrue(i>0 && i<c.travels.lastIndex)
            val before=c.travels[i-1];val after=c.travels[i+1]
            assertTrue((before.at(before.end).v-m.at(m.start).v).length<1e-7)
            assertTrue((after.at(after.start).v-m.at(m.end).v).length<1e-7)
            val t=(m.start+m.end)*.5;val p=m.at(t).p
            val frame=MechanicalRendererBridge.frame(c,t,p.x,p.y)
            assertTrue(frame.pins.contains(m.pivot))
            assertTrue(frame.wires.size<=64 && frame.pins.size<=36)
        }
    }
}
