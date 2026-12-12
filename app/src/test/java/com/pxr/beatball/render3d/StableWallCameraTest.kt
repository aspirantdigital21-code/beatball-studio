package com.pxr.beatball.render3d

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class StableWallCameraTest {
    private fun path(t:Double,p:FloatArray) {p[0]=(1.42*sin(t*8)).toFloat();p[1]=(-3*t.coerceIn(0.0,10.0)).toFloat()}
    private fun ball(t:Double,p:FloatArray) {path(t,p);p[1]+=(0.5*sin(t*13)).toFloat();p[2]=(0.96+0.5*sin(t*9)).toFloat()}
    @Test fun verticalDollyMonotoneAndZoomConstant() {
        val c=StableWallCamera()
        val beats=DoubleArray(51){it*.2}
        val e=c.envelope(beats,::path,::ball)
        val distance=c.distance(e,1f,1f,9.0/16,.195f)
        var y=c.targetY(-1.0,::path)
        for(i in 0..660) {
            val next=c.targetY(-1.0+i/60.0,::path)
            assertTrue(next<=y+0.00001)
            y=next
            assertEquals(distance,c.distance(e,1f,1f,9.0/16,.195f),0.0)
        }
        assertEquals(c.targetY(2.0,::path),c.targetY(2.0,::path),0.0)
    }
    @Test fun manualZoomNeverDisappearsBehindFitConstraint() {
        val c=StableWallCamera()
        for(e in listOf(StableWallCamera.Envelope(1.42,2.0,.7),StableWallCamera.Envelope(3.0,8.0,1.5))) {
            val wide=c.distance(e,.75f,1f,9.0/16,.195f)
            val normal=c.distance(e,1f,1f,9.0/16,.195f)
            val close=c.distance(e,1.25f,1f,9.0/16,.195f)
            assertTrue(wide>normal && normal>close)
            assertEquals(1.25,normal/close,0.00001)
        }
    }
    @Test fun sampledEnvelopeFitsFixedProjection() {
        val c=StableWallCamera()
        val e=c.envelope(DoubleArray(51){it*.2},::path,::ball)
        val d=c.distance(e,1f,1f,9.0/16,.195f)
        val p=FloatArray(3)
        for(i in 0..600) {
            val t=i/60.0
            ball(t,p)
            assertTrue(CinematicFraming.requiredDistance(p[0].toDouble(),p[1]-c.targetY(t,::path),
                p[2]-StableWallCamera.TARGET_Z,.195,9.0/16)<=d)
        }
    }
}
