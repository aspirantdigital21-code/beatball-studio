package com.pxr.beatball

import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.Timeline
import com.pxr.beatball.mechanicsv2.*
import com.pxr.beatball.mechanicsv2.PlanarPhysicsCourse.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PlanarMachineTest {
    private fun transfer(mode:Mode):Transfer {
        val a=Pad(.4,0.0,0.0,.8,MusicKind.MELODY)
        val b=Pad(4.0,.25,-1.5,.9,MusicKind.MELODY)
        return Transfer(a,b,mode,if(mode==Mode.HOLD_HOP)3.45 else a.time)
    }
    @Test fun allMechanismsJoinExactScoreContactsAndStayAboveFloor() {
        for(mode in Mode.entries){
            val tr=transfer(mode)
            val a=tr.center(tr.a.time);val b=tr.center(tr.b.time)
            assertEquals(mode.name,tr.a.x,a.x,1e-8)
            assertEquals(tr.a.y,a.y,1e-8);assertEquals(0.0,a.z,1e-8)
            assertEquals(tr.b.x,b.x,1e-8);assertEquals(tr.b.y,b.y,1e-8);assertEquals(0.0,b.z,1e-8)
            var prev=a
            for(i in 1..1000){
                val p=tr.center(tr.a.time+(tr.b.time-tr.a.time)*i/1000)
                assertTrue(mode.name,p.x.isFinite() && p.y.isFinite() && p.z.isFinite())
                assertTrue(mode.name,p.z>=-1e-8)
                assertTrue(mode.name,hypot(hypot(p.x-prev.x,p.y-prev.y),p.z-prev.z)<.10)
                prev=p
            }
        }
    }
    @Test fun poweredCupAndBallShareSameTrajectory() {
        for(mode in Mode.entries.filter{transfer(it).powered}){
            val tr=transfer(mode)
            for(k in 1..99){
                val t=tr.a.time+(tr.b.time-tr.a.time)*k/100
                val p=tr.center(t)
                val hardware=PlanarHardware.pieces(tr,2,t,.17)
                val cup=hardware.single{it.id=="floor:2:cup"}
                assertEquals(p.x,cup.b.x,1e-9);assertEquals(p.y,cup.b.y,1e-9)
                assertEquals(p.z-.005,cup.b.z,1e-9)
                assertEquals(hardware.size,hardware.map{it.id}.distinct().size)
            }
        }
    }
    @Test fun stableIdsAndQuietGate() {
        val gate=transfer(Mode.HOLD_HOP)
        val p=gate.center(2.0);assertEquals(gate.a.x,p.x,1e-9);assertEquals(0.0,p.z,1e-9)
        val a=PlanarHardware.pieces(gate,4,2.0,.17)
        val b=PlanarHardware.pieces(gate,4,gate.launch,.17)
        assertEquals(a.map{it.id},b.map{it.id})
        val x=a.first{it.id.endsWith("gate:1:jaw")}
        val y=b.first{it.id.endsWith("gate:1:jaw")}
        assertTrue(hypot(y.a.x-x.a.x,y.a.y-x.a.y)>.20)
    }
    @Test fun plannerUsesPoweredTransfersWithoutInventingContacts() {
        val times=DoubleArray(45){.2+it*.6}
        val map=MusicMap(28.0,times.map{MusicalNote(it,.8,MusicKind.MELODY)},emptyList(),emptyList(),100)
        val options=PhysicsOptions(enabled=true,rails=true,hinges=true,advanced=true,rotary=true,machines=true,musicFirst=true)
        val c=requireNotNull(PlanarPhysicsCourse.build(Timeline(times,music=map),.17,options))
        assertTrue(c.transfers.any{it.powered})
        assertTrue(c.transfers.any{it.mode==Mode.CONVEYOR})
        assertTrue(c.transfers.any{it.mode==Mode.ROTARY || it.mode==Mode.ELEVATOR})
        assertTrue(c.pads.all{p->times.any{abs(it-p.time)<1e-9}})
        for(p in c.pads){val pose=c.at(p.time);assertEquals(p.x,pose.x,1e-8);assertEquals(p.y,pose.y,1e-8)}
    }
}
