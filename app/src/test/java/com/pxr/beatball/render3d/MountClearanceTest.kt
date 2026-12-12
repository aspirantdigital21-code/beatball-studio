package com.pxr.beatball.render3d

import com.pxr.beatball.theme.styles.PadShape
import com.pxr.beatball.engine.Motion
import org.junit.Assert.*
import org.junit.Test

class MountClearanceTest {
    @Test fun finiteRodChecksDepthAndRadialDistance() {
        val rod=MountClearance.Cylinder(0f,0f,MountClearance.FRONT,0.048f)
        assertTrue(rod.clearance(PadContact.Point(0f,0f,-0.3f),0.16f)<0f)
        assertTrue(rod.clearance(PadContact.Point(0f,0f,0.3f),0.16f)>0f)
        assertTrue(rod.clearance(PadContact.Point(0.5f,0f),0.16f)>0f)
    }
    @Test fun actualMountDimensionsAndAnchorClearance() {
        for(shape in PadShape.values()) for(tilt in listOf(-22f,0f,22f)) for(radius in listOf(0.145f,0.16f,0.195f)) {
            val pad=PadContact.Pad(PadContact.Point(0f,0f),shape,tilt,radius)
            val mounts=MountClearance.padHardware(pad,shape,tilt)
            assertEquals(if(MountClearance.layout(shape).twin) 4 else 2,mounts.size)
            assertTrue("${shape.name} tilt=$tilt radius=$radius",mounts.all { it.clearance(pad.anchor,pad.radius)>-0.002f })
        }
        assertEquals(0.26,MountClearance.layout(PadShape.NEON_CYLINDER).socketRadius.toDouble(),0.00001)
    }
    @Test fun pipePinsEndBehindBore() {
        val guide=WallMechanics.Guide(Motion.CHUTE,0,WallMechanics.Point(-1f,0f),WallMechanics.Point(1f,-1f))
        val pins=MountClearance.guideHardware(guide,0.195f)
        assertEquals(3,pins.size)
        for(pin in pins) {
            assertTrue(pin.clearance(PadContact.Point(pin.x,pin.y),0.195f)>0.1f)
        }
    }
    @Test fun rearRailAndLadderPinsDoNotObstructRollingSphere() {
        for(motion in listOf(Motion.RAIL,Motion.LADDER)) for(radius in listOf(.145f,.16f,.195f)) {
            val g=WallMechanics.Guide(motion,0,WallMechanics.Point(-1f,0f),WallMechanics.Point(1f,-1f))
            val pins=MountClearance.guideHardware(g,radius)
            assertEquals(3,pins.size)
            for(i in 0..128) {
                val p=g.marble(i/128f,radius,radius)
                for(pin in pins) assertTrue("$motion radius=$radius",pin.clearance(PadContact.Point(p.x,p.y),radius)>=-0.002f)
            }
        }
    }
    @Test fun sampledFlightIncludesHardware() {
        val a=PadContact.Point(-1f,0f); val b=PadContact.Point(1f,0f)
        val flight=PadContact.Flight(a,b,0f)
        val rod=MountClearance.Cylinder(0f,0f,MountClearance.FRONT,0.048f)
        val extra=MountClearance.Nearby(listOf(rod),emptyList(),0.16f)
        assertTrue(PadContact.minClearance(flight,emptyList(),null,extra)<0f)
        val repaired=PadContact.plan(a,b,0.5,null,null,emptyList(),null,extra)
        assertTrue(repaired.checked)
        assertEquals(a,repaired.at(0f))
        assertEquals(b,repaired.at(1f))
    }
}
