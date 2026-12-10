package com.pxr.beatball.render3d

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class WallTrack3DTest {
    @Test fun shelfTopNormalPointsUpNotOutOfWall(){
        val a=WallTrack3D.SHELF_RX*PI/180
        assertEquals(1.0,-sin(a),1e-6)
        assertEquals(0.0,cos(a),1e-6)
    }
    @Test fun tiltedShelfContactsMarbleAtEveryAnchor(){
        for(angle in -22..22){
            val nx=WallTrack3D.nx(angle.toFloat());val ny=WallTrack3D.ny(angle.toFloat())
            val r=.15f;val cap=.075f;val recoil=.031f
            val offset=WallTrack3D.offset(r,cap,recoil)
            val topX=-nx*offset+nx*cap;val topY=-ny*offset+ny*cap
            assertEquals(r,hypot(topX+nx*recoil,topY+ny*recoil),1e-6f)
            assertTrue(ny>.92f)
        }
    }
    @Test fun routeDescendsAndDepthStaysFixed(){
        for(last in listOf(-400.0,400.0)){
            val d=WallTrack3D.direction(0.0,last)
            assertTrue(WallTrack3D.y(last,d)<WallTrack3D.y(0.0,d))
        }
        assertTrue(WallTrack3D.lift(100.0)>0f)
        assertEquals(.92f,WallTrack3D.DEPTH,0f)
    }
    @Test fun twinRailCenterDistanceIsTangent(){
        for(dx in listOf(-1f,0f,1f))for(dy in listOf(-1f,1f)){
            val x=WallTrack3D.railNormalX(dx,dy);val y=WallTrack3D.railNormalY(dx,dy)
            assertEquals(0f,x*dx+y*dy,1e-6f)
            assertTrue(y>=0f)
            val r=.16f;val off=r*.57f;val rod=.022f
            assertEquals(r+rod,hypot(off,WallTrack3D.railDrop(r,off,rod)),1e-6f)
        }
    }
}
